# Changelog

This changelog only contains the changes that are unreleased. For changes for individual releases, please visit the
[releases](https://github.com/Master3307/KobyteLauncher/releases) page on GitHub.

## 0.2.0.0

### New Features
- A Skins page: collect skins from files, folders, links, Essential and player names, turn them in 3D and wear them
- Paint skins, with glowing and blinking eyes, look at capes, and share skins with only the details you choose
- Add Pack is one page now: find packs, make your own, or import files, folders, links and other launchers' instances
- Kobyte packs are .mrpack files that also bring the picture, memory and disabled mods. Other launchers open them, too
- Share only the mods of an instance, or add the mods of such a file to another one
- Check Pack finds missing and doubled mods, broken settings, damaged files and worlds, and can fix a lot of it
- Change Keys shows which keys several mods use, and finds free ones
- Edit Mods is one clear table with search, and Add Mods is on every instance and server
- Instances and servers have new cards, and shortcuts to create, download and import
- The mod loader is a list with logos, and Minecraft versions show the icon the game had back then
- Notifications look like the launcher, show their whole text and also work over other windows of it
- Edit Mods, Add Mods, worlds, crash helper and scans no longer block the rest of the launcher
- The mod scan also uses a list of known malware from our server, which never learns what mods you have
- Skins, logo colours and the server list can be synced (sync isn't open yet)
- Pick a Quick Play server from the servers saved in the game
- The Tools page is a clear list, and each button says what it does
- Change the Minecraft version of an instance, up or down, with its mods, packs and worlds
- Changing the version of the mod loader checks which mods work with it, and updates them
- Updating mods only picks versions that work together, and says why others stay as they are
- Mods are scanned for malware before a game starts, with a warning that can't be clicked away at once
- Mods that are malware beyond doubt are blocked. A setting turns that off, after asking
- Scan Mods checks your library, files, folders and links, and says if a file isn't from Minecraft
- New tools: update all mods, scan mods, backups, worlds, crash helper, system info, storage, unused Java
- Logs of what scans, updates, version changes, backups and games did, in logs/activity
- A new look like our website: calmer colours, a clear menu, and the main button of each page stands out
- The settings are sorted into sections, and each one says what it does without pointing at it
- Your own date format, with an example while you type
- The Accounts page starts with the account in use, and shows all buttons instead of a right-click menu
- The About page shows who made the launcher, with the pictures of ATLauncher's contributors
- The loading animation is our own falling blocks, in the colours of the theme

### Fixes
- Choosing a folder for an export did nothing
- A download that kept timing out was retried forever
- An outdated copy of a downloaded file was never replaced
- Refreshing the metadata of disabled mods didn't find them
- The settings always showed the first language, and changed to a new one only once
- The Accounts tab forgot the selected account when something changed
- Closed windows and pack cards stayed in memory
- The checkbox for ARM support changed the recycle bin setting instead
- Exports for MultiMC brought your own Java path and commands along
- Disabled packs were listed twice, and changing the theme could stop halfway
- A copy that failed looked like it had worked
- The Instances tab opens faster with many instances

### Misc
- Linux packages (.deb, .rpm) and a Windows setup are part of each release
- The log file is called kobytelauncher.log
