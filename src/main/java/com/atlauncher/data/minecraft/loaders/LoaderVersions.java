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
package com.atlauncher.data.minecraft.loaders;

import java.io.IOException;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.atlauncher.constants.Constants;
import com.atlauncher.data.minecraft.loaders.forge.ForgeLoader;
import com.atlauncher.managers.ConfigManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.network.DownloadException;
import com.atlauncher.network.NetworkClient;
import com.atlauncher.utils.Utils;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import okhttp3.CacheControl;

/**
 * Gets the versions of every mod loader and server directly from the projects that make them.
 */
public final class LoaderVersions {
    /**
     * NeoForge's first versions were still a copy of Forge and are kept in another place.
     */
    private static final String NEOFORGE_FIRST_MINECRAFT = "1.20.1";

    private LoaderVersions() {}

    /**
     * The versions a user can choose, newest first. Empty if there are none or if they can't be loaded.
     */
    public static List<LoaderVersion> getChoosable(LoaderType type, String minecraft) {
        try {
            return fetchChoosable(type, minecraft);
        } catch (IOException e) {
            LogManager.logStackTrace("Failed to load " + type + " versions for Minecraft " + minecraft, e);
            return new ArrayList<>();
        }
    }

    /**
     * Like {@link #getChoosable}, but tells why it didn't work. Versions turned off in config.json are left out.
     */
    public static List<LoaderVersion> fetchChoosable(LoaderType type, String minecraft) throws IOException {
        List<String> disabledVersions = ConfigManager.getConfigItem(
            "loaders." + type.name().toLowerCase(Locale.ENGLISH).replace("_", "") + ".disabledVersions",
            new ArrayList<>());

        return fetch(type, minecraft).stream().filter(v -> !disabledVersions.contains(v.version))
            .collect(Collectors.toList());
    }

    /**
     * Fabric, Legacy Fabric and Quilt describe how to start a version in a file of their own.
     */
    public static <T> T getProfile(LoaderType type, String minecraft, String version, boolean server,
        Class<T> profileClass) {
        return NetworkClient.getCached(getMetaUrl(type) + minecraft + "/" + version
            + (server ? "/server" : "/profile") + "/json", profileClass, cache());
    }

    /**
     * @return the newest version, or null if there is none
     */
    public static String getLatest(LoaderType type, String minecraft) {
        return getChoosable(type, minecraft).stream().findFirst().map(v -> v.version).orElse(null);
    }

    /**
     * What a Forge or NeoForge loader needs to install the given version, which can also be the name with the
     * Minecraft version in it, such as 1.7.10-10.13.4.1614-1.7.10.
     */
    public static Map<String, Object> getForgeMetadata(LoaderType type, String minecraft, String version)
        throws Exception {
        LoaderVersion loaderVersion = fetch(type, minecraft).stream()
            .filter(v -> v.version.equals(version) || v.rawVersion.equals(version)).findFirst()
            .orElseThrow(() -> new Exception("Failed to find loader version for " + version));

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("minecraft", minecraft);
        metadata.put("version", loaderVersion.version);
        metadata.put("rawVersion", loaderVersion.rawVersion);
        return metadata;
    }

    /**
     * The class that installs Forge, which changed how it works for Minecraft 1.5 and 1.13.
     */
    public static String getForgeClassName(String minecraft) {
        String name = "ForgeLoader";

        if (Utils.matchVersion(minecraft, "1.13", false, true)) {
            name = "Forge113Loader";
        } else if (Utils.matchVersion(minecraft, "1.5", true, true)) {
            name = "LegacyForgeLoader";
        }

        return "com.atlauncher.data.minecraft.loaders.forge." + name;
    }

    /**
     * What the Paper loader needs to download a build of the server.
     */
    public static Map<String, Object> getPaperMetadata(String minecraft, String build) throws Exception {
        JsonObject download = request(Constants.PAPER_META + minecraft + "/builds/" + build, JsonObject.class)
            .getAsJsonObject("downloads").getAsJsonObject("server:default");

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("minecraft", minecraft);
        metadata.put("build", build);
        metadata.put("filename", download.get("name").getAsString());
        metadata.put("sha256", download.getAsJsonObject("checksums").get("sha256").getAsString());
        metadata.put("downloadUrl", download.get("url").getAsString());
        return metadata;
    }

    /**
     * What the Purpur loader needs to download a build of the server.
     */
    public static Map<String, Object> getPurpurMetadata(String minecraft, String build) throws Exception {
        String url = Constants.PURPUR_META + minecraft + "/" + build;

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("minecraft", minecraft);
        metadata.put("build", build);
        metadata.put("filename", "purpur-" + minecraft + "-" + build + ".jar");
        metadata.put("md5", request(url, JsonObject.class).get("md5").getAsString());
        metadata.put("downloadUrl", url + "/download");
        return metadata;
    }

