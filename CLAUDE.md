# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

This is a fork of ATLauncher, a Minecraft launcher (Java Swing desktop app), being turned into **Kobyte Launcher**. Visible names are Kobyte's. Java packages and the licence headers of inherited files are still ATLauncher's, and new files get ours from `LICENSEHEADER`; its servers are no longer used. The roadmap is in `PLAN.md`, which is gitignored and may be missing; read it first if it exists. `upstream` is ATLauncher's repository, so keep changes to inherited files small to make merges easier.

## Commands

Launcher (from the root):

```sh
./gradlew run --args="--debug --working-dir=testLauncher"   # always set working-dir, or files land in the repo root
./gradlew build                                             # Windows, Linux and macOS files in dist/
./gradlew :test                                             # unit tests, always run on JDK 17
./gradlew :test --tests 'com.atlauncher.workers.RemoteImageCacheTest'
./gradlew uiTest                                            # tests tagged "ui"; needs a display (CI uses xvfb)
./gradlew checkLicenses                                     # CI fails if a new Java file has no licence header
./gradlew updateLicenses                                    # adds the header
```

Website (from `website/`, pnpm only): `pnpm dev`, `pnpm build`, `pnpm preview`, `pnpm lint`, `pnpm typecheck`, `pnpm test`. One test: `pnpm vitest run -t 'part of its name'`.

## Constraints

- Compiled with JDK 17 but limited to Java 8 APIs and bytecode. Several dependencies are pinned for this reason; see the comments in `build.gradle` before updating them.
- Comment what we write in the usual form: Javadoc in Java, `/** */` in TypeScript and JavaScript, a line at the top of scripts and styles. Say what it is for, why, and what surprises, not what the code says anyway. In inherited files, only comment our own parts.
- Wrap text shown to users in `GetText.tr("...")`. Classes with visible text implement `RelocalizationListener` and set it again in `onRelocalization()`.
- Forks must not use ATLauncher's Microsoft client ID, CurseForge API key, Mixpanel token, CDN or packs. The IDs and addresses are in `constants/Constants.java`. The Microsoft ID and CurseForge key are empty until ours are approved: nobody can sign in, the window says "Demo", and CurseForge is off in `config.json`.
- `CHANGELOG.md` lists unreleased changes only, in lines of about 100 characters. The version is in `src/main/resources/version` (`Reserved.Major.Minor.Revision[.Beta]`). It is our own numbering from 0.1.0.0 on; keep it when merging ATLauncher's 3.4 versions.

## Launcher architecture

Paths are below `src/main/java/com/atlauncher/`.

