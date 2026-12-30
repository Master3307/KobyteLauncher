# Start options

> Options for shortcuts and the terminal, for example to start an instance directly.

https://kobyte.master3307.org/bar/docs/start-options

## How to use them

Add them to the end of the command that starts the launcher:

```sh
java -jar FILE.jar --launch="My instance" --close-launcher
```

## The most useful ones

- **--launch**: Starts the instance with this name.
- **--launch-server**: Starts the server with this name.
- **--close-launcher**: Closes the launcher after the instance has started.
- **--no-console**: Hides the console window.
- **--working-dir**: Uses this folder for instances, settings and everything else.
- **--debug**: Writes more details to the log.
