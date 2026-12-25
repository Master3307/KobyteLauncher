#!/bin/bash
# Sets up or updates the Kobyte container: programs, services, nginx. Runs inside it, next to the other files here.
# The servers, the dashboard and the website come from GitHub (kobyte-update, hook.mjs).
set -euo pipefail
cd "$(dirname "$0")"
export DEBIAN_FRONTEND=noninteractive
NODE=v26.15.1

mountpoint -q /srv/kobyte || { echo 'The hard disk is not connected at /srv/kobyte'; exit 1; }
apt-get update -qq
if ! command -v cloudflared >/dev/null; then
    apt-get install -y -qq --no-install-recommends ca-certificates curl >/dev/null
    curl -fsSL https://pkg.cloudflare.com/cloudflare-main.gpg -o /usr/share/keyrings/cloudflare-main.gpg
    echo 'deb [signed-by=/usr/share/keyrings/cloudflare-main.gpg] https://pkg.cloudflare.com/cloudflared any main' > /etc/apt/sources.list.d/cloudflared.list
    apt-get update -qq
fi
apt-get install -y -qq --no-install-recommends ca-certificates curl cloudflared nginx-light xz-utils libatomic1 logrotate openssl unattended-upgrades >/dev/null
printf 'APT::Periodic::Update-Package-Lists "1";\nAPT::Periodic::Unattended-Upgrade "1";\n' > /etc/apt/apt.conf.d/20auto-upgrades

if [ "$(/opt/node/bin/node --version 2>/dev/null)" != "$NODE" ]; then
    work=$(mktemp -d)
    file="node-$NODE-linux-x64.tar.xz"
    curl -fsSL -o "$work/$file" "https://nodejs.org/dist/$NODE/$file"
    curl -fsSL "https://nodejs.org/dist/$NODE/SHASUMS256.txt" | grep " $file\$" > "$work/sum"
    (cd "$work" && sha256sum -c sum)
    rm -rf /opt/node && mkdir -p /opt/node
    tar -xJf "$work/$file" -C /opt/node --strip-components=1 --no-same-owner
    rm -rf "$work"
fi

# Fixed numbers, because the folders on the hard disk belong to them.
id kobyte >/dev/null 2>&1 || useradd --system --uid 900 --no-create-home --shell /usr/sbin/nologin kobyte
id kobyte-admin >/dev/null 2>&1 || useradd --system --uid 901 --no-create-home --shell /usr/sbin/nologin kobyte-admin
id kobyte-hook >/dev/null 2>&1 || useradd --system --uid 902 --no-create-home --shell /usr/sbin/nologin kobyte-hook
# GitHub signs its calls with this. Its settings need the same text (server/README.md).
install -d -m 700 /etc/kobyte
[ -s /etc/kobyte/hook-secret ] || (umask 077 && openssl rand -hex 32 > /etc/kobyte/hook-secret)
install -d -m 755 /srv/kobyte/files
install -d -m 700 -o kobyte -g kobyte /srv/kobyte/sync
install -d -m 700 -o kobyte-admin -g kobyte-admin /srv/kobyte/admin
install -d -m 755 -o kobyte-admin -g kobyte-admin /srv/kobyte/files/packs

install -m 755 kobyte-update /usr/local/sbin/
install -m 644 kobyte-*.service kobyte-update.path kobyte-update.timer /etc/systemd/system/
install -m 644 nginx.conf /etc/nginx/sites-available/kobyte
ln -sf ../sites-available/kobyte /etc/nginx/sites-enabled/kobyte
rm -f /etc/nginx/sites-enabled/default
sed -i 's/^\(\s*rotate\) .*/\1 7/; s/^\s*\(weekly\|monthly\)/\tdaily/' /etc/logrotate.d/nginx

install -D -m 644 cloudflared.yml /etc/cloudflared/config.yml
install -m 644 cloudflared.service /etc/systemd/system/

nginx -t -q
systemctl daemon-reload
# also a version that did not work with the old setup gets another chance
rm -f /opt/kobyte-versions/failed
systemctl start kobyte-update
systemctl enable -q nginx kobyte-sync kobyte-admin kobyte-hook
systemctl enable -q --now kobyte-update.path kobyte-update.timer
systemctl restart nginx kobyte-sync kobyte-admin kobyte-hook
curl -fsS --retry 10 --retry-delay 1 --retry-all-errors http://127.0.0.1/sync/health && echo ' Kobyte is running'
# 401 is the right answer: nobody is signed in
[ "$(curl -s -o /dev/null -w '%{http_code}' --retry 10 --retry-delay 1 --retry-connrefused http://127.0.0.1:4401/admin/api/session)" = 401 ] && echo 'The dashboard is running'
# The first time, it is downloaded now.
for _ in $(seq 30); do [ -e /var/lib/kobyte-hook/current/index.html ] && break; sleep 1; done
[ -e /var/lib/kobyte-hook/current/index.html ] && echo 'The website is online' || echo 'The website is missing: journalctl -u kobyte-hook'
# The key is not in the repo. "cloudflared tunnel create" on the Proxmox host makes one.
if [ -f /etc/cloudflared/credentials.json ]; then systemctl enable -q cloudflared && systemctl restart cloudflared; fi
