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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.atlauncher.Gsons;
import com.atlauncher.data.multimc.MultiMCComponent;
import com.atlauncher.data.multimc.MultiMCInstanceConfig;
import com.atlauncher.data.multimc.MultiMCManifest;
import com.atlauncher.managers.LogManager;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

/**
 * The folder of an instance that another launcher made: what is in it, and which Minecraft and loader it needs. Most
 * launchers note that in a file of their own. For all others the game's log says it.
 */
public class FoundPack {
    private static final Pattern FABRIC = Pattern
        .compile("Loading Minecraft (\\S+) with (Fabric|Quilt) Loader (\\S+)");
    private static final Pattern FORGE = Pattern.compile("--fml\\.(neoForge|forge)Version, ([^,\\]\\s]+)");
    private static final Pattern FORGE_MINECRAFT = Pattern.compile("--fml\\.mcVersion, ([^,\\]\\s]+)");
    /**
     * What installers of loaders call their versions, like "fabric-loader-0.15.11-1.20.1", "neoforge-21.1.90",
     * "1.20.1-forge-47.2.0" or "1.7.10-Forge10.13.4.1614-1.7.10"
     */
    private static final Pattern FABRIC_VERSION = Pattern.compile("(fabric|quilt)-loader-(.+?)-(\\d.*)");
    private static final Pattern NEOFORGE_VERSION = Pattern.compile("neoforge-(.+)");
    private static final Pattern FORGE_VERSION = Pattern.compile("(?i)(.+?)-forge-?(?:\\1-)?([\\d.]+).*");
    private static final Pattern OLD_FORGE = Pattern
        .compile("Forge Mod Loader version (\\S+) for Minecraft (\\S+) loading");
    /**
     * The version of the loader is at the start of a log, after a few lines about Java
     */
    private static final int LOG_LINES = 200;

    /**
     * How MultiMC's format, which {@link #toManifest} makes, calls the loaders
     */
    private static final Map<String, String> LOADERS = new LinkedHashMap<>();

    static {
        LOADERS.put("neoforge", "net.neoforged");
        LOADERS.put("forge", "net.minecraftforge");
        LOADERS.put("fabric", "net.fabricmc.fabric-loader");
        LOADERS.put("quilt", "org.quiltmc.quilt-loader");
    }

    public Path folder;
    public String name;
    public String minecraft;
    /**
     * "fabric", "forge", "neoforge", "quilt", or null for none
     */
    public String loader;
    public String loaderVersion;
    /**
     * Where mods, config and saves are
     */
    public Path gameFolder;
    /**
     * Has an mmc-pack.json, so it can say more than this class knows
     */
    public boolean isMultiMC;
    /**
     * The launcher has its own files in the game's folder too, even those for signing in
     */
    public boolean isShared;

    /**
     * @return null if this isn't an instance, or nothing says which Minecraft it needs
     */
    public static FoundPack read(Path folder) {
        FoundPack pack = new FoundPack();
        pack.folder = folder;
        pack.name = folder.getFileName().toString();
        pack.gameFolder = Stream.of(".minecraft", "minecraft", "instance").map(folder::resolve)
            .filter(Files::isDirectory).findFirst().orElse(folder);
        try {
            if (pack.readMultiMC(folder) || pack.readCurseForge(folder) || pack.readInstanceJson(folder)
                || pack.readModrinth(folder) || pack.readOldGDLauncher(folder) || pack.readTechnic(folder)
                || pack.readLog(pack.gameFolder.resolve("logs"))) {
                return pack;
            }
        } catch (IOException | JsonParseException | IllegalStateException | ClassCastException e) {
            // a file with a known name, but not what we thought
        }
        return null;
    }

    private boolean readMultiMC(Path folder) throws IOException {
        JsonObject json = readJson(folder.resolve("mmc-pack.json"));
        if (json == null || !Files.exists(folder.resolve("instance.cfg"))) {
            return false;
        }
        isMultiMC = true;
        for (MultiMCComponent component : Gsons.DEFAULT.fromJson(json, MultiMCManifest.class).components) {
            if ("net.minecraft".equals(component.uid)) {
                minecraft = component.version;
            }
            LOADERS.forEach((key, uid) -> {
                if (uid.equals(component.uid)) {
                    loader = key;
                    loaderVersion = component.version;
                }
            });
        }
        try (BufferedReader reader = Files.newBufferedReader(folder.resolve("instance.cfg"))) {
            Properties properties = new Properties();
            properties.load(reader);
            name = properties.getProperty("name", name);
        }
        return minecraft != null;
    }

