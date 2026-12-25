# Dashboard and Android app

Both use the website's styles and parts, so run `pnpm install` in `website/` first, then here.

-   `admin/`: the dashboard, at `/admin/` on the server. `pnpm dev` starts it, `server/README.md` says how to sign in.
-   `phone/`: the Android app. It shows the same page as "My Kobyte" on the website, inside a small app made with Capacitor.

## Build the Android app

You need JDK 21 and the Android SDK (`ANDROID_HOME`). The version comes from `src/main/resources/version`.

```sh
pnpm build:android
cd android
./gradlew assembleRelease
```

Android only installs signed apps, and updates only when they have the same signature. So the key has to be kept for good:
without it, everyone has to uninstall the app first. Make it once and keep a copy somewhere safe:

```sh
mkdir -p ~/.config/kobyte
keytool -genkeypair -keystore ~/.config/kobyte/android.jks -alias kobyte -keyalg RSA -keysize 4096 -validity 20000 -dname CN=Kobyte
```

Then write `~/.config/kobyte/android-key.properties`, which never belongs in the repo:

```properties
storeFile=/home/YOU/.config/kobyte/android.jks
password=THE PASSWORD
alias=kobyte
```

To try the app with the server on your computer, in the emulator:

```sh
VITE_SERVER=http://10.0.2.2:4400 pnpm build:android
cd android
./gradlew installDebug
```
