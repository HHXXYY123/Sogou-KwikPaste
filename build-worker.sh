#!/usr/bin/env bash
set -euo pipefail
root=$(cygpath -am "$(cd -- "$(dirname -- "$0")" && pwd -P)")
: "${WETYPE_TOOLS:?set WETYPE_TOOLS to the directory with protoc.exe, ssl-arm-install and ssl-parallel-install}"
if [[ -n "${WETYPE_NDK:-}" ]]; then
    ndk="$WETYPE_NDK"
else
    sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
    : "${sdk:?set ANDROID_HOME to the Android SDK or WETYPE_NDK to the NDK LLVM bin directory}"
    ndk="$(cygpath -am "$sdk")/ndk/27.1.12297006/toolchains/llvm/prebuilt/windows-x86_64/bin"
fi
export PROTOC="$WETYPE_TOOLS/protoc.exe"
export X86_64_PC_WINDOWS_MSVC_OPENSSL_NO_VENDOR=1 X86_64_PC_WINDOWS_MSVC_OPENSSL_STATIC=1
export X86_64_PC_WINDOWS_MSVC_OPENSSL_DIR="$WETYPE_TOOLS/ssl-parallel-install"
export AARCH64_LINUX_ANDROID_OPENSSL_NO_VENDOR=1 AARCH64_LINUX_ANDROID_OPENSSL_STATIC=1
export AARCH64_LINUX_ANDROID_OPENSSL_DIR="$WETYPE_TOOLS/ssl-arm-install"
export CC_aarch64_linux_android="$ndk/clang.exe" CFLAGS_aarch64_linux_android='--target=aarch64-linux-android26'
export AR_aarch64_linux_android="$ndk/llvm-ar.exe" RANLIB_aarch64_linux_android="$ndk/llvm-ranlib.exe"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$ndk/clang.exe"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_RUSTFLAGS='-C link-arg=--target=aarch64-linux-android26 -C link-arg=-Wl,-z,max-page-size=16384'
export CARGO_TARGET_DIR="${CARGO_TARGET_DIR:-$root/worker/target}"
cargo build --locked --offline --manifest-path "$root/worker/Cargo.toml" --target aarch64-linux-android --lib "$@"
profile=debug
for arg in "$@"; do [[ "$arg" != '--release' ]] || profile=release; done
libs="$root/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$libs"
"$ndk/llvm-strip.exe" --strip-all -o "$libs/libwetype_jni.so" "$CARGO_TARGET_DIR/aarch64-linux-android/$profile/libwetype_jni.so"
