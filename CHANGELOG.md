# Changelog

This changelog only contains the changes that are unreleased. For changes for individual releases, please visit the
[releases](https://github.com/Master3307/KobyteLauncher/releases) page on GitHub.

## 3.4.44.0

### This is a demo
- You can't sign in with Microsoft yet, because that needs Mojang's approval first
- So you can't install, import or play packs, only look at them; setting up servers works without an account
- CurseForge is switched off until we have our own access, and sync isn't open yet
- The files are not signed, so Windows and macOS warn you, and the demo doesn't update itself

### New Features
- Add sync for settings, pack lists, worlds, configs and screenshots, in the settings under Sync
- Add accounts for sync with a name, password and picture; no email address is needed
- Sign in to sync with the browser: if you are signed in there, you only have to allow it
- Add a page on the website and an Android app to see and manage what is synced
- Add a tray icon that works on Linux, also on Wayland, and can start your latest instances
- Add a setting for the colour of the tray icon: automatic, coloured, white or black
- The logo has the colours of the theme or your own: in the window, the tray, the start picture and more
- Add a button that opens our website, next to the one for GitHub
- Add a tab with our own packs to the Packs page
- Cache Forge/NeoForge processing to save on memory and time during an install, up to 58% faster [#623]
- Create launcher_log.txt to capture STDOUT/ERR messages along with some logging performance tweaks [#1011]

### Fixes
- When an instance becomes corrupt, attempt to recover it on launch [#878]
- Servers can be set up without an account
- Issue where Create Pack sometimes opened without a chosen version, so nothing could be created
- Show Chinese, Japanese and Korean text instead of empty boxes on Windows and Linux
- The Java that comes with the launcher on Windows is up to date, also for 32 bit
- On macOS, instances are saved outside the app, so replacing it with a new version keeps them
- Filters on the Packs page also work when changed while the list is still loading
- Issue where no thumbnail url is coming through for a pack causing an error to be thrown
- Lower memory usage in a bunch of places, reducing overall memory use by up to 89% [#623]
- Cache remote images to save on processing and memory usage [#623]

### Misc
- Remove usage statistics and the counters for launcher starts, pack installs and play time
- Crash reports go to our own server, are off by default and can be turned on under Logging
- Remove the "Enable Logging" setting, which mostly controlled those counters
- Rename the launcher to Kobyte Launcher, with new icons and an orange accent; old settings are kept
- Updates come from our own server and are only installed when signed; off until the server is set
- Get Minecraft and mod loader versions straight from their makers, not from ATLauncher's servers
- Remove ATLauncher's own packs, the News tab and the search across all platforms
- Logs are uploaded to mclo.gs, and the network check in Tools keeps its results on your computer
- Packs without a picture show just the launcher icon
- Show who makes Kobyte Launcher on the About page and stop cutting off the contributors' names
- Use one background colour for panels, text and scroll areas in every theme, and fix missing theme colours
- Make empty checkboxes and faint button texts readable in the themes that hid them
- Remove the Nodecraft advert, ATLauncher's social links and the "Help Translate" button
