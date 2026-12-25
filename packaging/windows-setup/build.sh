#!/bin/bash
# Builds the Windows setup into Output/ from the exe in dist/. Run ./gradlew build in the main folder first.
set -euo pipefail
cd "$(dirname "$0")/../.."
# the container has its own user
mkdir -p packaging/windows-setup/Output
chmod 777 packaging/windows-setup/Output
version=$(cut -d. -f1-4 src/main/resources/version)
docker run --rm --network none -v "$PWD:/work" -w /work/packaging/windows-setup amake/innosetup "/DMyAppVersion=$version" installer.iss