    /**
     * What CurseForge's own app writes
     */
    private boolean readCurseForge(Path folder) throws IOException {
        JsonObject json = readJson(folder.resolve("minecraftinstance.json"));
        if (json == null) {
            return false;
        }
        name = getText(json, "name", name);
        minecraft = getText(json, "gameVersion", null);
        JsonElement modLoader = json.get("baseModLoader");
        if (modLoader != null && modLoader.isJsonObject()) {
            // forge-47.2.0, but fabric-0.15.11-1.20.1
            String[] parts = getText(modLoader.getAsJsonObject(), "name", "").split("-", 2);
            if (parts.length == 2) {
                setLoader(parts[0], parts[1].replace("-" + minecraft, ""));
            }
        }
        return minecraft != null;
    }

    /**
     * Several launchers write a file with this name, each in its own way
     */
    private boolean readInstanceJson(Path folder) throws IOException {
        JsonObject json = readJson(folder.resolve("instance.json"));
        if (json == null) {
            return false;
        }
        if (json.has("game_configuration")) {
            return readGDLauncher(json);
        }
        if (json.has("runtime")) {
            return readXMCL(json);
        }
        if (json.has("mcVersion")) {
            // the FTB App
            name = getText(json, "name", name);
            minecraft = getText(json, "mcVersion", null);
            readVersion(getText(json, "modLoader", ""));
            return minecraft != null;
        }
        return json.has("launcher") && json.get("launcher").isJsonObject() && readATLauncher(json);
    }

    /**
     * GDLauncher Carbon's instance.json
     */
    private boolean readGDLauncher(JsonObject json) {
        name = getText(json, "name", name);
        JsonElement version = json.getAsJsonObject("game_configuration").get("version");
        if (version == null || !version.isJsonObject()) {
            return false;
        }
        minecraft = getText(version.getAsJsonObject(), "release", null);
        JsonElement loaders = version.getAsJsonObject().get("modloaders");
        if (loaders != null && loaders.getAsJsonArray().size() > 0) {
            JsonObject first = loaders.getAsJsonArray().get(0).getAsJsonObject();
            // Forge's has Minecraft in front of it
            setLoader(getText(first, "type", ""), getText(first, "version", "").replace(minecraft + "-", ""));
        }
        return minecraft != null;
    }

    /**
     * X Minecraft Launcher's instance.json, which has a field for each loader
     */
    private boolean readXMCL(JsonObject json) {
        name = getText(json, "name", name);
        JsonObject runtime = json.getAsJsonObject("runtime");
        minecraft = getText(runtime, "minecraft", null);
        String[][] loaders = { { "forge", "forge" }, { "neoForged", "neoforge" }, { "fabricLoader", "fabric" },
            { "quiltLoader", "quilt" } };
        for (String[] each : loaders) {
            String version = getText(runtime, each[0], "");
            if (!version.isEmpty()) {
                setLoader(each[1], version);
            }
        }
        return minecraft != null && !minecraft.isEmpty();
    }

    /**
     * The Modrinth App wrote this until 2024. Now it has a database, so that only the log helps.
     */
    private boolean readModrinth(Path folder) throws IOException {
        JsonObject json = readJson(folder.resolve("profile.json"));
        if (json == null || !json.has("metadata")) {
            return false;
        }
        JsonObject metadata = json.getAsJsonObject("metadata");
        name = getText(metadata, "name", name);
        minecraft = getText(metadata, "game_version", null);
        JsonElement version = metadata.get("loader_version");
        if (version != null && version.isJsonObject()) {
            setLoader(getText(metadata, "loader", ""), getText(version.getAsJsonObject(), "id", null));
        }
        return minecraft != null;
    }

    /**
     * The config.json of GDLauncher before Carbon
     */
    private boolean readOldGDLauncher(Path folder) throws IOException {
        JsonObject json = readJson(folder.resolve("config.json"));
        if (json == null || !json.has("loader") || !json.get("loader").isJsonObject()) {
            return false;
        }
        JsonObject loader = json.getAsJsonObject("loader");
        minecraft = getText(loader, "mcVersion", null);
        setLoader(getText(loader, "loaderType", ""), getText(loader, "loaderVersion", "").replace(minecraft + "-", ""));
        return minecraft != null;
    }