    /**
     * Every version for a Minecraft version, newest first. Empty if the project doesn't support it.
     */
    private static List<LoaderVersion> fetch(LoaderType type, String minecraft) throws IOException {
        try {
            switch (type) {
                case FORGE:
                    Map<String, List<String>> forgeVersions = request(Constants.FORGE_VERSIONS_FILE,
                        new TypeToken<Map<String, List<String>>>() {}.getType());
                    // Forge writes 1.7.10_pre4 where Mojang writes 1.7.10-pre4
                    return parseForge(forgeVersions.getOrDefault(minecraft.replace('-', '_'),
                        Collections.emptyList()), ForgeLoader.getRecommendedVersion(minecraft));
                case NEOFORGE:
                    String artifact = minecraft.equals(NEOFORGE_FIRST_MINECRAFT) ? "forge" : "neoforge";
                    return parseNeoForge(toList(request(Constants.NEOFORGE_VERSIONS + artifact, JsonObject.class)
                        .getAsJsonArray("versions"), JsonElement::getAsString), minecraft);
                case PAPER:
                    return toList(request(Constants.PAPER_META + minecraft + "/builds", JsonArray.class),
                        build -> new LoaderVersion(build.getAsJsonObject().get("id").getAsString(),
                            build.getAsJsonObject().get("channel").getAsString().equals("RECOMMENDED"), "Paper"));
                case PURPUR:
                    List<LoaderVersion> builds = toList(request(Constants.PURPUR_META + minecraft, JsonObject.class)
                        .getAsJsonObject("builds").getAsJsonArray("all"),
                        build -> new LoaderVersion(build.getAsString(), false, "Purpur"));
                    Collections.reverse(builds);
                    return builds;
                default:
                    String name = type == LoaderType.FABRIC ? "Fabric"
                        : type == LoaderType.QUILT ? "Quilt" : "LegacyFabric";
                    return toList(request(getMetaUrl(type) + minecraft, JsonArray.class),
                        version -> new LoaderVersion(version.getAsJsonObject().getAsJsonObject("loader")
                            .get("version").getAsString(), false, name));
            }
        } catch (DownloadException e) {
            // this is how some of them say that they don't support a Minecraft version
            if (e.statusCode != null && e.statusCode == 404) {
                return new ArrayList<>();
            }

            throw e;
        }
    }

    /**
     * Turns Forge's list, which is oldest first, into versions.
     *
     * @param rawVersions names with Minecraft's version in front, such as 1.20.1-47.2.0
     * @param recommended the version Forge recommends, or null
     */
    static List<LoaderVersion> parseForge(List<String> rawVersions, String recommended) {
        List<LoaderVersion> versions = rawVersions.stream().map(raw -> {
            String version = raw.split("-")[1];
            return new LoaderVersion(version, raw, version.equals(recommended), "Forge");
        }).collect(Collectors.toList());
        Collections.reverse(versions);
        return versions;
    }

    /**
     * NeoForge versions start with the Minecraft version: 21.8.57 is for 1.21.8, 21.0.167 for 1.21, and
     * 26.4.0.34-beta for 26.4. Only the ones for Minecraft 1.20.1 are named like Forge's.
     */
    static List<LoaderVersion> parseNeoForge(List<String> rawVersions, String minecraft) {
        boolean first = minecraft.equals(NEOFORGE_FIRST_MINECRAFT);
        boolean oldName = minecraft.startsWith("1.");
        String number = oldName ? minecraft.substring(2) : minecraft;
        boolean isMajor = number.split("\\.").length == (oldName ? 1 : 2);
        String prefix = first ? minecraft + "-" : number + (isMajor ? ".0." : ".");

        // the ones with a + are for snapshots
        return rawVersions.stream().filter(raw -> raw.startsWith(prefix) && !raw.contains("+"))
            .map(raw -> new LoaderVersion(first ? raw.substring(prefix.length()) : raw.replaceFirst("-.*", ""), raw,
                false, "NeoForge"))
            .sorted(Comparator.comparingInt((LoaderVersion v) -> Integer
                .parseInt(v.version.substring(v.version.lastIndexOf('.') + 1))).reversed())
            .collect(Collectors.toList());
    }

    /**
     * The address of Fabric, Quilt or Legacy Fabric, which all answer in the same way.
     */
    private static String getMetaUrl(LoaderType type) {
        return (type == LoaderType.FABRIC ? Constants.FABRIC_META
            : type == LoaderType.QUILT ? Constants.QUILT_META : Constants.LEGACY_FABRIC_META) + "versions/loader/";
    }

    private static <T> List<T> toList(JsonArray array, Function<JsonElement, T> mapper) {
        List<T> list = new ArrayList<>();
        array.forEach(element -> list.add(mapper.apply(element)));
        return list;
    }

    private static <T> T request(String url, Class<T> responseClass) throws IOException {
        return request(url, (Type) responseClass);
    }

    private static <T> T request(String url, Type type) throws IOException {
        T response = NetworkClient.getCachedWithThrow(url, type, cache());

        if (response == null) {
            throw new IOException("No answer from " + url);
        }

        return response;
    }

    /**
     * The projects' servers are asked again after ten minutes.
     */
    private static CacheControl cache() {
        return new CacheControl.Builder().maxStale(10, TimeUnit.MINUTES).build();
    }
}
