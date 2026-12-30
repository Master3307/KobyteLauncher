/*
 * Kobyte Launcher, a fork of ATLauncher - https://github.com/Master3307/KobyteLauncher
 * Copyright (C) 2026 Korbinian Hirmer and Kobyte Launcher contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package com.atlauncher.packs;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.Gsons;
import com.atlauncher.data.Instance;
import com.atlauncher.data.MicrosoftAccount;
import com.atlauncher.data.minecraft.AssetIndex;
import com.atlauncher.data.minecraft.Library;
import com.atlauncher.managers.LogManager;
import com.atlauncher.repository.impl.InstanceMetadataRepository;
import com.atlauncher.utils.FileUtils;
import com.atlauncher.utils.Java;
import com.atlauncher.utils.MicrosoftAuthAPI;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Utils;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

/**
 * Lets people play before Mojang allows our own sign-in: shows the instances of an installed ATLauncher, and has
 * ATLauncher start them, which signs in by itself. Its accounts are not read, because they belong to its Microsoft ID,
 * which forks must not use. All of this is gone as soon as we can sign in.
 * <p>
 * The one exception is {@link com.atlauncher.data.Settings#useATLauncherSignIn}, which is off for everybody who doesn't
 * write it into the file by hand. With it, we start the instances ourselves, in ATLauncher's folder and with the sign-in
 * it saved. That is only read when somebody plays, and never changed, saved, logged or renewed: renewing needs
 * ATLauncher's ID, so about once a day ATLauncher has to start the game.
 */
public final class ATLauncherPacks {
    private static final String FLATPAK = "com.atlauncher.ATLauncher";

    private ATLauncherPacks() {}

    /**
     * Reads a few files of every instance, so not for the event thread
     *
     * @return the instances that ATLauncher can start, none when we can sign in ourselves
     */
    public static List<FoundPack> find() {
        // out of our own Flatpak, no other program can be started
        if (MicrosoftAuthAPI.canSignIn() || OS.isUsingFlatpak()) {
            return Collections.emptyList();
        }
        return OtherLaunchers.findATLauncher().stream().filter(pack -> getCommand(pack) != null)
            .collect(Collectors.toList());
    }

    /**
     * If we start them ourselves
     */
    public static boolean areStartedHere() {
        return App.settings.useATLauncherSignIn;
    }

    /**
     * @return the account that ATLauncher would play with, or null if its sign-in has to be renewed. It can't be renewed
     * here, and never gets into {@link com.atlauncher.managers.AccountManager}, which would save it.
     */
    public static MicrosoftAccount readAccount(FoundPack pack) throws IOException {
        Path configs = getBase(pack).resolve("configs");
        List<MicrosoftAccount> accounts;
        try {
            accounts = Gsons.DEFAULT.fromJson(read(configs.resolve("accounts.json")),
                new TypeToken<List<MicrosoftAccount>>() {}.getType());
        } catch (RuntimeException e) {
            // not only what Gson throws, and without the cause, which could quote the file
            throw new IOException("ATLauncher's accounts can't be read");
        }
        if (accounts == null || accounts.isEmpty()) {
            return null;
        }

        String chosen = getString(read(pack.folder.resolve(InstanceMetadataRepository.PRIMARY)), "launcher", "account");
        String last = getString(read(configs.resolve("ATLauncher.json")), "lastAccount");
        MicrosoftAccount account = Stream.of(chosen, last).filter(Objects::nonNull)
            .flatMap(name -> accounts.stream().filter(it -> name.equalsIgnoreCase(it.username))).findFirst()
            .orElse(accounts.get(0));
        if (account.mustLogin || account.accessToken == null || account.uuid == null
            || account.minecraftUsername == null || account.accessTokenExpiresAt == null
            || new Date().after(account.accessTokenExpiresAt)) {
            return null;
        }
        // what it could be renewed with
        account.oauthToken = null;
        account.xstsAuth = null;
        return account;
    }

