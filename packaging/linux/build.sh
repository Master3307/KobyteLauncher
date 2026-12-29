#!/bin/bash
# Builds the .deb, .rpm and AppImage into out/ from the jar in dist/. Run ./gradlew build in the main folder first.
set -euo pipefail
cd "$(dirname "$0")"
version=$(cut -d. -f1-4 ../../src/main/resources/version)
mkdir -p out
cp "../../dist/KobyteLauncher-$version.jar" _common/KobyteLauncher.jar

docker build --network host -t kobytelauncher-deb --build-arg VERSION="$version" -f deb/Dockerfile .
docker run --rm --network none -v "$PWD/out:/out" kobytelauncher-deb dpkg-deb --root-owner-group --build /work/kobytelauncher "/out/kobytelauncher-$version.deb"

docker build --network host -t kobytelauncher-rpm -f rpm/Dockerfile .
docker run --rm --network none -v "$PWD/out:/root/rpmbuild/RPMS/noarch" -w /work kobytelauncher-rpm \
    rpmbuild -bb --build-in-place --target noarch --define "launcher_version $version" kobytelauncher.spec

appimage/build.sh _common/KobyteLauncher.jar "$version"
