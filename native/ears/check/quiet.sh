#!/usr/bin/env bash
# The library loads, opens the models and listens to a second of silence. For systems without espeak-ng.
set -euo pipefail
cd "$(dirname "$0")/.."
cargo build --release
mkdir -p target/check
S=https://raw.githubusercontent.com/dkaraush/tinyasr/c2e03f26442ab2e4b9e14c3919a85eede2f86d84/models
for f in silero_vad.onnx en-ru-uk.tzf; do curl -fsSL "$S/$f.gz" | gunzip > "target/check/$f"; done
head -c 32044 /dev/zero > target/check/quiet.wav
javac -d target/check check/almost/ears/Native.java
LIB=target/release/ears.dll; [ -f "$LIB" ] || LIB=target/release/libears.dylib; [ -f "$LIB" ] || LIB=target/release/libears.so
java -cp target/check almost.ears.Native "$LIB" target/check/en-ru-uk.tzf target/check/silero_vad.onnx en target/check/quiet.wav
echo "heard nothing, as it should"