- **Startup:** `App.main` parses arguments, prepares folders (`FileSystem`), loads `Settings`, then the theme, and calls `Launcher.loadEverything()`. That fills the static managers in a fixed order: config, Minecraft versions, accounts, instances, servers. `App.settings` and `App.launcher` are global state used everywhere.
- **Storage:** there is no database. `FileSystem` defines every path; managers read and write JSON through `Gsons`. Accounts, including tokens, are plain text in `configs/accounts.json`. On Linux the base folder is the one containing the jar, unless `--working-dir` is set.
- **Instances:** `data/Instance` extends `data/minecraft/MinecraftVersion`, so an instance's `instance.json` is Mojang's version file plus a `launcher` object (`InstanceLauncher`) with this launcher's own data.
- **Installing:** every source (Modrinth, CurseForge, FTB, Technic, MultiMC, vanilla) has a subclass of `data/installables/Installable`. They all end in `workers/InstanceInstaller`, a large `SwingWorker` that also handles updates and servers. Mod loaders implement `data/minecraft/loaders/Loader`.
- **Compatibility:** `compat/` reads from the jars what each mod needs (`JarMod`), and `UpdateSolver` picks versions that fit together. `ModUpdates` uses it for updates and `VersionChange` for another Minecraft or loader. It only reads the parts of a file it needs from Modrinth (`RemoteFile`).
- **Mod scan:** `security/JarScan` looks for the signs in `Sign`, `ModScanner` remembers results by hash and decides what is blocked. `ScannerList` adds the list on our server (`website/public/scanner/list.json`), always loaded whole and compared here, so the server never learns which mods someone has. If you change the signs, raise the number in the name of its cache file. `Settings.blockMalware` must never be synced.
- **Pack check:** `check/PackCheck` looks for problems in an instance and gives `Finding`s, some with a fix (`compat/ModFix` for mods). `check/KeyBinds` finds keys used twice. Used by the cards, Tools and the window after a crash.
- **Skins:** `skins/` has the library, reading and painting PNGs, the 3D model and the share file (`SkinFile`); the page is `gui/tabs/skins/`. `website/src/manager/` (`png.ts`, `skins.ts`, `skinPainting.ts`, `skinModel.ts`) does the same in TypeScript for My Kobyte: change both together.
- **Import and export:** `gui/PackImporter` takes any file, folder or link, `packs/` finds other launchers' instances (shown by `gui/tabs/OtherLaunchersTab`) and reads mod lists. Clean up after an import only with `FileUtils.deleteUnpacked`, which leaves folders of the user alone. Our own format is an `.mrpack` plus `packs/PackDetails`, so other launchers open it. Never export commands or Java paths.
- **Logs:** the console has its own; `managers/ActivityLog` keeps what the launcher did in `logs/activity`. No tokens or account names in there.
- **Network:** use `network/Download` for files and `network/NetworkClient` for JSON; both use the shared OkHttp clients in `Network`. `LoaderVersions` gets the versions of every loader from its maker. A few files for old Minecraft versions are on our own server in `/files/launcher` (`release/launcher/` here). Platform APIs are in `utils/*Api.java`.
- **Switches:** `ConfigManager.getConfigItem("some.key", default)` reads `src/main/resources/config.json`, which turns platforms, loaders and other features on or off. Nothing is loaded from a server.
- **Sync:** optional, off by default. `managers/SyncManager` lists what can be synced, `sync/SyncRun` compares it with the server and keeps both when two computers changed the same thing, `sync/SyncApi` talks to `server/sync.mjs`. `sync/BrowserSignIn` waits on 127.0.0.1 until the user allows the launcher on the website's `/app` page. Never sync accounts, or anything that came from CurseForge's API.
- **Tray:** `dbus/LinuxTrayIcon` speaks the desktop's own protocol on Linux, other systems use Java's tray. Both show `gui/TrayMenu`; `data/TrayIconColour` is the setting for its colour.
- **Our own packs:** the Kobyte tab on the Add Pack page reads `/files/packs/packs.json` on our server, which the dashboard (`server/admin.mjs`) writes. They are normal `.mrpack` files.
- **No tracking:** `network/Analytics` is an empty stub, kept so the files calling it match upstream. When merging upstream, keep it empty and don't bring back pack or launch counters. Crash reports (`network/ErrorReporting`) need the user's consent (`Settings.enableErrorReporting`, off by default) and a `SENTRY_DSN`, which is empty for now.
- **Updates and releases:** `network/LauncherUpdate` reads `/files/latest.json` from our own server and checks its signature with `Constants.UPDATE_PUBLIC_KEY`. `scripts/release.mjs` signs and lists versions; the private key is only on the maintainer's computer.
- **UI:** Swing with FlatLaf. Newer tabs separate the view (`gui/tabs`) from a view model (`viewmodel/base` interfaces, `viewmodel/impl`) with RxJava; observe on `SwingSchedulers.edt()`. Older UI calls managers directly. `evnt/` has the listeners for theme, language and settings changes. Pages are a `Page` of `SectionHeader`s and rows (`SettingRow`, `AbstractToolPanel`); settings pages get their rows by themselves in `AbstractSettingsTab`. Use `PrimaryButton` for the one main button. No animations, and long texts as `TextLines`, not HTML labels, so that pages open at once. `Card` is the frame of instances, servers and packs, `LineIcon` draws the small icons. Windows with fields are a `SettingsForm`, lists with check boxes a `CheckTable`, and `WindowUtils.finishForm` gives a window its keys and size. On Linux, anything that moves has to call `Toolkit.sync()` after painting, or it stutters while the mouse is still (`KobyteProgressBarUI`, `SkinView`). `gui/AddMods`, `gui/Toaster` (notifications) and `utils/FilePicker` are shared. Open windows that don't need an answer with `gui/SideWindows`, so they don't block the launcher. The numbers of saved tabs differ from the ones on screen, see `UIConstants`. Whoever made a picture is named in the `CREDITS.txt` beside it.
- **Themes:** a class in `themes/` plus a `.properties` file with the same name in `src/main/resources/com/atlauncher/themes/`, registered in `viewmodel/impl/settings/GeneralSettingsViewModel.java`. Brand colours are in `ATLauncherLaf.properties`. `themes/Cube` gives the logo each theme's `Cube.block` and `Cube.cubes`, or the user's own colours; the website's list of them is `website/src/colours.ts`, and a test there compares both. `ThemesTest` checks that texts, buttons and check marks are readable in all of them. `ATLauncher` copies the look of ATLauncher 3.4; today's look is saved in `legacy/`, which git ignores.

