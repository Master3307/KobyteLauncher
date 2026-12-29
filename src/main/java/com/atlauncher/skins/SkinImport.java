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
package com.atlauncher.skins;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.Gsons;
import com.atlauncher.Network;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.OS;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Brings skins into the library: from pictures, folders, shared files, other launchers, links and players. What isn't a
 * skin is skipped, and {@link #getProblems()} says why.
 * <p>
 * Essential keeps its skins on its own server, not in a file. But "Copy Link" in its wardrobe gives a link to
 * Minecraft's server, which works here.
 */
public class SkinImport {
    private static final Pattern PLAYER = Pattern.compile("[A-Za-z0-9_]{2,16}");
    private static final Pattern DATA = Pattern.compile("data:image/png;base64,(.+)", Pattern.DOTALL);

    private final SkinLibrary library;
    private final List<Skin> added = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();
    private final List<String> browserLinks = new ArrayList<>();

    public SkinImport(SkinLibrary library) {
        this.library = library;
    }

    /**
     * @return the skins of this import in the library, also those that were there before
     */
    public List<Skin> getAdded() {
        return added;
    }

    /**
     * @return a sentence for each thing that didn't work
     */
    public List<String> getProblems() {
        return problems;
    }

    /**
     * @return pages that only let browsers in, so the user has to download the skin there
     */
    public List<String> getBrowserLinks() {
        return browserLinks;
    }

    /**
     * Skins that appeared in the user's download folder since then. For the pages that only let browsers in.
     */
    public void addDownloads(Path folder, Instant since) {
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(f -> f.toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                .collect(Collectors.toList())) {
                if (Files.getLastModifiedTime(file).toInstant().isAfter(since)) {
                    addFile(file, false);
                }
            }
        } catch (IOException | java.io.UncheckedIOException e) {
            LogManager.logStackTrace("Couldn't look for skins in " + folder, e);
        }
    }

    /**
     * A skin Minecraft kept, whose file has no ending and says nothing about it
     */
    public void addSeen(Path file, String name) {
        try {
            byte[] png = Files.readAllBytes(file);
            Skin details = SkinFile.withoutDetails(name, png);
            details.name = name;
            add(png, details);
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't read a skin of Minecraft", e);
            problems.add(GetText.tr("{0} can't be read.", name));
        }
    }

    /**
     * @param path a picture, a shared file or other zip, the list of Minecraft's own launcher, or a folder with any of
     *             these in it
     */
    public void addPath(Path path) {
        if (!Files.isDirectory(path)) {
            addFile(path, true);
            return;
        }

        try (Stream<Path> walk = Files.walk(path, 8)) {
            for (Path file : walk.filter(Files::isRegularFile).sorted().limit(20000).collect(Collectors.toList())) {
                if (added.size() >= SkinFile.MAX_SKINS) {
                    problems.add(GetText.tr("Only the first {0} skins were added.", SkinFile.MAX_SKINS));
                    return;
                }
                addFile(file, false);
            }
        } catch (IOException | java.io.UncheckedIOException e) {
            LogManager.logStackTrace("Couldn't look for skins in " + path, e);
            problems.add(GetText.tr("{0} can't be read.", path.getFileName()));
        }
        if (added.isEmpty() && problems.isEmpty()) {
            problems.add(GetText.tr("There are no skins in {0}.", path.getFileName()));
        }
    }

    /**
     * @param isChosen if the user picked this very file. In a folder, other pictures are nothing to talk about.
     */
    private void addFile(Path file, boolean isChosen) {
        String name = file.getFileName().toString();
        String lower = name.toLowerCase(Locale.ROOT);
        try {
            if (lower.endsWith(".png")) {
                if (Files.size(file) > SkinImage.MAX_BYTES) {
                    throw new IOException("The file is too big");
                }
                byte[] png = Files.readAllBytes(file);
                Skin details = getPrismDetails(file);
                add(png, details == null ? SkinFile.withoutDetails(name, png) : details);
            } else if (lower.endsWith(SkinFile.EXTENSION) || (isChosen && lower.endsWith(".zip"))) {
                try (InputStream in = Files.newInputStream(file)) {
                    int before = added.size();
                    SkinFile.read(in).forEach((skin, png) -> {
                        try {
                            add(png, skin);
                        } catch (IOException e) {
                            LogManager.debug("Skipped a picture in " + name + ": " + e.getMessage());
                        }
                    });
                    if (added.size() == before) {
                        throw new IOException("No skins in it");
                    }
                }
            } else if (lower.startsWith("launcher_custom_skins") && lower.endsWith(".json")) {
                addMinecraftLauncher(file);
            } else if (isChosen) {
                throw new IOException("Unknown kind of file");
            }
        } catch (IOException e) {
            LogManager.debug("Skipped " + name + ": " + e.getMessage());
            if (isChosen) {
                problems.add(GetText.tr("{0} isn't a skin.", name));
            }
        }
    }

    private void add(byte[] png, Skin details) throws IOException {
        Skin skin = library.add(png, details);
        if (!added.contains(skin)) {
            added.add(skin);
        }
    }

    /**
     * Prism Launcher has a list beside its skins, with their names and arms
     */
    private static Skin getPrismDetails(Path file) {
        Path index = file.resolveSibling("index.json");
        if (!Files.isRegularFile(index)) {
            return null;
        }
        try {
            JsonObject json = Gsons.DEFAULT.fromJson(
                new String(Files.readAllBytes(index), StandardCharsets.UTF_8), JsonObject.class);
            for (JsonElement element : json.getAsJsonArray("skins")) {
                JsonObject entry = element.getAsJsonObject();
                String name = getText(entry, "name");
                if (file.getFileName().toString().equals(name + ".png")) {
                    Skin skin = new Skin(name, "SLIM".equalsIgnoreCase(getText(entry, "model")));
                    String url = getText(entry, "url");
                    skin.source = url == null || url.isEmpty() ? null : url;
                    return skin;
                }
            }
        } catch (IOException | RuntimeException e) {
            LogManager.debug("Couldn't read " + index + ": " + e.getMessage());
        }
        return null;
    }

    private void addMinecraftLauncher(Path file) throws IOException {
        try {
            JsonObject json = Gsons.DEFAULT.fromJson(
                new String(Files.readAllBytes(file), StandardCharsets.UTF_8), JsonObject.class);
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("customSkins").entrySet()) {
                JsonObject skin = entry.getValue().getAsJsonObject();
                Matcher picture = DATA.matcher(String.valueOf(getText(skin, "skinImage")));
                if (picture.matches()) {
                    String name = getText(skin, "name");
                    try {
                        add(Base64.getMimeDecoder().decode(picture.group(1)),
                            new Skin(name == null || name.isEmpty() ? entry.getKey().replace('_', ' ') : name,
                                skin.has("slim") && skin.get("slim").getAsBoolean()));
                    } catch (IOException | IllegalArgumentException e) {
                        LogManager.debug("Skipped a skin of Minecraft's launcher: " + e.getMessage());
                    }
                }
            }
        } catch (JsonParseException | IllegalStateException | NullPointerException e) {
            throw new IOException("Not the list of Minecraft's launcher", e);
        }
    }

    private static String getText(JsonObject json, String key) {
        return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : null;
    }

    /**
     * Asks the internet, so not on Swing's thread
     *
     * @param text one link or player name in each line
     */
    public void addLinks(String text) {
        for (String line : text.split("\\s+")) {
            if (line.isEmpty()) {
                continue;
            }
            try {
                if (PLAYER.matcher(line).matches()) {
                    PlayerTextures player = PlayerTextures.ofPlayer(line);
                    if (player.skinUrl == null) {
                        problems.add(GetText.tr("{0} has no skin of their own.", line));
                        continue;
                    }
                    Skin skin = new Skin(player.name, player.isSlim);
                    skin.source = player.skinUrl;
                    add(download(player.skinUrl), skin);
                } else {
                    addLink(line);
                }
            } catch (IOException e) {
                LogManager.debug("No skin from " + line + ": " + e.getMessage());
                problems.add(PLAYER.matcher(line).matches()
                    ? GetText.tr("There is no player called {0}, or Minecraft's server doesn't answer.", line)
                    : GetText.tr("There is no skin at {0}.", line));
            }
        }
    }

    private void addLink(String link) throws IOException {
        HttpUrl url = HttpUrl.parse(link);
        if (url == null) {
            throw new IOException("Not a link");
        }
        // these only let browsers in
        if (url.host().endsWith("namemc.com") || url.host().endsWith("minecraftskins.com")) {
            browserLinks.add(link);
            return;
        }

        byte[] png = download(link);
        String file = url.pathSegments().get(url.pathSize() - 1);
        Skin skin = SkinFile.withoutDetails(file, png);
        // Minecraft's links end with a hash, which is no name
        if (skin.name.isEmpty() || skin.name.matches("[0-9a-f]{20,}")) {
            skin.name = "Skin";
        }
        skin.source = link;
        add(png, skin);
    }

    /**
     * @param link Minecraft still gives out links without encryption, although its server has it
     */
    static byte[] download(String link) throws IOException {
        String url = link.replaceFirst("^http://textures\\.minecraft\\.net/", "https://textures.minecraft.net/");
        Request request;
        try {
            request = new Request.Builder().url(url).build();
        } catch (IllegalArgumentException e) {
            throw new IOException("Not a link", e);
        }
        try (Response response = Network.CLIENT.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("The server answered with " + response.code());
            }
            byte[] file = SkinFile.readLimited(response.body().byteStream(), SkinImage.MAX_BYTES);
            if (file == null) {
                throw new IOException("The file is too big");
            }
            return file;
        }
    }

    /**
     * @return the skins of other launchers on this computer, by the launcher's name
     */
    public static Map<String, Path> getOtherLaunchers() {
        Path home = Paths.get(System.getProperty("user.home"));
        Map<String, Path[]> places = new LinkedHashMap<>();
        if (OS.isWindows()) {
            Path data = System.getenv("APPDATA") == null ? home : Paths.get(System.getenv("APPDATA"));
            places.put("Minecraft Launcher", new Path[] {
                data.resolve(".minecraft/launcher_custom_skins.json"),
                data.resolve(".minecraft/launcher_custom_skins_microsoft_store.json") });
            places.put("Prism Launcher", new Path[] { data.resolve("PrismLauncher/skins") });
        } else if (OS.isMac()) {
            Path data = home.resolve("Library/Application Support");
            places.put("Minecraft Launcher", new Path[] { data.resolve("minecraft/launcher_custom_skins.json") });
            places.put("Prism Launcher", new Path[] { data.resolve("PrismLauncher/skins") });
        } else {
            places.put("Minecraft Launcher", new Path[] {
                home.resolve(".minecraft/launcher_custom_skins.json"),
                home.resolve(".var/app/com.mojang.Minecraft/.minecraft/launcher_custom_skins.json") });
            places.put("Prism Launcher", new Path[] {
                home.resolve(".local/share/PrismLauncher/skins"),
                home.resolve(".var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher/skins") });
        }

        Map<String, Path> found = new LinkedHashMap<>();
        places.forEach((name, paths) -> Stream.of(paths).filter(Files::exists).findFirst()
            .ifPresent(path -> found.put(name, path)));
        return found;
    }
}
