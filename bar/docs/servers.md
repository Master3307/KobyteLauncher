# Run a server

> Set up a Minecraft server on your own computer and play with friends.

https://kobyte.master3307.org/bar/docs/servers

## Create the server

- **With a modpack:** open the **Add Pack** tab and choose **Create Server** on the pack. Not every pack has this.
- **Without a modpack:** open the **Add Pack** tab, choose **Create Or Import**, pick the version and loader, and choose **Create Server**. Paper and Purpur are for plugins and only work for servers.

## Start it

1. Open the **Servers** tab and choose **Launch**.
2. The first time, the server stops by itself. Choose **Open Folder**, open `eula.txt` and read [Mojang’s rules](https://www.minecraft.net/en-us/eula).
3. If you agree, change `eula=false` to `eula=true`, save the file and launch the server again.

To stop it, type `stop` in the server window. Closing the window can damage the world.

![The Servers tab with one server and its button Launch.](https://kobyte.master3307.org/docs/pictures/servers-dark.webp)

## Join it

On the same computer, use the address `localhost`. In your home network, use the local address of the computer the server runs on. Friends outside your network can only join if you open port 25565 in your router. Turn on the whitelist first, so only people you know get in.
