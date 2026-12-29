#!/bin/bash
# Builds the AppImages for Intel/AMD and ARM64 into packaging/linux/out/, with the .zsync files that AppImage managers need
# for updates. ../build.sh runs it for the current version.
# For an older one: appimage/build.sh path/to/KobyteLauncher-0.2.0.1.jar 0.2.0.1
# Only one of them: add x86_64 or aarch64 at the end.
set -euo pipefail
jar=$(realpath "$1")
version=$2
cd "$(dirname "$0")/.."
mkdir -p out
[[ $jar -ef _common/KobyteLauncher.jar ]] || cp "$jar" _common/KobyteLauncher.jar

declare -A java_name=([x86_64]=x64 [aarch64]=aarch64)
for arch in ${3:-x86_64 aarch64}; do
    docker build --network host -t "kobytelauncher-appimage-$arch" -f appimage/Dockerfile \
        --build-arg VERSION="$version" --build-arg ARCH="$arch" --build-arg JAVA_ARCH="${java_name[$arch]}" .
    docker run --rm --network none -v "$PWD/out:/out" "kobytelauncher-appimage-$arch" cp -r /work/out/. /out/
done
