# Kobyte server

Container 107 on the Proxmox host serves <https://kobyte.master3307.org>: the website, all launcher versions and sync.
Everything that has to last is on the emergency HDD in `/mnt/emergency-hdd/Kobyte`, connected as `/srv/kobyte`:

-   `files/`: every launcher version, made by `scripts/release.mjs`, and in `files/launcher/` a few files that very old
    Minecraft versions need
-   `sync/`: the database and the files of people who use sync

## Update it

From the home network. Each command prints a line to run on the Proxmox host.

```sh
server/deploy/deploy.sh         # website and sync server
server/deploy/deploy.sh files   # launcher versions, and files for old Minecraft versions, from release/
```

## Sync

`sync.mjs` needs only Node.js 26. It is closed to visitors in `deploy/nginx.conf` until the launcher can use it.

```sh
node --test server/sync.test.mjs
SYNC_DATA=/some/folder node server/sync.mjs    # listens on 127.0.0.1:4400
```

The rules:

-   No email or name. An account is a random ID with a recovery key that is shown once. Without it and without a
    connected device, nobody can get back in, me included.
-   Keys and device tokens are only stored as hashes. IP addresses stay in memory for the limits and are never saved.
-   Files are not end-to-end encrypted: whoever runs the server could read them.
-   3 GB are free, 13 GB with the paid plan. When a plan ends, nothing is deleted, but new uploads need free space.
-   `accounts.json`, mods and programs are refused. Mods are synced as a list and downloaded from their own source.
-   Deleting an account removes its rows and files at once. There are no backups that could bring it back.
-   Accounts nobody used for a year are deleted, and empty ones after a week. Paid accounts stay.

Manage it on the Proxmox host:

```sh
pct exec 107 -- runuser -u kobyte -- env SYNC_DATA=/srv/kobyte/sync /opt/node/bin/node /opt/kobyte/sync.mjs overview
pct exec 107 -- runuser -u kobyte -- env SYNC_DATA=/srv/kobyte/sync /opt/node/bin/node /opt/kobyte/sync.mjs paid ACCOUNT-ID 2027-12-31
```

## Set it up from scratch

1.  Make the folder `/mnt/emergency-hdd/Kobyte`, owned by `100000:100000` with mode `0711`. Create an unprivileged Debian 13
    container with 1 core, 512 MB memory, a 6 GB disk and `--mp0 /mnt/emergency-hdd/Kobyte,mp=/srv/kobyte`.
2.  Copy `deploy/receive-kobyte` to `/usr/local/bin/` on the host.
3.  `cloudflared tunnel create kobyte` on the host. Move the key file to `/etc/cloudflared/credentials.json` in the container
    (mode `0400`), put the tunnel's ID into `deploy/cloudflared.yml` and run
    `cloudflared tunnel route dns ID kobyte.master3307.org`.
4.  Run `deploy/deploy.sh`.
