# Choose the graphics card

> Many laptops have two graphics cards. Make sure Minecraft uses the fast one.

https://kobyte.master3307.org/swg/docs/graphics-card

## See which one is used

Press F3 in the game. The name of the graphics card is on the right. On some laptops you have to press Fn and F3.

## Windows

Open the Windows settings and go to System, Display, Graphics. Add the `javaw.exe` that Minecraft runs with and set it to high performance. If the launcher downloaded Java, it is in the launcher’s `runtimes` folder.

## Linux

Choose **Settings** on the instance, then **Commands**. Set **Enable commands** to **Yes** and enter this as **Wrapper command** for an NVIDIA card:

```sh
prime-run %command%
```

`prime-run` has to be installed. On Arch Linux it is in the package `nvidia-prime`. For AMD and Intel, use `env DRI_PRIME=1 %command%`.

![The commands of an instance. The wrapper command is the last field.](https://kobyte.master3307.org/docs/pictures/commands-dark.webp)
