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

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.FileSystem;
import com.atlauncher.Gsons;
import com.atlauncher.data.Instance;
import com.atlauncher.data.Server;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.managers.ServerManager;
import com.atlauncher.repository.impl.InstanceMetadataRepository;
import com.atlauncher.sync.SettingsItem;
import com.atlauncher.utils.FileProgress;
import com.atlauncher.utils.FileUtils;
import com.atlauncher.utils.Storage;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

/**
 * Takes over what someone chooses from an ATLauncher on this computer: settings, instances, servers and backups. Its
 * files have the same format as ours, so they are copied as they are, which also works without an account.
 * <p>
 * ATLauncher's folder is only read. Its accounts are never touched, because they belong to its Microsoft ID, which
 * forks must not use.
 */
public final class ATLauncherImport {
    /**
     * What an item is. Those with fields are settings, by their names in {@link com.atlauncher.data.Settings}, which are
     * the same in ATLauncher's file. Left out is what means something else there: the tab at the start has other numbers.
     */
    public enum Kind {
        LOOK("language", "theme", "dateFormat", "instanceTitleFormat", "defaultInstanceSorting",
            "showPackNameAndVersion", "keepLauncherOpen", "enableConsole", "enableTrayMenu", "disableCustomFonts",
            "useNativeFilePicker", "useRecycleBin", "rememberWindowSizePosition", "customDownloadsPath",
            "enableAutomaticBackupAfterLaunch", "backupMode", "backupsPath"),
        MODS("defaultModPlatform", "addModRestriction", "enableAddedModsByDefault",
            "showFabricModsWhenSinytraInstalled", "allowCurseForgeAlphaBetaFiles", "dontCheckModsOnCurseForge",
            "dontCheckModsOnModrinth", "scanModsOnLaunch"),
        GAME("maximumMemory", "metaspace", "usingCustomJavaPath", "javaPath", "javaParameters", "javaInstallLocation",
            "ignoreJavaOnInstanceLaunch", "useJavaProvidedByMinecraft", "disableJava4ShellArguments", "windowWidth",
            "windowHeight", "maximiseMinecraft", "disableLegacyLaunching", "useSystemGlfw", "useSystemOpenAl",
            "enableFeralGamemode", "enableArmSupport", "environmentVariables"),
        NETWORK("concurrentConnections", "connectionTimeout", "enableProxy", "proxyHost", "proxyPort", "proxyType",
            "modrinthApiKey"),
        COMMANDS("enableCommands", "preLaunchCommand", "postExitCommand", "wrapperCommand"),
        INSTANCE, SERVER, BACKUPS;

        private final String[] fields;

        Kind(String... fields) {
            this.fields = fields;
        }

        public boolean isSettings() {
            return fields.length > 0;
        }

        String[] getFields() {
            return fields;
        }
    }

    /**
     * Something that can be chosen
     */
    public static final class Item {
        public final Kind kind;
        /**
         * What it is called there, null for settings and backups
         */
        public final String name;
        /**
         * The file or folder it is in
         */
        public final Path path;
        /**
         * Only for instances, null for all others
         */
        public final FoundPack pack;
        /**
         * In bytes. Below zero until somebody has counted, because that takes a while.
         */
        public volatile long size = -1;

        private Item(Kind kind, String name, Path path, FoundPack pack) {
            this.kind = kind;
            this.name = name;
            this.path = path;
            this.pack = pack;
        }

        /**
         * @return true if we have one with this name, so that the copy gets another
         */
        public boolean isHere() {
            return kind == Kind.INSTANCE && InstanceManager.isInstance(name)
                || kind == Kind.SERVER && ServerManager.isServer(name);
        }
    }

    private ATLauncherImport() {}

    /**
     * @return the folders of the ATLaunchers in the usual places. On Windows it can be anywhere.
     */
    public static List<Path> findFolders() {
        List<Path> folders = new ArrayList<>(OtherLaunchers.getATLauncherFolders());
        folders.removeIf(folder -> !isATLauncher(folder));
        return folders;
    }

    public static boolean isATLauncher(Path folder) {
        return !folder.equals(FileSystem.BASE_DIR)
            && (Files.isRegularFile(getSettings(folder)) || Files.isDirectory(folder.resolve("instances")));
    }

    private static Path getSettings(Path folder) {
        return folder.resolve("configs/ATLauncher.json");
    }

