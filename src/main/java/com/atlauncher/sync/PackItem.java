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
package com.atlauncher.sync;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.atlauncher.Gsons;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.Instance;
import com.atlauncher.data.modrinth.ModrinthFile;
import com.atlauncher.data.modrinth.pack.ModrinthModpackFile;
import com.atlauncher.data.modrinth.pack.ModrinthModpackManifest;
import com.google.common.hash.Hashing;

/**
 * Which Minecraft version, loader and mods an instance has, in the format of a Modrinth pack. The mods themselves are
 * downloaded from Modrinth again. CurseForge doesn't allow storing its data, so mods from there are only named.
 */
public final class PackItem extends SyncItem {
    private final Instance instance;

    public PackItem(Instance instance) {
        super("packs", instance.getRoot().getFileName().toString());
        this.instance = instance;
    }

    @Override
    public boolean exists() {
        return true;
    }

    @Override
    public String getFingerprint() {
        return Hashing.sha256().hashString(getContent(), StandardCharsets.UTF_8).toString();
    }

    @Override
    public void write(Path file, SyncProgress progress) throws IOException {
        Files.write(file, getContent().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * An installed instance never changes on its own. The Sync page can install the list as another instance.
     */
    @Override
    public void read(Path file) {
    }

    /**
     * Both computers still have their instance, so the newer list can replace the other.
     */
    @Override
    public boolean keepBoth(Path file) {
        return true;
    }

    /**
     * Makes a pack that the launcher can install from a downloaded list.
     */
    public static void createPack(Path list, Path mrpack) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(mrpack))) {
            zip.putNextEntry(new ZipEntry("modrinth.index.json"));
            Files.copy(list, zip);
            zip.closeEntry();
        }
    }

    /**
     * Writes the modrinth.index.json of this instance. Disabled mods are left out.
     */
    private String getContent() {
        ModrinthModpackManifest manifest = new ModrinthModpackManifest();
        manifest.formatVersion = 1;
        manifest.game = "minecraft";
        manifest.versionId = instance.launcher.version;
        manifest.name = instance.launcher.name;
        manifest.files = new ArrayList<>();
        manifest.dependencies = new HashMap<>();
        manifest.dependencies.put("minecraft", instance.id);
        if (instance.launcher.loaderVersion != null) {
            manifest.dependencies.put(instance.launcher.loaderVersion.getTypeForModrinthExport(),
                instance.launcher.loaderVersion.version);
        }

        List<String> others = new ArrayList<>();
        for (DisableableMod mod : instance.launcher.mods) {
            if (mod.disabled || !mod.getFile(instance).exists()) {
                continue;
            }

            if (mod.modrinthVersion == null) {
                others.add(mod.file);
                continue;
            }

            ModrinthFile source = mod.modrinthVersion.files.stream().filter(f -> f.filename.equals(mod.file))
                .findFirst().orElseGet(mod.modrinthVersion::getPrimaryFile);
            ModrinthModpackFile file = new ModrinthModpackFile();
            file.path = instance.getRoot().relativize(mod.getFile(instance).toPath()).toString().replace('\\', '/');
            file.hashes = source.hashes;
            file.fileSize = source.size;
            file.downloads = Collections.singletonList(source.url);
            manifest.files.add(file);
        }

        if (!others.isEmpty()) {
            Collections.sort(others);
            manifest.summary = "Not from Modrinth, add them yourself: " + String.join(", ", others);
        }

        return Gsons.DEFAULT.toJson(manifest);
    }
}
