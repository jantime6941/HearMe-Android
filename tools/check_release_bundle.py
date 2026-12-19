"""Report archive sizes and native ELF segment alignment, not Play certification."""
import sys, zipfile, struct
from collections import defaultdict
p=sys.argv[1]
with zipfile.ZipFile(p) as z:
    entries=z.infolist()
    total=defaultdict(int)
    for e in entries:
        if "/assets/" in e.filename:
            total["assets"]+=e.compress_size
        elif "/lib/" in e.filename:
            total[e.filename.split("/lib/",1)[1].split("/")[0]]+=e.compress_size
        else:
            total["other"]+=e.compress_size
    print("ZIP compressed bytes (not Google Play calculated download size):")
    for k,v in sorted(total.items()): print(k,round(v/1024**2,2),"MiB")
    failures=0; checked=0
    for e in entries:
        if not e.filename.endswith(".so") or not any("/lib/"+abi+"/" in e.filename for abi in ("arm64-v8a","x86_64")): continue
        d=z.read(e)
        try:
            if d[:4]!=b"\x7fELF" or d[4]!=2: raise ValueError("not ELF64")
            endian="<" if d[5]==1 else ">"
            off=struct.unpack_from(endian+"Q",d,32)[0]
            size,count=struct.unpack_from(endian+"HH",d,54)
            align=[struct.unpack_from(endian+"Q",d,off+i*size+48)[0] for i in range(count) if struct.unpack_from(endian+"I",d,off+i*size)[0]==1]
            ok=bool(align) and min(align)>=16384
            print("ELF",e.filename,"PASS" if ok else "REVIEW",align)
            checked+=1
            failures+=not ok
        except (ValueError,struct.error,IndexError) as exc:
            failures+=1; print("REVIEW",e.filename,exc)
    print("ELF libraries checked:",checked,"review:",failures)
    if not checked or failures: print("RELEASE BLOCKER: verify/update native dependencies for 16 KiB.")
    print("Still required: bundletool APK size and ZIP alignment checks, physical 16 KiB device test, licensing, signing and Play Console validation.")
