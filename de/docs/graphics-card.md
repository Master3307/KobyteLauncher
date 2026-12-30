# Grafikkarte auswählen

> Viele Laptops haben zwei Grafikkarten. So nimmt Minecraft die schnelle.

https://kobyte.master3307.org/de/docs/graphics-card

## Nachsehen, welche benutzt wird

Drück im Spiel F3. Rechts steht der Name der Grafikkarte. Bei manchen Laptops musst du Fn und F3 drücken.

## Windows

Öffne die Windows-Einstellungen und geh zu System, Bildschirm, Grafik. Füge die `javaw.exe` hinzu, mit der Minecraft läuft, und stell sie auf hohe Leistung. Hat der Launcher Java geladen, liegt sie in seinem Ordner `runtimes`.

## Linux

Wähle bei der Instanz **Settings**, dann **Commands**. Stell **Enable commands** auf **Yes** und trag für eine NVIDIA-Karte das als **Wrapper command** ein:

```sh
prime-run %command%
```

`prime-run` muss installiert sein. Unter Arch Linux steckt es im Paket `nvidia-prime`. Bei AMD und Intel nimmst du `env DRI_PRIME=1 %command%`.

![Die Befehle einer Instanz. Der „Wrapper command“ ist das letzte Feld.](https://kobyte.master3307.org/docs/pictures/commands-dark.webp)
