/*
 * Kobyte Launcher, a fork of ATLauncher - https://github.com/Master3307/KobyteLauncher
 * Copyright (C) 2026 Kobyte Launcher contributors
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
     * @return null if this isn't an instance, or nothing says which Minecraft it needs
     */
    public static FoundPack read(Path folder) {
        FoundPack pack = new FoundPack();
        pack.folder = folder;
        pack.name = folder.getFileName().toString();
        pack.gameFolder = Stream.of(".minecraft", "minecraft", "instance").map(folder::resolve)
            .filter(Files::isDirectory).findFirst().orElse(folder);
        try {
            if (pack.readMultiMC(folder) || pack.readCurseForge(folder) || pack.readATLauncher(folder)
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
     * What ATLauncher and we write
     */
    private boolean readATLauncher(Path folder) throws IOException {
        JsonObject json = readJson(folder.resolve("instance.json"));
        if (json == null || !json.has("launcher") || !json.get("launcher").isJsonObject()) {
            return false;
        }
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
     * Like "Minecraft 1.20.1, Fabric", for a list
     */
    public String getVersions() {
        return "Minecraft " + minecraft + (loader == null ? "" : ", " + ("neoforge".equals(loader) ? "NeoForge"
            : Character.toUpperCase(loader.charAt(0)) + loader.substring(1)));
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
