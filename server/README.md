# Kobyte server

Container 107 on the Proxmox host serves <https://kobyte.master3307.org>: the website, all launcher versions and sync.
Everything that has to last is on the emergency HDD in `/mnt/emergency-hdd/Kobyte`, connected as `/srv/kobyte`:

-   `files/`: every launcher version, made by `scripts/release.mjs`, and in `files/launcher/` a few files that very old
    Minecraft versions need
-   `files/packs/`: our own packs, written by the dashboard
-   `sync/`: the database and the files of people who use sync, and crash reports
-   `admin/`: the dashboard's database and all versions of our packs

## Update it

**The website, the servers and the dashboard update themselves.** After a push to `master`, GitHub runs the checks, saves the
result in two branches and calls <https://kobyte.master3307.org/hook>. All of it takes about two minutes:

-   `site`: the finished website. `hook.mjs` downloads it and puts it online.
-   `servers`: the servers and the finished dashboard. `hook.mjs` may not replace them, so it only starts `deploy/kobyte-update`.
    That restarts the servers if they changed and checks that they answer. If not, the old version comes back.

If something goes wrong, the old version stays online, and this says why:

```sh
pct exec 107 -- journalctl -u kobyte-hook -u kobyte-update
```

Both also look once an hour by themselves, in case the server was off when GitHub called. A version that did not work is not
tried again; the next push is. A new version may only add to the databases, never change or remove, or the old one could not
come back.

This only happens when something in `website/`, `app/` or `server/` changed (`.github/workflows/website.yml`). To go back to an
older version, run its checks again on GitHub. Never edit the two branches by hand, they are replaced each time.

The call is signed with the text in `/etc/kobyte/hook-secret` in the container. GitHub has the same one under Settings →
Webhooks (content type `application/json`, only the event "push").

**The setup doesn't update itself:** the services, nginx, Node.js and what is open to visitors, so everything in `deploy/`. A
push alone can't open anything. From the home network, each command prints a line to run on the Proxmox host:

```sh
server/deploy/deploy.sh         # the setup
server/deploy/deploy.sh files   # launcher versions, and files for old Minecraft versions, from release/
```

## Try it on your computer

```sh
node server/dev.mjs          # both servers with made-up accounts; the sign-ins are in testServer/sign-in.json.
                             # Delete testServer/ to start over.
node server/dev.mjs code     # the code for the dashboard
node --test server/*.test.mjs
```

Then start the website (`pnpm dev` in `website/`) for <http://localhost:5173/app>, and the dashboard (`pnpm dev` in `app/`)
for <http://localhost:5174/admin/>.

## Sync

`sync.mjs` needs only Node.js 26. The rules:

-   An account has a name, a password and maybe a picture, but no email address. A forgotten password can only be reset with
    the recovery key, which is shown once. Without it and without a connected device, nobody can get back in, me included.
-   Everyone can turn on two-step sign-in in My Kobyte. The recovery key turns it off, except for admins.
-   Passwords are stored with Argon2id, keys and device tokens as hashes. IP addresses stay in memory for the limits and are
    never saved.
-   Files are not end-to-end encrypted: whoever runs the server could read them.
-   3 GB are free, 13 GB with the paid plan, and the admin can lift the limit for an account. When a plan ends, nothing is deleted, but new uploads need free space.
-   `accounts.json`, mods and programs are refused. Mods are synced as a list and downloaded from their own source.
-   Deleting an account removes its rows and files at once. There are no backups that could bring it back.
-   Accounts nobody used for a year are deleted, and empty ones after a week. Paid accounts stay.

## Dashboard

`admin.mjs` runs as its own user. It can't open synced files; it asks the sync server for the list of accounts and crashes over
a local socket. An admin is a normal Kobyte account that also has a code from an authenticator app: the sync server checks the
name and password, the dashboard checks the code, also when an admin signs in to My Kobyte. Publishing and deleting a pack ask for a new code.

Make an account at <https://kobyte.master3307.org/app>, then make it an admin, or give an admin a new code, on the Proxmox
host. The account gets a new code then, because an admin's key is only in the dashboard's database. It asks for the
account's password, and takes away the account's limit so that it is never deleted for being unused:

```sh
pct exec 107 -- runuser -u kobyte-admin -G kobyte -- env ADMIN_DATA=/srv/kobyte/admin PACKS_FOLDER=/srv/kobyte/files/packs SYNC_SOCKET=/run/kobyte/admin.sock /opt/node/bin/node /opt/kobyte/admin.mjs set-admin NAME
```

A new password for the account counts for the dashboard too. Browsers that are signed in there stay so for up to 12 hours,
or until you sign them out under Security.

Downloads of our packs are counted without knowing whose they are: nginx sends the dashboard only the name of the file.
For the launcher, the download page tells the sync server that there was one more (`/sync/downloads`). It keeps only the
number, and leaves out whoever is signed in as an admin.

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