UI tests in `src/test/java/ui` start the whole launcher against a mock server that answers with files from `src/test/resources/mocks`.

## Server

`server/` needs only Node.js, no packages. `sync.mjs` is public: accounts, sync and crash reports (`crashes.mjs`). `admin.mjs` is the dashboard's server: it runs as its own user, signs in with a Kobyte account that was made an admin plus an app code, publishes packs (`mrpack.mjs` checks them) and asks the sync server for accounts and crashes over a local socket. `shared.mjs` has the parts they share. Test with `node --test server/*.test.mjs`; `node server/dev.mjs` starts both with made-up data in `testServer/`. `deploy/` sets up the container that serves https://kobyte.master3307.org. The website, the servers and the dashboard update themselves: once the Website checks on `master` pass, GitHub saves the results in the generated branches `site` and `servers` and calls `hook.mjs`. So a push publishes them. Changes to the databases may only add, because `deploy/kobyte-update` goes back to the old servers if the new ones don't answer. `server/deploy/deploy.sh` changes the setup (services, nginx, what is open to visitors); run it only when asked. See `server/README.md`.

## Dashboard and Android app

`app/` (pnpm) has two pages that share the website's styles and parts: `admin/` is the dashboard, `phone/` the Android app, a Capacitor shell in `android/` around the website's manager. `#platform` in `website/src/manager/` is `web.ts` on the website and `phone/android.ts` in the app. See `app/README.md`.

## Website architecture

`website/` is React rendered to plain HTML at build time. `prerender.js` renders each entry in `src/render.tsx` into `dist/<page>.html`, and the German version into `dist/de/`; `vite.config.ts` does the same for `pnpm dev`. Pages work without JavaScript. `fetch-release.js` saves the list of GitHub releases into `src/releases.json` before the build, which the download page shows. They only load `public/theme.js` (light/dark switch, replay of the logo's animation), the download page also loads `/files/latest.json` and `versions.json` once `released` in `src/config.ts` is `true`, the brand page loads the script for own colours, and `/app` ("My Kobyte", `src/manager/`) needs JavaScript.

- Every page exists in English (`/`) and German (`/de`). Short texts are in `src/text.ts`; `Privacy` and `Support` have a separate `.de.tsx` file. Change both languages together.
- The files of the brand page (`public/brand`, `src/brand.json`) are made by `branding/make.mjs`: every logo, icon and banner in dark and light, orange and one colour, still and moving. Its switches are only CSS (`Brand.css`); own colours need JavaScript (`src/customBrand.ts`), which changes the colours of these files in the browser by the rules in `src/brandColours.ts`. If you change the greys or the orange in `make.mjs`, change them there too.
- Own colours for the whole website are picked in My Kobyte (`src/manager/Colours.tsx`), saved and applied by `public/theme.js`, and `[data-block]`/`[data-cubes]` in `base.css` make all shades from them. Use the variables there, never a fixed orange.
- Documentation pages are in `src/docs/`, with English and German side by side. Bold words are the launcher's own labels, so update them when a label or feature changes.
- `fetch-avatar.js` runs before the build and saves the Discord picture from HomeSite's profile API into `public/author/`. The website itself loads nothing from Discord.
- The contact address is defined only in `package.json` (`bugs.email`), the disclaimer only in `components/Disclaimer.tsx`.
- The privacy page describes what the launcher really does. When you change the hosts it contacts, stored data, sign-in or statistics, update `src/pages/Privacy.tsx`, `Privacy.de.tsx` and `privacyUpdated` in `src/config.ts`.
- Mark undecided facts with `<Open>`. `pnpm check:live` fails until none are left.
- No trackers, no cookies except the one for signing in, no fonts or scripts from other sites. Ask before adding a dependency.
