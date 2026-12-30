# Launcher installieren

> Wähle den Download für dein System und folge den Schritten.

https://kobyte.master3307.org/de/docs/install

## Herunterladen

Alle Dateien findest du auf der [Download-Seite](https://kobyte.master3307.org/de/download). Wenn du nicht weißt, welche du brauchst: Nimm das Setup für Windows, die .zip-Datei für macOS und das AppImage für Linux.

Die Dateien sind für Windows und macOS nicht signiert, weil die Zertifikate jedes Jahr Geld kosten. Beide Systeme warnen dich deshalb beim ersten Mal. Unten steht, wie du sie trotzdem öffnest. Mach das nur bei Dateien von unserer Download-Seite.

## Windows

**Setup** ist der einfache Weg. Starte die Datei und folge den Schritten. Java wird dabei gleich mit heruntergeladen.

**Portable** ist eine einzelne Datei ohne Installation. Leg sie zuerst in einen eigenen leeren Ordner, denn alles wird daneben gespeichert. [Java 17](https://adoptium.net/temurin/releases/?version=17) musst du selbst installieren.

Wenn Windows meldet, dass es deinen PC geschützt hat, wähle „Weitere Informationen“ und dann „Trotzdem ausführen“.

## macOS

1. Installiere [Java 17](https://adoptium.net/temurin/releases/?version=17).
2. Entpacke den Download und zieh die App in den Ordner „Programme“.
3. Öffne die App. macOS meldet, dass es sie nicht prüfen kann, und öffnet sie nicht.
4. Öffne die Systemeinstellungen, dann „Datenschutz & Sicherheit“, scrolle nach unten und wähle „Dennoch öffnen“. Das ist nur einmal nötig.

Deine Instanzen liegen in `~/Library/Application Support/.kobytelauncher`, nicht in der App. Sie bleiben also da, wenn du sie durch eine neue Version ersetzt.

## Linux

### Jede Distribution: AppImage

Eine Datei, in der alles steckt, auch Java. Installiert wird nichts. Es gibt eine für Computer mit einem 64-Bit-Prozessor von Intel oder AMD und eine für ARM64, zum Beispiel für den Raspberry Pi 5.

1. Lade die .AppImage-Datei herunter und lege sie dorthin, wo sie bleiben soll.
2. Erlaube, sie auszuführen: im Dateimanager unter „Eigenschaften“ oder mit `chmod +x DATEI.AppImage`.
3. Öffne sie mit einem Doppelklick.

Deine Instanzen liegen in `~/.local/share/kobytelauncher`, im selben Ordner wie bei den anderen Linux-Paketen. Der Launcher sagt dir, wenn es eine neue Version gibt. Lade dann die neue Datei herunter und lösche die alte. Programme wie Gear Lever nehmen dir das ab, und mit AppMan installierst du ihn mit `appman -e Master3307/KobyteLauncher kobytelauncher`. Wenn sich nichts öffnet, starte sie im Terminal mit `--appimage-extract-and-run` hinter ihrem Namen.

### Debian und Ubuntu

Lade die .deb-Datei herunter, öffne in dem Ordner ein Terminal und führe das mit dem Namen deiner Datei aus. Java wird mitinstalliert.

```sh
sudo apt install ./DATEI.deb
```

### Fedora und RHEL

Genauso mit der .rpm-Datei:

```sh
sudo dnf install ./DATEI.rpm
```

### Arch Linux und Flathub

Im AUR und auf Flathub gibt es noch kein Paket. Nimm bis dahin das AppImage.

## Jar-Datei, für jedes System

Installiere [Java 17](https://adoptium.net/temurin/releases/?version=17), leg die Datei in einen eigenen leeren Ordner und starte sie dort:

```sh
java -jar DATEI.jar
```
