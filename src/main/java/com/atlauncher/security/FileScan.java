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
package com.atlauncher.security;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.FileSystem;
import com.atlauncher.Gsons;
import com.atlauncher.Network;
import com.atlauncher.data.modrinth.ModrinthFile;
import com.atlauncher.data.modrinth.ModrinthVersion;
import com.atlauncher.data.modrinth.pack.ModrinthModpackFile;
import com.atlauncher.data.modrinth.pack.ModrinthModpackManifest;
import com.atlauncher.managers.ActivityLog;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.ArchiveUtils;
import com.atlauncher.utils.FileUtils;
import com.atlauncher.utils.ModrinthApi;
import com.google.gson.JsonParseException;

import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Scans files that are in no instance: from a link, or anywhere on the computer. Nothing is ever started, and what was
 * downloaded or unpacked for it is deleted at the end.
 *
 * Use one for each scan, not on Swing's thread, and read the lists afterwards.
 */
public final class FileScan {
    private static final long MAX_DOWNLOAD = 2_000_000_000;
    private static final int MAX_DEPTH = 3;
    private static final Pattern MODRINTH = Pattern.compile("https?://(?:www\\.)?modrinth\\.com/"
        + "(?:mod|plugin|datapack|resourcepack|shader|modpack|project)/([^/?#]+)(?:/version/([^/?#]+))?.*");
    private static final Pattern CURSEFORGE = Pattern.compile("https?://(?:www\\.|legacy\\.)?curseforge\\.com/.*");
    /**
     * Where a Modrinth pack may load its files from, by Modrinth's own rules. A bad pack could name any address, also
     * one in the user's home network.
     */
    private static final Pattern PACK_HOSTS = Pattern
        .compile("https://(cdn\\.modrinth\\.com|github\\.com|raw\\.githubusercontent\\.com|gitlab\\.com)/.*");

    /**
     * Files in which something was found
     */
    public final List<ModScanner.Result> results = new ArrayList<>();
    /**
     * Files that have nothing to do with Minecraft
     */
    public final List<String> strangers = new ArrayList<>();
    /**
     * What the user has to know besides, such as what couldn't be scanned. Whole sentences.
     */
    public final List<String> problems = new ArrayList<>();
    /**
     * How many files were looked at, also those inside of packs
     */
    public int scanned;

    private final Consumer<String> progress;
    private final BooleanSupplier isCancelled;
    private Path folder;
    private int files;

    /**
     * @param progress gets a sentence about what happens at the moment
     */
    public FileScan(Consumer<String> progress, BooleanSupplier isCancelled) {
        this.progress = progress;
        this.isCancelled = isCancelled;
    }

    /**
     * The page of a mod or pack on Modrinth, or the address of a file
     */
    public void scanLink(String text) {
        String link = text.trim();
        HttpUrl url = HttpUrl.parse(link.contains("://") ? link : "https://" + link);
        if (url == null) {
            problems.add(GetText.tr("This is not a link."));
            return;
        }

        run(link, () -> {
            Matcher modrinth = MODRINTH.matcher(url.toString());
            if (modrinth.matches()) {
                scanModrinth(modrinth.group(1), modrinth.group(2));
            } else if (CURSEFORGE.matcher(url.toString()).matches()) {
                // shortcut: opening these needs our CurseForge key, add it when there is one
                problems.add(GetText.tr(
                    "The launcher can't open links to CurseForge yet. Download the file in your browser, but don't open it, and choose it here."));
            } else {
                download(url.toString(), null, url.host(), 0);
            }
        });
    }

    /**
     * @param paths files, which can be anything, or folders, in which only mods and packs are looked for
     */
    public void scanFiles(List<Path> paths) {
        run(paths.toString(), () -> {
            for (Path path : paths) {
                List<Path> found = Files.isDirectory(path) ? list(path) : Collections.singletonList(path);
                if (found.isEmpty()) {
                    // #. {0} is the name of a folder
                    problems.add(GetText.tr("There are no mods or packs in {0}.", path.getFileName()));
                }
                for (Path file : found) {
                    if (isCancelled.getAsBoolean()) {
                        return;
                    }
                    Path parent = file.toAbsolutePath().getParent();
                    checkAndName(file, file.getFileName().toString(), String.valueOf(parent.getFileName()), 0);
                }
            }
        });
    }

