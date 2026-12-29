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
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.Gsons;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.ModManagement;
import com.atlauncher.managers.ActivityLog;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.FileUtils;
import com.atlauncher.utils.Hashing;
import com.atlauncher.utils.SecurityUtils;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

/**
 * Checks the mods of an instance or server for malware. Everything happens on this computer, nothing is sent.
 */
public final class ModScanner {
    /**
     * Results by the hash of the file. Change the number when {@link JarScan} looks for more, so all are scanned again.
     */
    private static final Path RESULTS = FileSystem.CACHE.resolve("mod_scan_5.json");
    /**
     * Where the files with code are
     */
    private static final String[] FOLDERS = { "mods", "jarmods", "plugins" };

    private static Map<String, Saved> saved;

    /**
     * What is remembered about a file
     */
    private static final class Saved {
        private Set<Sign> signs;
        private boolean minecraft;
        private boolean trusted;
    }

    /**
     * A mod with something in it
     */
    public static final class Result {
        /**
         * Null for files that are not in one, such as from a link. Those can't be disabled.
         */
        public final @Nullable ModManagement instanceOrServer;
        public final Path file;
        public final Set<Sign> signs;
        /**
         * What to call the file, and the instance, pack or folder it is in
         */
        public final String name;
        public final String place;
        private final String hash;

        private Result(ModManagement instanceOrServer, Path file, Set<Sign> signs, String hash) {
            this(instanceOrServer, file, file.getFileName().toString(), instanceOrServer.getName(), signs, hash);
        }

        private Result(@Nullable ModManagement instanceOrServer, Path file, String name, String place, Set<Sign> signs,
            String hash) {
            this.instanceOrServer = instanceOrServer;
            this.file = file;
            this.name = name;
            this.place = place;
            this.signs = signs;
            this.hash = hash;
        }

        public boolean isDangerous() {
            return signs.stream().anyMatch(sign -> sign.dangerous);
        }

        /**
         * If the game must not start with it, whatever the user says
         */
        public boolean isBlocked() {
            return App.settings.blockMalware && isCertain();
        }

        public boolean isCertain() {
            return signs.stream().anyMatch(Sign::isCertain);
        }

        @Override
        public String toString() {
            return (instanceOrServer == null ? name : instanceOrServer.getRoot().relativize(file)) + ": " + signs
                + ", SHA-512 " + hash;
        }
    }

    private ModScanner() {
    }

