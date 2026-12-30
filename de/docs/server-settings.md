# Arbeitsspeicher und Java für Server

> Ein Server hat eigene Einstellungen für Arbeitsspeicher und Java. Sie stehen in seiner Startdatei.

https://kobyte.master3307.org/de/docs/server-settings

## Startdatei öffnen

Beende den Server und wähle bei ihm **Open Folder**. Öffne unter Windows `LaunchServer.bat`, unter Linux und macOS `LaunchServer.sh` in einem Texteditor. Manche Modpacks bringen eine eigene Startdatei mit. Sieh dann auf der Hilfeseite des Modpacks nach.

## Was du ändern kannst

- **Arbeitsspeicher**: `maxmemory` unter Windows, `MEMORY` unter Linux und macOS. Vorgegeben ist `2G`. Schreib `4G` für 4 GB, nicht `4GB`.
- **Java-Version**: `javapath` oder `JAVAPATH`: der Pfad zum Java-Programm. Wenn du den Server aus dem Launcher startest, nimmt er vielleicht stattdessen das Java von Minecraft.
- **Java-Argumente**: `jvmargs` oder `JVMARGS`: weitere Optionen, innerhalb der Anführungszeichen.

Speichere die Datei und starte den Server neu.
