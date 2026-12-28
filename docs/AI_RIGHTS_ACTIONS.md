# AI rights — concrete release actions (Legal 04, 2026-12-28)

No commercial clearance, no outgoing correspondence, no new APK. Based on Step 145 sources in the consolidated branch. No personal owner data included.

## Existing Thai engine
Exact pack: https://huggingface.co/yfyeung/icefall-asr-gigaspeech2-th-zipformer-2024-06-20/tree/e33c75c3e75fd0830acec75bc41f4e5d711bbec9
The pinned README declares Apache-2.0. The dataset maintainer's 2025-04-28 response at https://huggingface.co/datasets/speechcolab/gigaspeech2/discussions/6 distinguishes the noncommercial corpus access restriction from potential commercial use of trained models. It explicitly disclaims ability to grant all commercial rights in underlying data. Do not apply US fair use as automatic permission in Thailand or other markets. Qualified review of this exact distribution and intended markets is needed.

## Alternative candidate
https://lomasub.ai/open expressly permits commercial use under Apache-2.0.
https://huggingface.co/lomasub/lomasub-open-onnx describes an Apache-2.0 INT8 conversion of Lomasub-open: encoder 99 MB, decoder 187 MB, tokens 908 KB, license 12 KB (rounded published sizes). Its tokenizer differs from ordinary Whisper. The original model card at https://huggingface.co/lomasub/lomasub-open describes knowledge distillation from a larger teacher on 4,300 hours of Thai public-service broadcasts; training data not released. This is a promising candidate, not a guarantee of worldwide third-party clearance. Pin exact revision and hashes, verify original and conversion notices and teacher/data rights before distribution. Desktop CPU benchmarks do not establish phone latency. Test in an isolated branch, retain current model for private development; do not ship a restricted pack as an optional-download workaround.

## Upstream license evidence retained
Added unmodified MIT license texts for Silero VAD (upstream Git blob 0bf5e90cac691b999d4a35044f97167d7bbbf0b9) and GTCRN (39f9700cbb8e4e8a26de5f7cb6fafd12ac62d246) to app/src/main/assets/third-party-licenses.txt on this branch. These are upstream source licenses, not proof of exact deployed weights. Sherpa release documentation identifies GTCRN source model at https://github.com/k2-fsa/sherpa-onnx/blob/master/scripts/gtcrn/add_meta_data.py and Silero export documentation at https://k2-fsa.github.io/sherpa/onnx/vad/silero-vad.html . Tagger model card Apache-2.0: https://huggingface.co/k2-fsa/sherpa-onnx-zipformer-small-audio-tagging-2024-04-15 ; training source AudioSet: https://k2-fsa.github.io/sherpa/onnx/audio-tagging/pretrained_models.html . Verify exact release artifacts, training data restrictions and copyright/NOTICE.

## Draft question to Thai model publisher (not sent)
Hello, I am developing VoxSila, an Android application for accessible live captions and translation. We intend to offer paid subscriptions, with models downloaded directly to users' devices for offline inference. Regarding the exact Lomasub-open ONNX int8 encoder, decoder and tokens at https://huggingface.co/lomasub/lomasub-open-onnx, could you please clarify:
1. Whether commercial inference and worldwide redistribution/download of these converted files are covered by Apache-2.0.
2. The precise upstream model revision, conversion provenance, and required copyright, LICENSE and NOTICE files.
3. Any restrictions or unresolved third-party rights relating to the teacher model and training recordings, especially for commercial use outside Thailand.
4. Whether any separate permission or fees apply to this use.
Thank you.
Use the model's Community page or a verified publisher contact; no private identity, address or user data in public discussion.

## Decision gate
Pending: publisher clarification, independent rights assessment, exact artifact audit, device tests, and final production model selection. Prioritize an explicitly commercial-use licensed Thai candidate; don't promise approval or identical performance. No capture, billing, runtime behavior or privacy website deployment changes made. Once the model decision is resolved, combine app updates with final notices and privacy/billing tasks instead of forcing repeated installations.
