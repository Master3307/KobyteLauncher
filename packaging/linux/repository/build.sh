#!/bin/bash
# Makes the package repositories for apt and dnf, so that the .deb and .rpm update with the rest of the system.
#   repository/build.sh key   makes the signing key, once. Keep a copy: computers that know it don't trust another one.
#   repository/build.sh       puts the current version from out/ into release/apt and release/rpm.
#                             Then server/deploy/deploy.sh files uploads them.
# The key stays on this computer. The lists are signed and have the checksum of each package, so the packages need no
# signature of their own.
set -euo pipefail
cd "$(dirname "$0")/.."
export GNUPGHOME="${KOBYTE_GPG_HOME:-$HOME/.config/kobyte/gnupg}"
release="${KOBYTE_RELEASE_DIR:-$PWD/../../release}"
url=https://kobyte.master3307.org/files

if [[ ${1:-} == key ]]; then
    [[ ! -d $GNUPGHOME ]] || { echo "There is already a key in $GNUPGHOME."; exit 1; }
    mkdir -p "$(dirname "$GNUPGHOME")"
    mkdir -m 700 "$GNUPGHOME"
    gpg --batch --passphrase '' --quick-generate-key 'Kobyte Launcher packages' rsa4096 sign never
    exit
fi
[[ -d $GNUPGHOME ]] || { echo 'There is no signing key yet. Run "repository/build.sh key" first.'; exit 1; }

version=${KOBYTE_VERSION:-$(cut -d. -f1-4 ../../src/main/resources/version)}
deb=$(ls "out/kobytelauncher-$version.deb")
rpm=$(ls "out/kobytelauncher-$version-"*.rpm)

# Everything is made in a new folder first, so that a mistake never leaves half a repository.
new=$(mktemp -d)
trap 'rm -rf "$new"' EXIT
mkdir "$new/apt" "$new/rpm"
cp "$deb" "$new/apt/"
cp "$rpm" "$new/rpm/"
docker build --network host -q -t kobytelauncher-repository repository >/dev/null
docker run --rm --network none --user "$(id -u):$(id -g)" -v "$new:/new" -w /new kobytelauncher-repository sh -ec '
    cd apt
    apt-ftparchive packages . > Packages
    gzip -9nk Packages
    apt-ftparchive -o APT::FTPArchive::Release::Origin="Kobyte Launcher" -o APT::FTPArchive::Release::Label="Kobyte Launcher" \
        -o APT::FTPArchive::Release::Suite=stable release . > /tmp/Release
    mv /tmp/Release .
    createrepo_c -q ../rpm'

gpg --batch --yes --clearsign -o "$new/apt/InRelease" "$new/apt/Release"
gpg --batch --yes --armor --detach-sign -o "$new/rpm/repodata/repomd.xml.asc" "$new/rpm/repodata/repomd.xml"
gpg --armor --export > "$new/rpm/key.asc"

# What people save on their computer. The key is in the file for apt, so there is only one to download.
{
    printf 'Types: deb\nURIs: %s/apt/\nSuites: ./\nSigned-By:\n' "$url"
    sed 's/^$/./; s/^/ /' "$new/rpm/key.asc"
} > "$new/apt/kobytelauncher.sources"
cat > "$new/rpm/kobytelauncher.repo" <<REPO
[kobytelauncher]
name=Kobyte Launcher
baseurl=$url/rpm/
enabled=1
repo_gpgcheck=1
gpgcheck=0
gpgkey=$url/rpm/key.asc
REPO

mkdir -p "$release"
rm -rf "$release/apt" "$release/rpm"
chmod -R u=rwX,go=rX "$new/apt" "$new/rpm"
mv "$new/apt" "$new/rpm" "$release/"
echo "Added $version for apt and dnf to $release"
