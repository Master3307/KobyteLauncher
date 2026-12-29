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
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.atlauncher.utils.ArchiveUtils;
import com.atlauncher.utils.FileUtils;
import com.google.common.hash.Hashing;

/**
 * A file or a folder of an instance. A folder is synced as one zip: a world made of parts from two computers is broken.
 */
public final class FileItem extends SyncItem {
    private final Path path;
    private final boolean folder;

    /**
     * @param folder if it is a folder, which is packed into one zip
     * @param kind see {@link SyncItem#SyncItem}
     */
    public FileItem(Path path, boolean folder, String kind, String... names) {
        super(kind, names);
        this.path = path;
        this.folder = folder;
    }

    @Override
    public boolean exists() {
        return folder ? Files.isDirectory(path) : Files.isRegularFile(path);
    }

    /**
     * From names, sizes and times only, because reading whole worlds each time would take too long.
     */
    @Override
    public String getFingerprint() throws IOException {
        StringBuilder builder = new StringBuilder();
        for (Path file : getFiles()) {
            builder.append(path.toRealPath().relativize(file)).append('\n').append(Files.size(file)).append('\n')
                .append(Files.getLastModifiedTime(file).toMillis()).append('\n');
        }
        return Hashing.sha256().hashString(builder, StandardCharsets.UTF_8).toString();
    }

    @Override
    public long getSize() throws IOException {
        long size = 0;
        for (Path file : getFiles()) {
            size += Files.size(file);
        }
        return size;
    }

    @Override
    public void write(Path file, SyncProgress progress) throws IOException {
        if (!folder) {
            Files.copy(path, file, StandardCopyOption.REPLACE_EXISTING);
            return;
        }

        try (OutputStream out = Files.newOutputStream(file); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Path source : getFiles()) {
                progress.checkCancelled();
                ZipEntry entry = new ZipEntry(path.toRealPath().relativize(source).toString().replace('\\', '/'));
                entry.setTime(Files.getLastModifiedTime(source).toMillis());
                zip.putNextEntry(entry);
                Files.copy(source, zip);
                zip.closeEntry();
            }
        }
    }

    @Override
    public void read(Path file) throws IOException {
        unpackTo(file, path);
    }

    /**
     * Puts the downloaded one next to ours, as "World (2)". It is synced as its own item from then on.
     */
    @Override
    public boolean keepBoth(Path file) throws IOException {
        String name = path.getFileName().toString();
        int dot = folder ? -1 : name.lastIndexOf('.');
        String start = dot > 0 ? name.substring(0, dot) : name;
        String end = dot > 0 ? name.substring(dot) : "";

        Path copy;
        int number = 2;
        do {
            copy = path.resolveSibling(start + " (" + number++ + ")" + end);
        } while (Files.exists(copy));

        unpackTo(file, copy);
        return true;
    }

    /**
     * Replaces a file or folder in one step, as far as the system allows it. If something goes wrong, the old one comes
     * back.
     */
    private void unpackTo(Path file, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        Path fresh = target.resolveSibling(".sync-new");
        Path old = target.resolveSibling(".sync-old");
        FileUtils.deleteDirectoryQuietly(fresh);

        if (folder) {
            Files.createDirectories(fresh);
            if (!ArchiveUtils.extract(file, fresh)) {
                FileUtils.deleteDirectoryQuietly(fresh);
                throw new IOException("Failed to unpack " + key);
            }
        } else {
            Files.copy(file, fresh, StandardCopyOption.REPLACE_EXISTING);
        }

        // the old content only goes when the new one is in its place
        boolean replace = Files.exists(target);
        if (replace) {
            FileUtils.deleteDirectoryQuietly(old);
            Files.move(target, old, StandardCopyOption.REPLACE_EXISTING);
        }
        try {
            Files.move(fresh, target);
        } catch (IOException e) {
            if (replace) {
                Files.move(old, target);
            }
            throw e;
        }
        if (replace) {
            FileUtils.deleteDirectoryQuietly(old);
            Files.deleteIfExists(old);
        }
    }

    /**
     * Without programs, which don't belong into a config or a world, and the file Minecraft locks an open world with.
     */
    private List<Path> getFiles() throws IOException {
        try (Stream<Path> walk = Files.walk(path.toRealPath())) {
            return walk.filter(Files::isRegularFile)
                .filter(file -> !file.getFileName().toString().equals("session.lock")
                    && !file.getFileName().toString().matches("(?i).*\\.(jar|exe|dll|so|dylib|bat|cmd|msi)"))
                .sorted().collect(Collectors.toList());
        }
    }
}
