#!/usr/bin/env bash
set -euo pipefail
cd engine
export CGO_ENABLED=1 GOOS=android
export ANDROID_NDK_HOME="$(find "$ANDROID_HOME/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
test -d "$ANDROID_NDK_HOME"
echo "NDK: $ANDROID_NDK_HOME"
tools="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
test -d "$tools"
for abi in x86_64 arm64-v8a; do
    if [[ $abi = x86_64 ]]; then export GOARCH=amd64; triple=x86_64; else export GOARCH=arm64; triple=aarch64; fi
    export CC="$tools/${triple}-linux-android31-clang"
    dst="../src/main/jniLibs/$abi"
    mkdir -p "$dst"
    go build -mod=mod -trimpath -tags with_gvisor,cmfa -buildmode=c-shared -ldflags="-s -w -buildid=" -o "$dst/liblp1.so" .
    rm -f "$dst/liblp1.h"
done