    /**
     * Takes seconds the first time and little after that, because only new files are read. Not for Swing's thread.
     *
     * @return only the mods in which something was found, without those the user trusts
     */
    public static synchronized List<Result> scan(ModManagement instanceOrServer) {
        load();
        List<Path> files = getFiles(instanceOrServer.getRoot());

        List<Path> infected = new ArrayList<>();
        try {
            infected = SecurityUtils.scanForFractureiser(files);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        ScannerList list = ScannerList.get();
        List<Result> results = new ArrayList<>();
        for (Path file : files) {
            String hash = Hashing.sha512(file).toString();
            Saved known = look(file, hash);
            Set<Sign> signs = EnumSet.noneOf(Sign.class);
            signs.addAll(known.signs);
            if (infected.contains(file)) {
                signs.add(Sign.VIRUS);
            }
            list.apply(hash, signs);

            Result result = new Result(instanceOrServer, file, signs, hash);
            if (!signs.isEmpty() && (!known.trusted || result.isBlocked())) {
                results.add(result);
            }
        }

        save();
        ActivityLog.SCANNER.write("Scanned " + files.size() + " files of " + instanceOrServer.getName() + ", "
            + (results.isEmpty() ? "nothing found" : "found something in " + results.size()),
            results.stream().map(Result::toString).collect(Collectors.toList()));
        return results;
    }

    /**
     * Takes the result of an earlier scan if there is one
     */
    private static Saved look(Path file, String hash) {
        Saved known = saved.get(hash);
        if (known == null || known.signs == null) {
            JarScan.Report report = JarScan.scan(file);
            known = new Saved();
            known.signs = report.signs;
            known.minecraft = report.isMinecraft;
            // files that couldn't be read all have the same hash, so that must not be remembered. And if the user
            // closed the window, only a part was read.
            if (!hash.equals(Hashing.EMPTY_HASH_CODE.toString()) && !Thread.currentThread().isInterrupted()) {
                saved.put(hash, known);
            }
        }
        return known;
    }

    /**
     * Checks one file from anywhere, for {@link FileScan}. Files the user trusts are shown too, because they asked.
     *
     * @param results gets what was found, if anything
     * @return if it has to do with Minecraft
     */
    static synchronized boolean scanFile(Path file, String name, String place, List<Result> results) {
        load();
        String hash = Hashing.sha512(file).toString();
        Saved known = look(file, hash);
        Set<Sign> signs = EnumSet.noneOf(Sign.class);
        signs.addAll(known.signs);
        try {
            if (!SecurityUtils.scanForFractureiser(Collections.singletonList(file)).isEmpty()) {
                signs.add(Sign.VIRUS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        ScannerList.get().apply(hash, signs);
        if (!signs.isEmpty()) {
            results.add(new Result(null, file, name, place, signs, hash));
        }
        return known.minecraft;
    }

    /**
     * For packs, which are never remembered as a whole
     */
    static Result createResult(Path file, String name, String place, Set<Sign> signs) {
        return new Result(null, file, name, place, signs, Hashing.sha512(file).toString());
    }

    /**
     * What the user has to know before the game starts. Malware is also looked for if only the warnings are off,
     * because the setting for blocking it is a separate one.
     */
    public static List<Result> scanBeforeStart(ModManagement instanceOrServer) {
        if (!App.settings.scanModsOnLaunch && !App.settings.blockMalware) {
            return new ArrayList<>();
        }
        return scan(instanceOrServer).stream()
            .filter(result -> result.isBlocked() || (App.settings.scanModsOnLaunch && result.isDangerous()))
            .collect(Collectors.toList());
    }

    /**
     * Doesn't warn about exactly these files again. A new version of them is checked like any other.
     */
    public static synchronized void trust(Collection<Result> results) {
        ActivityLog.SCANNER.write("The user trusts these", results.stream().map(Result::toString)
            .collect(Collectors.toList()));
        load();
        results.forEach(result -> {
            Saved known = saved.get(result.hash);
            if (known != null) {
                known.trusted = true;
            }
        });
        save();
    }

    /**
     * Moves the files to where disabled mods are, so nothing is lost if it was a false alarm
     *
     * @return if it worked for all of them
     */
    public static boolean disable(Collection<Result> results) {
        boolean success = true;
        for (Result result : results) {
            success &= disable(result.instanceOrServer, result.file);
        }
        ActivityLog.SCANNER.write(success ? "Disabled" : "Couldn't disable all of these",
            results.stream().map(Result::toString).collect(Collectors.toList()));
        return success;
    }

    /**
     * @param file also one that isn't in the list of mods
     */
    public static boolean disable(ModManagement owner, Path file) {
        DisableableMod mod = getMod(owner, file);
        if (mod != null) {
            boolean success = mod.disable(owner);
            owner.save();
            return success;
        }

        Path folder = owner.getRoot().resolve("disabledmods");
        FileUtils.createDirectory(folder);
        return FileUtils.moveFile(file, folder.resolve(file.getFileName()), false);
    }

    /**
     * @return what the launcher knows about this file, null if somebody put it there by hand
     */
    @Nullable
    public static DisableableMod getMod(ModManagement owner, Path file) {
        return owner.getMods().stream().filter(mod -> !mod.disabled && mod.getFile(owner) != null
            && mod.getFile(owner).toPath().toAbsolutePath().equals(file.toAbsolutePath())).findFirst().orElse(null);
    }

    static List<Path> getFiles(Path root) {
        List<Path> files = new ArrayList<>();
        for (String name : FOLDERS) {
            Path folder = root.resolve(name);
            if (!Files.isDirectory(folder)) {
                continue;
            }

            // some loaders look into folders in it too
            try (Stream<Path> stream = Files.walk(folder)) {
                files.addAll(stream.filter(Files::isRegularFile)
                    .filter(file -> file.getFileName().toString().toLowerCase(Locale.ROOT)
                        .matches(".*\\.(jar|zip|litemod)"))
                    .collect(Collectors.toList()));
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't list " + folder, e);
            }
        }
        return files;
    }

    private static void load() {
        if (saved != null) {
            return;
        }

        saved = new HashMap<>();
        if (Files.exists(RESULTS)) {
            try (Reader reader = new InputStreamReader(Files.newInputStream(RESULTS), StandardCharsets.UTF_8)) {
                Map<String, Saved> known = Gsons.DEFAULT.fromJson(reader, new TypeToken<Map<String, Saved>>() {
                }.getType());
                if (known != null) {
                    saved.putAll(known);
                }
            } catch (IOException | JsonParseException e) {
                LogManager.logStackTrace("Couldn't read the results of earlier scans", e, false);
            }
        }
    }

    static synchronized void save() {
        load();
        try (Writer writer = new OutputStreamWriter(Files.newOutputStream(RESULTS), StandardCharsets.UTF_8)) {
            Gsons.DEFAULT_SLIM.toJson(saved, writer);
        } catch (IOException | JsonParseException e) {
            LogManager.logStackTrace("Couldn't save the results of the scan", e, false);
        }
    }
}
