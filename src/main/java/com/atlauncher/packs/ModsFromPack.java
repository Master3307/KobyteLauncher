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
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import com.atlauncher.Gsons;
import com.atlauncher.data.modrinth.pack.ModrinthModpackFile;
import com.atlauncher.data.modrinth.pack.ModrinthModpackManifest;
import com.atlauncher.network.Download;
import com.atlauncher.utils.FileProgress;
import com.google.gson.JsonParseException;

/**
 * Takes only the mods out of a .mrpack, ours or anyone's, to add them to an instance that is already there. Nothing else
 * in the pack is touched, and mods the instance has stay as they are.
 */
public final class ModsFromPack {
    /**
     * Only files directly in the two folders, so a name can't lead anywhere else
     */
    private static final Pattern MOD = Pattern
        .compile("(?:(?:client-)?overrides/)?(mods|disabledmods)/([^/\\\\:]+\\.(?:jar|zip))");
    /**
     * The only ones Modrinth's format allows
     */
    private static final List<String> HOSTS = Arrays.asList("cdn.modrinth.com", "github.com",
        "raw.githubusercontent.com", "gitlab.com");

    private final Path file;
    private final ModrinthModpackManifest manifest;

    /**
     * @throws IOException if it isn't such a pack
     */
    public ModsFromPack(Path file) throws IOException {
        this.file = file;
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry index = zip.getEntry("modrinth.index.json");
            if (index == null) {
                throw new IOException("There is no modrinth.index.json in it");
            }
            try (InputStreamReader reader = new InputStreamReader(zip.getInputStream(index),
                StandardCharsets.UTF_8)) {
                manifest = Gsons.DEFAULT.fromJson(reader, ModrinthModpackManifest.class);
            }
        } catch (JsonParseException | IllegalArgumentException e) {
            throw new IOException("Its modrinth.index.json can't be read", e);
        }
        if (manifest == null || manifest.files == null || manifest.dependencies == null) {
            throw new IOException("Its modrinth.index.json isn't complete");
        }
    }

    public String getMinecraft() {
        return manifest.dependencies.get("minecraft");
    }

    /**
     * Downloads and unpacks the mods
     *
     * @param instance the folder with the mods folder in it
     * @return how many were added
     */
    public int addTo(Path instance) throws IOException {
        // the mods the instance has already are skipped, so it can end early
        try (FileProgress progress = FileProgress.start(FileProgress.Action.DOWNLOADING, () -> manifest.files.stream()
            .mapToLong(entry -> entry.fileSize == null ? 0 : entry.fileSize).sum())) {
            return download(instance) + unpack(instance);
        }
    }

    private int download(Path instance) throws IOException {
        int added = 0;
        for (ModrinthModpackFile entry : manifest.files) {
            Path target = getTarget(instance, entry.path);
            boolean isForServers = entry.env != null && "unsupported".equals(entry.env.get("client"));
            if (target == null || isForServers) {
                continue;
            }
            String sha1 = entry.hashes == null ? null : entry.hashes.get("sha1");
            String url = entry.downloads == null ? null
                : entry.downloads.stream().filter(ModsFromPack::isAllowed).findFirst().orElse(null);
            if (sha1 == null || url == null) {
                throw new IOException("No safe download for " + entry.path);
            }
            Files.createDirectories(target.getParent());
            // checks the hash, so it is the file the pack means
            Download.build().setUrl(url).downloadTo(target).hash(sha1).downloadFile();
            added++;
        }
        return added;
    }

    private int unpack(Path instance) throws IOException {
        int added = 0;
        try (ZipFile zip = new ZipFile(file.toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                Path target = entry.getName().contains("overrides/") ? getTarget(instance, entry.getName()) : null;
                if (target != null) {
                    Files.createDirectories(target.getParent());
                    try (InputStream in = zip.getInputStream(entry)) {
                        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                    added++;
                }
            }
        }
        return added;
    }

    /**
     * @return null if it isn't a mod, or the instance already has it, turned on or off
     */
    static Path getTarget(Path instance, String path) {
        Matcher mod = path == null ? null : MOD.matcher(path.replace('\\', '/'));
        if (mod == null || !mod.matches()) {
            return null;
        }
        for (String folder : new String[] { "mods", "disabledmods" }) {
            if (Files.exists(instance.resolve(folder).resolve(mod.group(2)))) {
                return null;
            }
        }
        return instance.resolve(mod.group(1)).resolve(mod.group(2));
    }

    static boolean isAllowed(String url) {
        try {
            URI uri = URI.create(url);
            return "https".equals(uri.getScheme()) && HOSTS.contains(uri.getHost());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
