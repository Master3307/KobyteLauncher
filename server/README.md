# Kobyte server

Container 107 on the Proxmox host serves <https://kobyte.master3307.org>: the website, all launcher versions and sync.
Everything that has to last is on the emergency HDD in `/mnt/emergency-hdd/Kobyte`, connected as `/srv/kobyte`:

-   `files/`: every launcher version, made by `scripts/release.mjs`, and in `files/launcher/` a few files that very old
    Minecraft versions need
-   `files/packs/`: our own packs, written by the dashboard
-   `sync/`: the database and the files of people who use sync, and crash reports
-   `admin/`: the dashboard's database and all versions of our packs

## Update it

**The website updates itself.** After a push to `master`, GitHub runs the checks, saves the finished pages in the branch `site`
and calls <https://kobyte.master3307.org/hook>. `hook.mjs` downloads that branch and puts it online, all within about two
minutes. If something goes wrong, the old website stays: `pct exec 107 -- journalctl -u kobyte-hook`. It also looks once an hour
by itself, in case the server was off when GitHub called.

This only happens when something in `website/`, `app/` or `server/` changed (`.github/workflows/website.yml`). To go back to an
older website, run its checks again on GitHub. Never edit the branch `site` by hand, it is replaced each time.

The call is signed with the text in `/etc/kobyte/hook-secret` in the container. GitHub has the same one under Settings →
Webhooks (content type `application/json`, only the event "push").

**The servers and the dashboard don't**, because they can reach accounts and packs. From the home network, each command prints a
line to run on the Proxmox host:

```sh
server/deploy/deploy.sh         # sync server, dashboard, website updates
server/deploy/deploy.sh files   # launcher versions, and files for old Minecraft versions, from release/
```

## Try it on your computer

```sh
node server/dev.mjs          # both servers with made-up accounts; the sign-ins are in testServer/sign-in.json
node server/dev.mjs code     # the code for the dashboard
node --test server/*.test.mjs
```

Then start the website (`pnpm dev` in `website/`) for <http://localhost:5173/app>, and the dashboard (`pnpm dev` in `app/`)
for <http://localhost:5174/admin/>.

## Opening it

Sync, crash reports and the dashboard are closed to visitors in `deploy/nginx.conf`. Each has two lines (`allow`, `deny`) to
remove when it should open.

## Sync

`sync.mjs` needs only Node.js 26. The rules:

-   An account has a name, a password and maybe a picture, but no email address. A forgotten password can only be reset with
    the recovery key, which is shown once. Without it and without a connected device, nobody can get back in, me included.
-   Passwords are stored with Argon2id, keys and device tokens as hashes. IP addresses stay in memory for the limits and are
    never saved.
-   Files are not end-to-end encrypted: whoever runs the server could read them.
-   3 GB are free, 13 GB with the paid plan, and the admin can lift the limit for an account. When a plan ends, nothing is deleted, but new uploads need free space.
-   `accounts.json`, mods and programs are refused. Mods are synced as a list and downloaded from their own source.
-   Deleting an account removes its rows and files at once. There are no backups that could bring it back.
-   Accounts nobody used for a year are deleted, and empty ones after a week. Paid accounts stay.

## Dashboard

`admin.mjs` runs as its own user. It can't open synced files; it asks the sync server for the list of accounts and crashes over
a local socket. Signing in needs a password and a code from an authenticator app. Publishing and deleting a pack ask for a new
code. Make yourself an admin, or set a new password and code, on the Proxmox host:

```sh
pct enter 107
runuser -u kobyte-admin -- env ADMIN_DATA=/srv/kobyte/admin PACKS_FOLDER=/srv/kobyte/files/packs /opt/node/bin/node /opt/kobyte/admin.mjs set-admin NAME
```

Downloads of our packs are counted without knowing whose they are: nginx sends the dashboard only the name of the file.

## Crash reports

Launchers send them only when their owner turned them on. `crashes.mjs` removes user names, email and IP addresses before it
saves one, keeps at most 20 per crash and deletes them after 90 days.

## Set it up from scratch

1.  Make the folder `/mnt/emergency-hdd/Kobyte`, owned by `100000:100000` with mode `0711`. Create an unprivileged Debian 13
    container with 1 core, 512 MB memory, a 6 GB disk and `--mp0 /mnt/emergency-hdd/Kobyte,mp=/srv/kobyte`.
2.  Copy `deploy/receive-kobyte` to `/usr/local/bin/` on the host.
3.  `cloudflared tunnel create kobyte` on the host. Move the key file to `/etc/cloudflared/credentials.json` in the container
    (mode `0400`), put the tunnel's ID into `deploy/cloudflared.yml` and run
    `cloudflared tunnel route dns ID kobyte.master3307.org`.
4.  Run `deploy/deploy.sh`.
5.  Add the webhook on GitHub, see "Update it".
