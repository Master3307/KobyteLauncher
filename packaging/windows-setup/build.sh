#!/bin/bash
# Builds the Windows setup into Output/ from the exe in dist/. Run ./gradlew build in the main folder first.
set -euo pipefail
cd "$(dirname "$0")/../.."
version=$(cut -d. -f1-4 src/main/resources/version)
docker run --rm --network none -v "$PWD:/work" -w /work/packaging/windows-setup amake/innosetup "/DMyAppVersion=$version" installer.iss
