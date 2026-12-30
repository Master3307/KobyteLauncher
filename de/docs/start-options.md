# Startoptionen

> Optionen für Verknüpfungen und das Terminal, zum Beispiel um eine Instanz direkt zu starten.

https://kobyte.master3307.org/de/docs/start-options

## So benutzt du sie

Häng sie hinten an den Befehl, der den Launcher startet:

```sh
java -jar DATEI.jar --launch="Meine Instanz" --close-launcher
```

## Die nützlichsten

- **--launch**: Startet die Instanz mit diesem Namen.
- **--launch-server**: Startet den Server mit diesem Namen.
- **--close-launcher**: Schließt den Launcher, nachdem die Instanz gestartet ist.
- **--no-console**: Blendet das Konsolenfenster aus.
- **--working-dir**: Nimmt diesen Ordner für Instanzen, Einstellungen und alles andere.
- **--debug**: Schreibt mehr Einzelheiten ins Log.
