# Server memory and Java

> A server has its own settings for memory and Java, in its start file.

https://kobyte.master3307.org/swg/docs/server-settings

## Open the start file

Stop the server and choose **Open Folder** on it. Open `LaunchServer.bat` on Windows, or `LaunchServer.sh` on Linux and macOS, in a text editor. Some modpacks bring their own start file instead, so look at the pack’s help page for those.

## What to change

- **Memory**: `maxmemory` on Windows, `MEMORY` on Linux and macOS. The default is `2G`. Write `4G` for 4 GB, not `4GB`.
- **Java version**: `javapath` or `JAVAPATH`: the path to the Java program. When you start the server from the launcher, it may use the Java that Minecraft provides instead.
- **Java arguments**: `jvmargs` or `JVMARGS`: extra options, inside the quotation marks.

Save the file and start the server again.