    /**
     * Reads a few files of every instance, so not for the event thread
     */
    public static List<Item> read(Path folder) {
        List<Item> items = new ArrayList<>();
        Path backups = folder.resolve("backups");
        try {
            JsonObject settings = readJson(getSettings(folder), JsonObject.class);
            for (Kind kind : Kind.values()) {
                // most people have no commands
                if (kind.isSettings() && (kind != Kind.COMMANDS || settings.has("preLaunchCommand")
                    || settings.has("postExitCommand") || settings.has("wrapperCommand"))) {
                    items.add(new Item(kind, null, getSettings(folder), null));
                }
            }
            if (settings.has("backupsPath")) {
                backups = Paths.get(settings.get("backupsPath").getAsString());
            }
        } catch (IOException | RuntimeException e) {
            LogManager.warn("No settings of ATLauncher in " + folder + ": " + e.getMessage());
        }

        List<Item> instances = new ArrayList<>();
        for (FoundPack pack : FoundPack.readAll(folder.resolve("instances"))) {
            instances.add(new Item(Kind.INSTANCE, pack.name, pack.folder, pack));
        }
        instances.sort(Comparator.comparing(item -> item.name, String.CASE_INSENSITIVE_ORDER));
        items.addAll(instances);

        for (Path server : list(folder.resolve("servers"))) {
            if (Files.isRegularFile(server.resolve("server.json"))) {
                try {
                    items.add(new Item(Kind.SERVER, readJson(server.resolve("server.json"), Server.class).name, server,
                        null));
                } catch (IOException | RuntimeException e) {
                    LogManager.warn("Can't read the server in " + server + ": " + e.getMessage());
                }
            }
        }
        if (!list(backups).isEmpty()) {
            items.add(new Item(Kind.BACKUPS, null, backups, null));
        }
        return items;
    }

    /**
     * Copies what was chosen. Stops if the thread is interrupted, what is complete by then stays.
     *
     * @return the items that couldn't be taken over, the log says why
     */
    public static List<Item> run(List<Item> items) throws IOException {
        long size = 0;
        for (Item item : items) {
            if (!item.kind.isSettings()) {
                size += FileProgress.getSize(item.path);
            }
        }
        long free = Files.getFileStore(FileSystem.BASE_DIR).getUsableSpace();
        if (size > free) {
            // #. {0} and {1} are sizes, like "17.2 GB"
            throw new IOException(GetText.tr("There isn't enough space: this needs {0}, but only {1} are free.",
                FileProgress.formatSize(size), FileProgress.formatSize(free)));
        }

        List<Item> failed = new ArrayList<>();
        boolean areLibrariesHere = false;
        for (Item item : items) {
            try {
                switch (item.kind) {
                    case INSTANCE:
                        if (!areLibrariesHere && item.pack.loader != null && item.pack.loader.endsWith("forge")) {
                            // Forge's installer makes some of its files itself, so they can't be downloaded
                            copyMissing(item.path.resolve("../../libraries").normalize(), FileSystem.LIBRARIES);
                            areLibrariesHere = true;
                        }
                        copyInstance(item);
                        break;
                    case SERVER:
                        copyServer(item);
                        break;
                    case BACKUPS:
                        copyMissing(item.path, Storage.getBackupsPath());
                        break;
                    default:
                        takeSettings(item);
                }
            } catch (InterruptedIOException e) {
                throw e;
            } catch (IOException | RuntimeException e) {
                LogManager.logStackTrace("Couldn't import " + item.kind + " from " + item.path, e, false);
                failed.add(item);
            }
        }
        return failed;
    }

    private static void takeSettings(Item item) throws IOException {
        if (Files.exists(FileSystem.SETTINGS)) {
            Path before = FileSystem.CONFIGS.resolve("settings-before-import.json");
            Files.copy(FileSystem.SETTINGS, before, StandardCopyOption.REPLACE_EXISTING);
        }
        SettingsItem.take(readJson(item.path, JsonObject.class), item.kind.getFields());
    }

    private static void copyInstance(Item item) throws IOException {
        String name = getFreeName(item.name, FileSystem.INSTANCES, InstanceManager::isInstance);
        Path folder = copyFolder(item.path, FileSystem.INSTANCES.resolve(getFolderName(name)),
            InstanceMetadataRepository.BACKUP, InstanceMetadataRepository.PRIMARY);

        Instance instance = InstanceMetadataRepository.load(folder).instance;
        instance.launcher.name = name;
        instance.uuid = UUID.randomUUID();
        // it's the name of an account that isn't here
        instance.launcher.account = null;
        if (instance.launcher.numPlays == null) {
            instance.launcher.numPlays = instance.numPlays;
            instance.launcher.lastPlayed = instance.lastPlayed;
        }
        InstanceMetadataRepository.save(instance);
        InstanceManager.addInstance(instance);
    }