    private interface Work {
        void run() throws IOException;
    }

    private void run(String what, Work work) {
        try {
            folder = Files.createTempDirectory(FileSystem.TEMP, "scan");
            work.run();
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't finish the scan", e);
            problems.add(GetText.tr("The scan couldn't be finished: {0}", e.getMessage()));
        } finally {
            if (folder != null) {
                FileUtils.deleteDirectory(folder);
            }
            ModScanner.save();
        }

        List<String> lines = new ArrayList<>();
        results.forEach(result -> lines.add(result.place + ", " + result));
        strangers.forEach(name -> lines.add("Not from Minecraft: " + name));
        lines.addAll(problems);
        ActivityLog.SCANNER.write("Scanned " + scanned + " files of " + what, lines);
    }

    /**
     * Folders that may not be read are left out, and links aren't followed, because they can lead in circles
     */
    private static List<Path> list(Path root) throws IOException {
        List<Path> found = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                if (attributes.isRegularFile() && file.getFileName().toString().toLowerCase(Locale.ROOT)
                    .matches(".*\\.(jar|zip|litemod|mrpack|mcpack|mcaddon)")) {
                    found.add(file);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException e) {
                return FileVisitResult.CONTINUE;
            }
        });
        return found;
    }

    private void scanModrinth(String project, String wanted) throws IOException {
        List<ModrinthVersion> versions = ModrinthApi.getVersions(project);
        ModrinthVersion version = versions == null ? null : versions.stream()
            .filter(v -> wanted == null || wanted.equals(v.id) || wanted.equals(v.versionNumber))
            .filter(v -> v.files != null && !v.files.isEmpty()).findFirst().orElse(null);
        if (version == null) {
            problems.add(GetText.tr("There is nothing to download behind this link."));
            return;
        }

        ModrinthFile file = version.getPrimaryFile();
        download(file.url, file.filename, "Modrinth", 0);
    }

    /**
     * @param name if it's known, otherwise it's taken from the address
     */
    private void download(String url, String name, String place, int depth) throws IOException {
        progress.accept(GetText.tr("Downloading {0}", name == null ? place : name));
        Path file = folder.resolve("file" + files++);
        String shown = name;
        // not our Download, because that has no limit and can't be stopped
        try (Response response = Network.CLIENT.newCall(new Request.Builder().url(url).build()).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                problems.add(GetText.tr("{0} can't be downloaded. The server answered with error {1}.",
                    name == null ? url : name, response.code()));
                return;
            }
            if (shown == null) {
                List<String> parts = response.request().url().pathSegments();
                shown = parts.get(parts.size() - 1).isEmpty() ? place : parts.get(parts.size() - 1);
            }
            try (InputStream in = response.body().byteStream(); OutputStream out = Files.newOutputStream(file)) {
                byte[] buffer = new byte[64 * 1024];
                long size = 0;
                for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
                    size += read;
                    if (isCancelled.getAsBoolean()) {
                        return;
                    }
                    if (size > MAX_DOWNLOAD) {
                        problems.add(GetText.tr("{0} is too large to be scanned.", shown));
                        return;
                    }
                    out.write(buffer, 0, read);
                }
            }
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't download " + url, e, false);
            problems.add(GetText.tr("{0} can't be downloaded. Check the link and your connection.",
                name == null ? url : name));
            return;
        }

        if (isWebPage(file)) {
            problems.add(GetText.tr(
                "This link opens a web page, not a file. Copy the address of the download button there instead."));
        } else {
            checkAndName(file, shown, place, depth);
        }
        Files.deleteIfExists(file);
    }

    private static boolean isWebPage(Path file) throws IOException {
        String start = new String(JarScan.readStart(file), StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
        return start.trim().startsWith("<") && (start.contains("<html") || start.contains("<!doctype html"));
    }

    /**
     * Only names strangers that the user chose. Packs also bring ordinary libraries.
     */
    private void checkAndName(Path file, String name, String place, int depth) throws IOException {
        if (!check(file, name, place, depth) && depth == 0) {
            strangers.add(name);
        }
    }

    /**
     * @return if it has to do with Minecraft, so nothing is said if that's not sure
     */
    private boolean check(Path file, String name, String place, int depth) throws IOException {
        if (isCancelled.getAsBoolean()) {
            return true;
        }
        // #. {0} is the name of a file
        progress.accept(GetText.tr("Scanning {0}", name));
        scanned++;

        if (!Files.isReadable(file)) {
            problems.add(GetText.tr("{0} can't be read.", name));
            return true;
        }
        if (!JarScan.isArchive(file)) {
            if (JarScan.isWindowsProgram(JarScan.readStart(file))) {
                problems.add(GetText.tr(
                    "{0} is a Windows program. Mods never are, so don't start it if somebody sent it to you as one.",
                    name));
            }
            return false;
        }
        if (depth == MAX_DEPTH || !JarScan.isContainer(file)) {
            return ModScanner.scanFile(file, name, place, results);
        }

        boolean[] isMinecraft = { false };
        JarScan.Report report = JarScan.scan(file, (path, data) -> {
            Path inner = Files.write(folder.resolve("file" + files++), data);
            isMinecraft[0] |= check(inner, path.substring(path.lastIndexOf('/') + 1), name, depth + 1);
            Files.delete(inner);
        });
        if (!report.signs.isEmpty()) {
            results.add(ModScanner.createResult(file, name, place, report.signs));
        }
        // a pack in a pack could go on forever
        if (depth == 0) {
            scanListedMods(file, name);
        }
        return isMinecraft[0] || report.isMinecraft;
    }

    /**
     * Modpacks mostly contain a list of mods and where to get them, not the mods. They're always downloaded: the list
     * also has their fingerprints, but a bad pack could name those of other files.
     */
    private void scanListedMods(Path pack, String name) throws IOException {
        if (ArchiveUtils.archiveContainsFile(pack, "manifest.json")
            && String.valueOf(ArchiveUtils.getFile(pack, "manifest.json")).contains("\"projectID\"")) {
            problems.add(GetText.tr(
                "{0} gets its mods from CurseForge, which the launcher can't do yet. Only what is in the pack itself was scanned.",
                name));
        }
        if (!ArchiveUtils.archiveContainsFile(pack, "modrinth.index.json")) {
            return;
        }

        ModrinthModpackManifest manifest;
        try {
            manifest = Gsons.DEFAULT.fromJson(ArchiveUtils.getFile(pack, "modrinth.index.json"),
                ModrinthModpackManifest.class);
        } catch (JsonParseException e) {
            manifest = null;
        }
        if (manifest == null || manifest.files == null) {
            problems.add(GetText.tr("The list of mods in {0} can't be read.", name));
            return;
        }

        for (ModrinthModpackFile file : manifest.files) {
            // the others are pictures, sounds and settings
            if (file == null || file.path == null || !file.path.toLowerCase(Locale.ROOT).endsWith(".jar")) {
                continue;
            }
            if (isCancelled.getAsBoolean()) {
                return;
            }
            String mod = file.path.substring(file.path.lastIndexOf('/') + 1);
            if (file.downloads == null || file.downloads.isEmpty()
                || !PACK_HOSTS.matcher(String.valueOf(file.downloads.get(0))).matches()) {
                problems.add(GetText.tr(
                    "{0} would come from an address that packs may not use, so it was not downloaded.", mod));
            } else {
                download(file.downloads.get(0), mod, name, 1);
            }
        }
    }
}