    /**
     * Copies what ATLauncher already has of the game into our folders, so that it isn't downloaded again. The start
     * checks all of it and loads what is missing.
     *
     * @return the instance, which stays in ATLauncher's folder
     */
    public static Instance load(FoundPack pack) throws IOException {
        Path base = getBase(pack);
        Path libraries = base.resolve("libraries");
        Instance instance = InstanceMetadataRepository.load(pack.folder).instance;

        copyMissing(instance.getMinecraftJarLibraryPath(), FileSystem.LIBRARIES, libraries);
        instance.libraries.stream().filter(Library::shouldInstall).forEach(library -> {
            if (library.downloads.artifact != null) {
                copyMissing(FileSystem.LIBRARIES.resolve(library.downloads.artifact.path), FileSystem.LIBRARIES, libraries);
            }
            if (library.hasNativeForOS()) {
                copyMissing(FileSystem.LIBRARIES.resolve(library.getNativeDownloadForOS().path), FileSystem.LIBRARIES,
                    libraries);
            }
        });
        if (pack.loader != null && pack.loader.endsWith("forge")) {
            // Forge's installer makes some files itself, and no list has them
            ATLauncherImport.copyMissing(libraries, FileSystem.LIBRARIES);
        }

        Path indexFile = FileSystem.RESOURCES_INDEXES.resolve(instance.assetIndex.id + ".json");
        copyMissing(indexFile, FileSystem.ASSETS, base.resolve("assets"));
        try {
            AssetIndex index = Gsons.DEFAULT.fromJson(read(indexFile), AssetIndex.class);
            index.objects.values().forEach(object -> copyMissing(
                FileSystem.RESOURCES_OBJECTS.resolve(object.hash.substring(0, 2)).resolve(object.hash),
                FileSystem.ASSETS, base.resolve("assets")));
        } catch (IOException | RuntimeException e) {
            // the start loads it again
            LogManager.logStackTrace("ATLauncher's list of sounds and languages can't be read", e, false);
        }
        return instance;
    }

    private static void copyMissing(Path ours, Path ourFolder, Path theirFolder) {
        Path theirs = theirFolder.resolve(ourFolder.relativize(ours).toString());
        if (!Files.exists(ours) && Files.isRegularFile(theirs)) {
            FileUtils.copyFile(theirs, ours, true);
        }
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    /**
     * @return the text at this place, or null if there is none
     */
    private static String getString(String json, String... names) {
        try {
            JsonElement value = Gsons.DEFAULT.fromJson(json, JsonElement.class);
            for (String name : names) {
                value = value != null && value.isJsonObject() ? value.getAsJsonObject().get(name) : null;
            }
            return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
        } catch (JsonParseException e) {
            return null;
        }
    }

    /**
     * Has ATLauncher start it
     */
    public static void play(FoundPack pack) throws IOException {
        List<String> command = getCommand(pack);
        if (command == null) {
            throw new IOException("ATLauncher is gone");
        }
        LogManager.info("Starting " + pack.name + " with ATLauncher");
        File nowhere = new File(OS.isWindows() ? "NUL" : "/dev/null");
        // without the redirects, it would stop as soon as nobody reads what it writes
        new ProcessBuilder(command).directory(getBase(pack).toFile()).redirectErrorStream(true)
            .redirectOutput(nowhere).start();
    }

    /**
     * @return what starts the instance, or null if the program isn't where it belongs
     */
    static List<String> getCommand(FoundPack pack) {
        Path base = getBase(pack);
        Path app = base.resolve("../..").normalize();
        List<String> command = new ArrayList<>();
        if (base.endsWith(Paths.get(FLATPAK, "data"))) {
            command.addAll(Arrays.asList("flatpak", "run", FLATPAK));
        } else if (OS.isWindows() && Files.exists(base.resolve("ATLauncher.exe"))) {
            command.add(base.resolve("ATLauncher.exe").toString());
        } else if (app.endsWith("ATLauncher.app")) {
            // -n, because an ATLauncher that is already open wouldn't get the name
            command.addAll(Arrays.asList("open", "-n", "-a", app.toString(), "--args"));
        } else if (base.equals(Paths.get(System.getProperty("user.home"), ".local/share/atlauncher"))
            && Utils.executableInPath("atlauncher")) {
            command.add("atlauncher");
        } else if (Files.exists(base.resolve("ATLauncher.jar"))) {
            command.addAll(Arrays.asList(Java.getPathToSystemJavaExecutable(), "-jar",
                base.resolve("ATLauncher.jar").toString()));
        } else {
            return null;
        }
        command.add("--launch=" + pack.name);
        return command;
    }

    /**
     * @return ATLauncher's own folder, which has the folder "instances"
     */
    private static Path getBase(FoundPack pack) {
        return pack.folder.toAbsolutePath().getParent().getParent();
    }
}