    private boolean readTechnic(Path folder) throws IOException {
        JsonObject json = readJson(folder.resolve("bin/version.json"));
        return json != null && readVersion(json);
    }

    /**
     * @param json Minecraft's own file about a version, which the installers of loaders write too
     */
    private boolean readVersion(JsonObject json) {
        String id = getText(json, "id", "");
        minecraft = getText(json, "inheritsFrom", null);
        JsonElement patches = json.get("patches");
        if (patches != null && patches.isJsonArray()) {
            // HMCL has everything in one file, and notes here what it is made of
            for (JsonElement patch : patches.getAsJsonArray()) {
                String part = getText(patch.getAsJsonObject(), "id", "");
                String version = getText(patch.getAsJsonObject(), "version", null);
                if ("game".equals(part)) {
                    minecraft = version;
                } else {
                    setLoader(part, version);
                }
            }
        }
        if (loader == null) {
            readVersion(id);
        }
        if (minecraft == null) {
            minecraft = id;
        }
        return !minecraft.isEmpty();
    }

    /**
     * Loaders have their version in the name of the one they add, like fabric-loader-0.16.9-1.21.1
     */
    private void readVersion(String id) {
        Matcher fabric = FABRIC_VERSION.matcher(id);
        Matcher neoForge = NEOFORGE_VERSION.matcher(id);
        Matcher forge = FORGE_VERSION.matcher(id);
        if (fabric.matches()) {
            setLoader(fabric.group(1), fabric.group(2));
            minecraft = minecraft == null ? fabric.group(3) : minecraft;
        } else if (neoForge.matches()) {
            setLoader("neoforge", neoForge.group(1));
        } else if (forge.matches()) {
            setLoader("forge", forge.group(2));
            minecraft = minecraft == null ? forge.group(1) : minecraft;
        }
    }

    /**
     * Minecraft's own launcher has no folders for instances, but profiles, which mostly share one folder. Others like
     * HMCL use the same folder, but keep the game's files beside each version.
     *
     * @param root the folder ".minecraft"
     */
    static List<FoundPack> readMinecraft(Path root) {
        List<FoundPack> packs = new ArrayList<>();
        Path versions = root.resolve("versions");
        for (String file : new String[] { "launcher_profiles.json", "launcher_profiles_microsoft_store.json" }) {
            try {
                JsonObject json = readJson(root.resolve(file));
                if (json != null && json.has("profiles")) {
                    for (Map.Entry<String, JsonElement> profile : json.getAsJsonObject("profiles").entrySet()) {
                        packs.add(readProfile(root, versions, profile.getValue().getAsJsonObject()));
                    }
                }
            } catch (IOException | RuntimeException e) {
                LogManager.warn("Could not read " + root.resolve(file));
            }
        }
        try (Stream<Path> folders = Files.list(versions)) {
            folders.filter(Files::isDirectory).sorted().forEach(folder -> {
                FoundPack pack = new FoundPack();
                pack.name = folder.getFileName().toString();
                pack.gameFolder = folder;
                packs.add(pack.isIn(versions, pack.name) ? pack : null);
            });
        } catch (IOException e) {
            // it never downloaded a version
        }
        return packs.stream().filter(pack -> pack != null && pack.wasPlayed()).collect(Collectors.toList());
    }

    /**
     * One profile of Minecraft's own launcher
     */
    private static FoundPack readProfile(Path root, Path versions, JsonObject profile) throws IOException {
        FoundPack pack = new FoundPack();
        String version = getText(profile, "lastVersionId", "");
        pack.name = getText(profile, "name", "");
        if (version.startsWith("latest-")) {
            pack.name = pack.name.isEmpty() ? "Latest " + ("latest-release".equals(version) ? "Release" : "Snapshot")
                : pack.name;
            JsonObject manifest = readJson(versions.resolve("version_manifest_v2.json"));
            version = manifest == null ? ""
                : getText(manifest.getAsJsonObject("latest"), version.substring("latest-".length()), "");
        }
        pack.name = pack.name.isEmpty() ? version : pack.name;
        pack.gameFolder = root.resolve(getText(profile, "gameDir", ""));
        return pack.isIn(versions, version) ? pack : null;
    }

