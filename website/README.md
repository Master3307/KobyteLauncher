# Kobyte Launcher website

React and TypeScript, turned into plain HTML files at build time. Needs Node.js 26 and pnpm.

```sh
pnpm install
pnpm dev        # preview while editing
pnpm build      # get the Discord picture and write the site to dist/
pnpm preview    # preview dist/
pnpm lint && pnpm typecheck && pnpm test
pnpm check:live # fails while the privacy page still has open points
```

- Settings, links and the release switch: `src/config.ts`
- Contact address and issue tracker: `bugs` in `package.json`
- All texts: `src/locales/<language>/`. `site.json` has the short ones, `manager.json` My Kobyte and the Android app, `docs.json` the
  guides and `legal.json` the privacy page, terms and licence. English and German are ours, so change both together. The others
  come from [Weblate](https://weblate.master3307.org/engage/kobyte/)
- English is at `/`, the others at `/<language>`. Each folder in `src/locales` is a language, nothing else has to be changed
- Documentation pages: `src/docs/` has what is on them and where links lead, `docs.json` the texts
- The guides without internet: the build also writes them to `offline/`, and the launcher's build packs them into its jar
- Discord picture: `fetch-avatar.js` saves it at build time through the profile API of the HomeSite repo, so visitors
  never connect to Discord. It changes on the website with the next build
- Picture for shared links: `social-card.html`, saved as `public/hotlink-ok/social-en.png` and `social-de.png` (see below).
  Cloudflare lets other websites show pictures only from a folder with this name
- Installing the website as an app: `src/manifest.json`, made for each language by `src/render.tsx`. No service worker, because browsers no
  longer need one and it could show old pages. Its name and light cube differ from the launcher and the Android app, so people
  can have all of them. `keywords` is not in the standard, but the extension "PWAs for Firefox" uses it. The pictures
  `app-wide` and `app-narrow` are screenshots of the home page.
- Search engines: the tags and `sitemap.xml` come from the page list in `src/render.tsx` at every build, so new pages are in it by
  themselves. A page gets a new date there when its text differs from the last published one in the branch `site`.
  `/sitemap` is the same list with links for people
- Brand page: `src/pages/Brand.tsx`. Its files in `public/brand` and the list `src/brand.json` are made by
  `node ../branding/make.mjs` (all, takes some minutes) or `node ../branding/make.mjs cube grid` (only these). Colours, sizes,
  styles and movements are at the top of that script. Don't edit the files by hand. All of them together are about 110 MB, and every
  new version stays in the repository's history, so only make again what changed
- Own colours on the brand page: `src/customBrand.ts` (window, downloads) and `src/brandColours.ts` (which colour becomes which)
- Light/dark switch: `public/theme.js`, a plain script that runs before the page is drawn. It also replays the logo on the home page
- Disclaimer: `src/components/Disclaimer.tsx`

## Picture for shared links

After changing `social-card.html`, make both pictures again:

```sh
for lang in en de; do
  chromium --headless --allow-file-access-from-files --hide-scrollbars --window-size=1200,630 \
    --screenshot="public/hotlink-ok/social-$lang.png" "file://$PWD/social-card.html#$lang"
done
```

## Web server

The live site is set up in [server/](../server/README.md). Elsewhere, serve `dist/` as static files. Try `$uri`, then `$uri.html`, and use `/404.html` with status 404 for
everything else. In nginx: `try_files $uri $uri.html =404;` and `error_page 404 /404.html;`. Each language has its own, such as
`/de/404.html`, see `server/deploy/nginx.conf`.

## Releases

Once `released` is `true`, the download page reads `/files/latest.json`, so new releases need no rebuild. `versions.json` next to it is a list of all releases in
the same form. `scripts/release.mjs` writes both:

```json
{
  "version": "1.0.0",
  "date": "2027-01-31",
  "files": [
    {
      "format": "jar",
      "url": "/files/kobyte-1.0.0.jar",
      "signatureUrl": "/files/kobyte-1.0.0.jar.sig",
      "size": 12300000,
      "sha256": "64 hex characters"
    }
  ],
  "stores": [{ "format": "linux-flathub", "url": "https://flathub.org/apps/APP_ID" }]
}
```

Formats for `files`: `windows-setup`, `windows-portable`, `macos-app`, `linux-deb`, `linux-rpm`, `jar`. Formats for
`stores`: `linux-aur`, `linux-aur-bin`, `linux-flathub`. Leave out what a version does not have. The release needs a matching `v1.0.0` tag on GitHub.
