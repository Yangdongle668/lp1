#!/usr/bin/env bash
set -euo pipefail
cd engine
export CGO_ENABLED=1 GOOS=android
export ANDROID_NDK_HOME="${ANDROID_HOME}/ndk/28.2.13676358"
tools="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
if [ ! -d "$tools" ]; then sdkmanager 'ndk;28.2.13676358' >/dev/null; fi
for abi in x86_64 arm64-v8a; do
    if [[ $abi = x86_64 ]]; then export GOARCH=amd64; triple=x86_64; else export GOARCH=arm64; triple=aarch64; fi
    export CC="$tools/${triple}31-clang"
    dst="../src/main/jniLibs/$abi"
    mkdir -p "$dst"
    go build -mod=mod -trimpath -tags with_gvisor -buildmode=c-shared -ldflags="-s -w -buildid=" -o "$dst/liblp1.so" .
    rm -f "$dst/liblp1.h"
done