    /**
     * Reads which Minecraft and loader a version is
     */
    private boolean isIn(Path versions, String version) {
        folder = gameFolder;
        isShared = true;
        try {
            JsonObject json = version.isEmpty() ? null : readJson(versions.resolve(version).resolve(version + ".json"));
            if (json != null) {
                return readVersion(json);
            }
            // not downloaded yet
            readVersion(version);
            minecraft = minecraft == null ? version : minecraft;
            return !version.isEmpty() && Files.isDirectory(gameFolder);
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private boolean wasPlayed() {
        return Stream.of("saves", "mods", "options.txt").anyMatch(file -> Files.exists(gameFolder.resolve(file)));
    }

    /**
     * What ATLauncher and we write
     */
    private boolean readATLauncher(JsonObject json) {
        JsonObject launcher = json.getAsJsonObject("launcher");
        name = getText(launcher, "name", name);
        minecraft = getText(json, "id", null);
        JsonElement version = launcher.get("loaderVersion");
        if (version != null && version.isJsonObject()) {
            setLoader(getText(version.getAsJsonObject(), "type", "").replace("LegacyFabric", "Fabric"),
                getText(version.getAsJsonObject(), "version", null));
        }
        return minecraft != null;
    }

    private boolean readLog(Path logs) throws IOException {
        Path log = Stream.of("latest.log", "fml-client-latest.log").map(logs::resolve).filter(Files::exists)
            .findFirst().orElse(null);
        if (log == null) {
            return false;
        }
        // other bytes than those of UTF-8 are normal in logs, so no reader that complains about them
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(Files.newInputStream(log), StandardCharsets.UTF_8))) {
            return readLog(reader.lines().limit(LOG_LINES).collect(Collectors.joining("\n")));
        }
    }

    boolean readLog(String log) {
        Matcher fabric = FABRIC.matcher(log);
        Matcher forge = FORGE.matcher(log);
        Matcher forgeMinecraft = FORGE_MINECRAFT.matcher(log);
        Matcher oldForge = OLD_FORGE.matcher(log);
        if (fabric.find()) {
            minecraft = fabric.group(1);
            setLoader(fabric.group(2), fabric.group(3));
        } else if (forge.find() && forgeMinecraft.find()) {
            minecraft = forgeMinecraft.group(1);
            setLoader(forge.group(1), forge.group(2));
        } else if (oldForge.find()) {
            minecraft = oldForge.group(2);
            setLoader("forge", oldForge.group(1));
        }
        return minecraft != null;
    }

    private void setLoader(String loader, String version) {
        String key = loader.toLowerCase(Locale.ENGLISH);
        if (LOADERS.containsKey(key) && version != null) {
            this.loader = key;
            this.loaderVersion = version;
        }
    }

    /**
     * The installer already knows MultiMC's format, so everything else is told to it in the same way
     */
    public MultiMCManifest toManifest() {
        MultiMCManifest manifest = new MultiMCManifest();
        manifest.formatVersion = 1;
        manifest.gameFolder = gameFolder;
        manifest.isShared = isShared;
        manifest.components.add(createComponent("net.minecraft", minecraft));
        if (loader != null) {
            manifest.components.add(createComponent(LOADERS.get(loader), loaderVersion));
        }
        Properties properties = new Properties();
        properties.setProperty("name", name);
        manifest.config = new MultiMCInstanceConfig(properties);
        return manifest;
    }

    private static MultiMCComponent createComponent(String uid, String version) {
        MultiMCComponent component = new MultiMCComponent();
        component.uid = uid;
        component.version = version;
        return component;
    }

    /**
     * @return like "NeoForge", or an empty text for none
     */
    public String getLoaderName() {
        return loader == null ? "" : "neoforge".equals(loader) ? "NeoForge"
            : Character.toUpperCase(loader.charAt(0)) + loader.substring(1);
    }

    private static JsonObject readJson(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8))) {
            return Gsons.DEFAULT.fromJson(reader, JsonObject.class);
        }
    }

    private static String getText(JsonObject json, String key, String otherwise) {
        JsonElement value = json.get(key);
        return value == null || !value.isJsonPrimitive() ? otherwise : value.getAsString();
    }

    /**
     * @return the instances in this folder, which has one folder for each
     */
    static List<FoundPack> readAll(Path folder) {
        try (Stream<Path> folders = Files.list(folder)) {
            return folders.filter(Files::isDirectory).sorted().map(FoundPack::read).filter(Objects::nonNull)
                .collect(Collectors.toList());
        } catch (IOException e) {
            return Collections.emptyList();
        }
    }
}
