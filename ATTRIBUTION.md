# Attribution and third-party notices

Cicero's narration voice technology is based on the Kokoro-82M text-to-speech
model (Apache License 2.0), 82M parameters, 53 voices across 8-9 languages.
Model: https://huggingface.co/hexgrad/Kokoro-82M
Licence: Apache License 2.0, https://www.apache.org/licenses/LICENSE-2.0

The Android app synthesises narration on-device with this model (int8 ONNX
build, downloaded once as the Cicero voice pack) through the sherpa-onnx
runtime (Apache License 2.0, https://github.com/k2-fsa/sherpa-onnx), with
espeak-ng phoneme data (GPL-3.0, https://github.com/espeak-ng/espeak-ng)
as shipped in the voice pack. Branding, app and wrapper code are
Cicero / OLYSSIPO.