    private static void copyServer(Item item) throws IOException {
        String name = getFreeName(item.name, FileSystem.SERVERS, ServerManager::isServer);
        Path folder = copyFolder(item.path, FileSystem.SERVERS.resolve(getFolderName(name)), "server.json");

        Server server = readJson(folder.resolve("server.json"), Server.class);
        server.ROOT = folder;
        server.name = name;
        server.save();
        ServerManager.addServer(server);
    }

    /**
     * @return the name, with a number behind it if it's taken
     */
    static String getFreeName(String name, Path parent, Predicate<String> isTaken) {
        String free = name;
        for (int number = 2; getFolderName(free).isEmpty() || isTaken.test(free)
            || Files.exists(parent.resolve(getFolderName(free))); number++) {
            free = name + " " + number;
        }
        return free;
    }

    /**
     * How {@link Instance#getSafeName()} and {@link Server#getSafeName()} call the folder
     */
    private static String getFolderName(String name) {
        return name.replaceAll("[^A-Za-z0-9]", "");
    }

    /**
     * @param last the files that make it an instance or a server. They are copied at the end, so that a copy that was
     *             cut off is never taken for a complete one.
     */
    static Path copyFolder(Path from, Path to, String... last) throws IOException {
        List<String> lastFiles = Arrays.asList(last);
        Files.createDirectory(to);
        try (FileProgress progress = FileProgress.start(FileProgress.Action.COPYING, () -> FileProgress.getSize(from))) {
            copyFiles(from, to, file -> !from.equals(file.getParent())
                || !lastFiles.contains(file.getFileName().toString()));
            for (String name : last) {
                if (Files.exists(from.resolve(name))) {
                    FileProgress.copy(from.resolve(name), to.resolve(name));
                }
            }
        } catch (IOException | RuntimeException e) {
            FileUtils.deleteDirectoryQuietly(to);
            throw e;
        }
        return to;
    }

    /**
     * Copies the files that aren't there yet, and never replaces any
     */
    static void copyMissing(Path from, Path to) throws IOException {
        if (!Files.isDirectory(from) || Files.exists(to) && Files.isSameFile(from, to)) {
            return;
        }
        try (FileProgress progress = FileProgress.start(FileProgress.Action.COPYING, () -> FileProgress.getSize(from))) {
            copyFiles(from, to, file -> !Files.exists(to.resolve(from.relativize(file).toString())));
        }
    }

    /**
     * Unlike {@link com.atlauncher.utils.Utils#copyDirectory}, stops at the first file that can't be copied: people may
     * delete ATLauncher afterwards, so nothing must be missing without them knowing. Links are followed.
     */
    private static void copyFiles(Path from, Path to, Predicate<Path> filter) throws IOException {
        Files.walkFileTree(from, EnumSet.of(FileVisitOption.FOLLOW_LINKS), Integer.MAX_VALUE,
            new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(Path folder, BasicFileAttributes attributes)
                    throws IOException {
                    Files.createDirectories(to.resolve(from.relativize(folder).toString()));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new InterruptedIOException("The import was cancelled");
                    }
                    // a link to nothing, or a socket
                    if (!attributes.isRegularFile() || !filter.test(file)) {
                        return FileVisitResult.CONTINUE;
                    }
                    Path copy = to.resolve(from.relativize(file).toString());
                    Path part = copy.resolveSibling(copy.getFileName() + ".part");
                    try {
                        FileProgress.copy(file, part);
                        Files.setLastModifiedTime(part, attributes.lastModifiedTime());
                        if (Files.isExecutable(file)) {
                            part.toFile().setExecutable(true);
                        }
                        Files.move(part, copy, StandardCopyOption.REPLACE_EXISTING);
                    } finally {
                        Files.deleteIfExists(part);
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
    }

    private static List<Path> list(Path folder) {
        List<Path> paths = new ArrayList<>();
        if (Files.isDirectory(folder)) {
            try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder)) {
                entries.forEach(paths::add);
            } catch (IOException e) {
                LogManager.logStackTrace("Can't list " + folder, e, false);
            }
        }
        Collections.sort(paths);
        return paths;
    }

    private static <T> T readJson(Path file, Class<T> type) throws IOException {
        try {
            T json = Gsons.DEFAULT.fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), type);
            if (json == null) {
                throw new IOException(file + " is empty");
            }
            return json;
        } catch (JsonParseException e) {
            throw new IOException("Can't read " + file, e);
        }
    }
}
