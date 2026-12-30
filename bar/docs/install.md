# Install the launcher

> Pick the download for your system and follow the steps below.

https://kobyte.master3307.org/bar/docs/install

## Download it

All files are on the [download page](https://kobyte.master3307.org/bar/download). If you are not sure which one you need: take the setup on Windows, the .zip on macOS and the AppImage on Linux.

The files are not signed for Windows and macOS, because the certificates cost money every year. So both systems warn you the first time. How to open them anyway is written below. Only do that with files from our download page.

## Windows

**Setup** is the easy way. Run the file and follow the steps. It also downloads Java for you.

**Portable** is a single file with no installation. Put it in an empty folder of its own first, because everything is saved next to it. You have to install [Java 17](https://adoptium.net/temurin/releases/?version=17) yourself.

If Windows says that it protected your PC, choose “More info” and then “Run anyway”.

## macOS

1. Install [Java 17](https://adoptium.net/temurin/releases/?version=17).
2. Unpack the download and move the app to your Applications folder.
3. Open the app. macOS says that it can’t check it and doesn’t open it.
4. Open the System Settings, then “Privacy & Security”, scroll down and choose “Open Anyway”. This is only needed once.

Your instances are saved in `~/Library/Application Support/.kobytelauncher`, not in the app. They stay when you replace it with a new version.

## Linux

### Any distribution: AppImage

One file with everything in it, Java too. Nothing gets installed. There is one for computers with a 64-bit Intel or AMD processor and one for ARM64, like the Raspberry Pi 5.

1. Download the .AppImage file and put it where you want to keep it.
2. Allow it to run: in your file manager under “Properties”, or with `chmod +x FILE.AppImage`.
3. Double-click it.

Your instances are saved in `~/.local/share/kobytelauncher`, the same folder the other Linux packages use. The launcher tells you when there is a new version. Then download the new file and delete the old one. AppImage managers like Gear Lever can do that for you, and with AppMan you can install it with `appman -e Master3307/KobyteLauncher kobytelauncher`. If nothing opens, start it in a terminal with `--appimage-extract-and-run` behind its name.

### Debian and Ubuntu

Download the .deb file, open a terminal in that folder and run this with the name of your file. It installs Java too.

```sh
sudo apt install ./FILE.deb
```

### Fedora and RHEL

Do the same with the .rpm file:

```sh
sudo dnf install ./FILE.rpm
```

### Arch Linux and Flathub

There is no package in the AUR or on Flathub yet. Use the AppImage until then.

## Jar file, for any system

Install [Java 17](https://adoptium.net/temurin/releases/?version=17), put the file in an empty folder of its own and start it there:

```sh
java -jar FILE.jar
```
