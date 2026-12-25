# Contributing

Any help is welcome. Please open an [issue](https://github.com/Master3307/KobyteLauncher/issues) before you make a change,
so we can talk about it first. Follow the [code of conduct](CODE_OF_CONDUCT.md).

- **Bugs and ideas:** open an [issue](https://github.com/Master3307/KobyteLauncher/issues) or write to
  <hirmerkorbinian122@gmail.com>.
- **Security problems:** by email only, see [SECURITY.md](SECURITY.md).
- **Problems that ATLauncher has too:** best fixed [there](https://github.com/ATLauncher/ATLauncher), so both benefit.
- **Pull requests:** send them to `master` and fill out the template. Pictures help when something looks different.

## Build and run

You need Java 8 or newer. Gradle gets everything else.

```sh
./gradlew build
```

This puts the files for Windows, Linux and macOS in `dist/`. To try your changes:

```sh
./gradlew run --args="--debug --working-dir=testLauncher"
```

Keep `--working-dir=testLauncher`, or the launcher puts its files in the main folder of the project.

VSCode, VSCodium and IntelliJ IDEA find ready-made settings to start the launcher.

## Before you send it

```sh
./gradlew test
./gradlew checkLicenses
```

Every Java file starts with a license header. `./gradlew updateLicenses` adds it to new files. See
[TESTING.md](TESTING.md) for how tests are written.

## Add a theme

1. Create `MyTheme.java` in `src/main/java/com/atlauncher/themes/`. Extend `Dark` or `Light`.
2. Create `MyTheme.properties` in `src/main/resources/com/atlauncher/themes/` with your colours. The other themes there are
   good examples.
3. Add it to the list in `src/main/java/com/atlauncher/viewmodel/impl/settings/GeneralSettingsViewModel.java`.

Themes use [FlatLaf](https://github.com/JFormDesigner/FlatLaf). Its
[default values](https://github.com/JFormDesigner/FlatLaf/tree/main/flatlaf-core/src/main/resources/com/formdev/flatlaf)
show what you can change. While the launcher runs with `./gradlew run`, `Ctrl + Shift + Alt + X` shows the properties of
what you point at, and `Ctrl + Shift + Alt + Y` lists all values.

## Add a language

The launcher is only in English so far.

1. Run `./gradlew generatePots`. It collects all texts in `build/gettext/translations.pot`.
2. Remove duplicates. `msguniq` and `msgattrib` are part of GNU gettext:

   ```sh
   msguniq build/gettext/translations.pot -o build/gettext/template.pot
   ```

3. Translate that file with a tool such as [Poedit](https://poedit.net) and save it as `build/gettext/de-DE.po`, with your
   language and country in the name.
4. Copy the finished texts into the launcher. This leaves out comments, because the launcher can't read all of them:

   ```sh
   mkdir -p src/main/resources/assets/lang
   msgattrib --translated --no-fuzzy build/gettext/de-DE.po | grep -v '^#' > src/main/resources/assets/lang/de-DE.po
   ```

5. If your language is missing in `src/main/java/com/atlauncher/data/Language.java`, add it there.

## Keys and addresses

They are in `src/main/java/com/atlauncher/constants/Constants.java`. The CurseForge key and the Microsoft client ID
are empty until ours are approved, so nobody can sign in and CurseForge is off. Never use ATLauncher's. Crash reports
go to our own server, to the address in `SENTRY_DSN`.

If you make your own fork, use your own keys and servers.

## Make a release

The version is in `src/main/resources/version`, as `Reserved.Major.Minor.Revision`. Raise Major for large changes, Minor for
small ones and Revision when you only fix bugs. `.Beta` at the end marks a version that isn't released yet.

1. Remove `.Beta` from the version, check `CHANGELOG.md` and push.
2. Start the "Application" workflow by hand on GitHub. It tests everything, makes the Windows, macOS and Linux files,
   publishes them on GitHub Releases, raises the version and updates the download page.
3. Once the launcher looks for updates by itself, it also needs signed files on our own server:
   `node scripts/release.mjs --help` shows the steps, and `server/deploy/deploy.sh files` uploads them.

## Add one of our own packs

They appear in the launcher under Add Pack, in the Kobyte tab.

1. Export the pack in the launcher as a Kobyte pack. Only include files that may be shared.
2. Open the dashboard at https://kobyte.master3307.org/admin/, choose Packs and upload the file. Nobody sees it yet.
3. Check the page of the pack, add a picture and publish it. Later versions work the same way.
