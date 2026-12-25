#!/bin/bash
# deploy.sh         puts the website, the sync server and the dashboard online: https://kobyte.master3307.org
# deploy.sh files   uploads the launcher versions in release/ (made by scripts/release.mjs)
# Only from the home network. It waits until the Proxmox host is told to expect this very file.
set -euo pipefail
cd "$(dirname "$0")/../.."
mode=${1:-site}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
case $mode in
    site)
        node --test server/*.test.mjs >/dev/null
        for part in website app; do
            (
                cd "$part"
                pnpm -s typecheck
                pnpm -s lint
                pnpm -s --if-present test
                pnpm -s build
            ) >&2
        done
        mkdir "$work/pack"
        cp server/{sync,admin,shared,crashes,mrpack}.mjs server/deploy/{setup.sh,nginx.conf,kobyte-sync.service,kobyte-admin.service,cloudflared.yml,cloudflared.service} "$work/pack/"
        cp -r website/dist "$work/pack/site"
        cp -r app/dist/admin "$work/pack/admin"
        tar -czf "$work/upload.tar.gz" --owner=0 --group=0 -C "$work/pack" .
        ;;
    files) tar -czf "$work/upload.tar.gz" --owner=0 --group=0 -C release . ;;
    *) echo 'Usage: deploy.sh [files]' && exit 1 ;;
esac
sum=$(sha256sum "$work/upload.tar.gz" | cut -d' ' -f1)
echo 'Run this in the shell of the Proxmox host (within 5 minutes):'
echo "  systemd-run --collect --quiet receive-kobyte $mode $sum"
curl -sS --retry 100 --retry-delay 3 --retry-connrefused --retry-max-time 300 --fail-with-body -T "$work/upload.tar.gz" http://192.168.178.50:8974/ 2> >(grep -v 'Could not connect' >&2)
