# Step 123.1 Korean ASR trial (debug only)
- Model: https://huggingface.co/k2-fsa/sherpa-onnx-zipformer-korean-2024-06-24
- Original checkpoint: https://huggingface.co/johnBamma/icefall-asr-ksponspeech-zipformer-2024-06-24
- Model cards identify Apache-2.0. Review upstream notices, training-data terms and redistribution rights before commercial release. Keep applicable license and attribution in distributed artifacts.
- Reference: https://k2-fsa.github.io/sherpa/onnx/pretrained_models/offline-transducer/zipformer-transducer-models.html
- Local Korean recognition only; ML Kit translation and Thai engine remain unchanged. This is not a measured improvement yet.
- Test same Korean clip in Korean-to-Korean and Korean-to-Thai; record reference text, character error rate, missing phrases, invented phrases and time to first/final caption. Check silence, dialogue with music, and short speech. Check Thai-to-Thai regression and language switching. Review memory/storage on actual device before release.
