#!/usr/bin/env python3
"""Private research only: verify a pinned Lomasub ONNX pack and benchmark local WAVs.
Never copy downloaded weights into Android assets or upload samples/reports.
Requires Python 3, sherpa-onnx and numpy for decode; prepare uses stdlib only.
"""
import argparse
import hashlib
import importlib.metadata
import json
import re
import time
import unicodedata
import urllib.request
import wave
from pathlib import Path

REPO = "lomasub/lomasub-open-onnx"
FILES = ("encoder.int8.onnx", "decoder.int8.onnx", "tokens.txt", "LICENSE", "README.md")
HOST = "https://huggingface.co"

def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()

def prepare(root, revision):
    if not re.fullmatch(r"[0-9a-f]{40}", revision):
        raise ValueError("Use the exact reviewed 40-character model commit, not main.")
    root.mkdir(parents=True, exist_ok=True)
    if (root / "manifest.json").exists():
        raise ValueError("Choose a fresh private directory for each preparation.")
    with urllib.request.urlopen(f"{HOST}/api/models/{REPO}/revision/{revision}?blobs=true", timeout=60) as r:
        meta = json.load(r)
    if meta.get("sha") != revision:
        raise ValueError("Unexpected model revision")
    siblings = {x["rfilename"]: x for x in meta["siblings"]}
    records = []
    for name in FILES:
        item = siblings[name]
        dst = root / name
        temp = root / (name + ".part")
        if dst.exists():
            raise ValueError("Refusing to overwrite " + name)
        expected = (item.get("lfs") or {}).get("sha256")
        if name.endswith(".onnx") and not expected:
            raise ValueError("Missing publisher LFS SHA256 for " + name)
        size = item.get("size")
        if not isinstance(size, int) or not 0 < size <= 400_000_000:
            raise ValueError("Unexpected file size")
        try:
            with urllib.request.urlopen(f"{HOST}/{REPO}/resolve/{revision}/{name}", timeout=120) as r, temp.open("wb") as out:
                remaining = size
                while True:
                    block = r.read(1024 * 1024)
                    if not block:
                        break
                    remaining -= len(block)
                    if remaining < 0:
                        raise ValueError("Download exceeds declared size")
                    out.write(block)
            actual = digest(temp)
            if remaining != 0 or (expected and expected != actual):
                raise ValueError("File integrity mismatch: " + name)
            if not expected:
                blob = item.get("blobId")
                if not blob:
                    raise ValueError("Missing Git blob identifier")
                raw = temp.read_bytes()
                git_id = hashlib.sha1(f"blob {len(raw)}\0".encode() + raw).hexdigest()
                if git_id != blob:
                    raise ValueError("Git blob mismatch: " + name)
            temp.rename(dst)
            records.append({"name": name, "size": size, "sha256": actual})
        finally:
            temp.unlink(missing_ok=True)
    (root / "manifest.json").write_text(json.dumps({"repo": REPO, "revision": revision, "files": records}, indent=2), encoding="utf-8")
    print("Verified private model pack. This is not commercial clearance.")

def verify(root):
    manifest = json.loads((root / "manifest.json").read_text(encoding="utf-8"))
    if manifest["repo"] != REPO or not re.fullmatch(r"[0-9a-f]{40}", manifest["revision"]):
        raise ValueError("Unexpected manifest identity")
    if sorted(x["name"] for x in manifest["files"]) != sorted(FILES):
        raise ValueError("Incomplete pack")
    for f in manifest["files"]:
        p = root / f["name"]
        if p.stat().st_size != f["size"] or digest(p) != f["sha256"]:
            raise ValueError("Local integrity failure: " + f["name"])
    return manifest

def normalize(s):
    return "".join(c for c in unicodedata.normalize("NFC", s).casefold() if not c.isspace())

def cer(ref, hyp):
    ref, hyp = normalize(ref), normalize(hyp)
    if not ref:
        return None
    row = list(range(len(hyp) + 1))
    for i, a in enumerate(ref, 1):
        new = [i]
        for j, b in enumerate(hyp, 1):
            new.append(min(row[j] + 1, new[j-1] + 1, row[j-1] + (a != b)))
        row = new
    return row[-1] / len(ref)

def decode(root, wavs, threads):
    import numpy as np
    import sherpa_onnx
    manifest = verify(root)
    start = time.perf_counter()
    recognizer = sherpa_onnx.OfflineRecognizer.from_whisper(
        encoder=str(root / FILES[0]), decoder=str(root / FILES[1]),
        tokens=str(root / FILES[2]), language="th", task="transcribe",
        num_threads=threads, provider="cpu")
    load_seconds = time.perf_counter() - start
    print(json.dumps({"revision": manifest["revision"], "sherpa_onnx": importlib.metadata.version("sherpa-onnx"), "load_seconds": load_seconds, "threads": threads}))
    for index, path in enumerate(wavs, 1):
        with wave.open(str(path), "rb") as w:
            if (w.getnchannels(), w.getsampwidth(), w.getframerate()) != (1, 2, 16000):
                raise ValueError("Use 16 kHz mono PCM16 WAV")
            frames = w.getnframes()
            if not 0 < frames <= 30 * 16000:
                raise ValueError("Use clips of at most 30 seconds")
            audio = np.frombuffer(w.readframes(frames), dtype="<i2").astype(np.float32) / 32768.0
        start = time.perf_counter()
        stream = recognizer.create_stream()
        stream.accept_waveform(16000, audio)
        recognizer.decode_stream(stream)
        elapsed = time.perf_counter() - start
        ref = path.with_suffix(".txt")
        score = cer(ref.read_text(encoding="utf-8"), stream.result.text) if ref.is_file() else None
        # No transcript or filename in output.
        print(json.dumps({"clip": index, "audio_seconds": frames/16000, "decode_seconds": elapsed, "rtf": elapsed/(frames/16000), "cer": score, "nonempty": bool(stream.result.text.strip())}))

def main():
    ap = argparse.ArgumentParser(description=__doc__)
    sub = ap.add_subparsers(dest="command", required=True)
    p = sub.add_parser("prepare")
    p.add_argument("directory", type=Path)
    p.add_argument("--revision", required=True)
    d = sub.add_parser("decode")
    d.add_argument("directory", type=Path)
    d.add_argument("wavs", nargs="+", type=Path)
    d.add_argument("--threads", type=int, default=2, choices=(1, 2, 4))
    sub.add_parser("self-test")
    a = ap.parse_args()
    if a.command == "prepare":
        prepare(a.directory, a.revision)
    elif a.command == "decode":
        decode(a.directory, a.wavs, a.threads)
    else:
        assert cer("ก ข", "กข") == 0
        assert cer("กข", "กค") == .5
        assert cer("ก", "") == 1
        assert cer("", "ก") is None
        print("CER self-test passed")

if __name__ == "__main__":
    main()
