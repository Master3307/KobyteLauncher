# Changelog

This changelog only contains the changes that are unreleased. For changes for individual releases, please visit the
[releases](https://github.com/Master3307/KobyteLauncher/releases) page on GitHub.

## 0.2.0.2

### New Features

- Sync runs in the background: the bar is at the bottom, and playing pauses it until the game is closed
- Import, export, backups, copying and deleting show how far they are
- Installed Kobyte packs have an Update button when there is a new version, worlds and own mods stay
- Connected devices can be renamed on the Sync page, in My Kobyte and in the Android app
- AppImage for Linux: one file with Java inside, for any distribution, and AppImage managers can update it
- The AppImage is also there for 64-bit ARM, such as a Raspberry Pi 5
- Until you can sign in here, your ATLauncher instances are on the Instances page, and ATLauncher starts them
- Import from ATLauncher: choose which settings, instances, servers and backups to copy
- Languages: everybody can help translate, and the settings show how far each language is
- The guides are in the launcher's folder too, under docs, to read them without internet
- The logo's block glows where it is large, as on the website; Detailed Logo in the settings turns it off

### Fixes

- Chinese, Japanese and Korean text on macOS is no longer shown as empty boxes
- A sync no longer brings back what was deleted, or overwrites what was changed, while it was running

### Misc

- The macOS app has an ID of its own, so macOS no longer mixes it up with ATLauncher
- Uninstalling on Windows without questions, as winget and Scoop do, keeps your instances
