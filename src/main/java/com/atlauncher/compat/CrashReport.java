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
package com.atlauncher.compat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;

import com.atlauncher.data.ModManagement;
import com.atlauncher.data.Server;
import com.atlauncher.managers.LogManager;

/**
 * Finds out why Minecraft crashed, from its crash report or its log. It's a guess: a mod that is named in the error is
 * often the one to blame, but not always.
 */
public final class CrashReport {
    /**
     * What can be told without knowing the mods
     */
    public enum Cause {
        OUT_OF_MEMORY("java.lang.OutOfMemoryError|insufficient memory for the Java Runtime"),
        MODS_DONT_FIT("Incompatible mods? found|mods are incompatible|Missing or unsupported mandatory dependencies"),
        WRONG_JAVA("UnsupportedClassVersionError|compiled by a more recent version of the Java Runtime"),
        GRAPHICS("Pixel format not accelerated|GLFW error 6554[23]|(ig\\w+icd64|atio6axx|nvoglv64)\\.dll"),
        MOD(null),
        UNKNOWN(null);

        private final Pattern pattern;

        Cause(String pattern) {
            this.pattern = pattern == null ? null : Pattern.compile(pattern);
        }
    }

    /**
     * How loaders name the mod in an error message, the surest first
     */
    private static final Pattern[] MOD_NAMES = { Pattern.compile("\\bfrom mod ([\\w-]+)"),
        Pattern.compile("provided by '([\\w-]+)'"), Pattern.compile("\\(([\\w-]+)\\) has failed to load correctly") };
    /**
     * Written by a mod that adds this to crash reports, like "Suspected Mods: Sodium (sodium), Iris (iris)"
     */
    private static final Pattern SUSPECTED = Pattern.compile("Suspected Mods?: (.+)");
    private static final Pattern FRAME = Pattern.compile("^\\s*at (?:([\\w.@/+-]*)/)?([\\w.$]+)\\.[\\w$<>]+\\(");
    /**
     * NeoForge writes the mod before each line, as in "TRANSFORMER/create@6.0.4/"
     */
    private static final Pattern FRAME_MOD = Pattern.compile("TRANSFORMER/([\\w-]+)@");
    /**
     * What both loaders put before each thing that is wrong with the mods
     */
    private static final Pattern DETAIL = Pattern.compile("^\\s+(?:- |(?=Mod ID: ))(.+)");
    private static final Set<String> NOT_MODS = new LinkedHashSet<>(Arrays.asList("minecraft", "java", "fabricloader",
        "fabric-loader", "quilt_loader", "forge", "neoforge", "unknown", "mixinextras"));
    private static final int MAX_SUSPECTS = 3;
    private static final int MAX_DETAILS = 8;

    public final ModManagement instanceOrServer;
    public final Path file;
    public final String text;
    public final Cause cause;
    /**
     * The names of the mods that probably caused it, the likeliest first
     */
    public final List<String> suspects;
    /**
     * What the loader itself wrote about mods that don't fit
     */
    public final List<String> details;

    private CrashReport(ModManagement instanceOrServer, Path file, String text) {
        this.instanceOrServer = instanceOrServer;
        this.file = file;
        this.text = text;

        Cause known = getCause(text);
        this.details = known == Cause.MODS_DONT_FIT ? getDetails(text) : Collections.emptyList();
        this.suspects = known == null ? getSuspects(instanceOrServer, text) : Collections.emptyList();
        this.cause = known != null ? known : suspects.isEmpty() ? Cause.UNKNOWN : Cause.MOD;
    }

    /**
     * The newest crashes first
     */
    public static List<CrashReport> find(Collection<? extends ModManagement> instancesAndServers, int limit) {
        Map<Path, ModManagement> files = new HashMap<>();
        for (ModManagement instanceOrServer : instancesAndServers) {
            Path folder = instanceOrServer.getRoot().resolve("crash-reports");
            if (Files.isDirectory(folder)) {
                try (DirectoryStream<Path> reports = Files.newDirectoryStream(folder, "crash-*.txt")) {
                    reports.forEach(report -> files.put(report, instanceOrServer));
                } catch (IOException e) {
                    LogManager.logStackTrace("Couldn't list the crash reports", e);
                }
            }

            // when mods don't fit or Java is too old, the game stops before there is a crash report
            Path log = instanceOrServer.getRoot().resolve("logs/latest.log");
            Cause cause = Files.isRegularFile(log) ? getCause(readText(log)) : null;
            if (cause == Cause.MODS_DONT_FIT || cause == Cause.WRONG_JAVA) {
                files.put(log, instanceOrServer);
            }
        }

        // read once, or a file that changes meanwhile would confuse the sorting
        Map<Path, Long> times = files.keySet().stream()
            .collect(Collectors.toMap(file -> file, file -> file.toFile().lastModified()));
        return files.entrySet().stream()
            .sorted((a, b) -> Long.compare(times.get(b.getKey()), times.get(a.getKey()))).limit(limit)
            .map(entry -> read(entry.getValue(), entry.getKey())).collect(Collectors.toList());
    }

    static CrashReport read(ModManagement instanceOrServer, Path file) {
        return new CrashReport(instanceOrServer, file, readText(file));
    }

    private static String readText(Path file) {
        try {
            return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't read " + file, e);
            return "";
        }
    }

    private static Cause getCause(String text) {
        return Arrays.stream(Cause.values())
            .filter(cause -> cause.pattern != null && cause.pattern.matcher(text).find()).findFirst().orElse(null);
    }

    private static List<String> getDetails(String text) {
        return Arrays.stream(text.split("\\R")).map(DETAIL::matcher).filter(Matcher::find)
            .map(matcher -> matcher.group(1).trim()).distinct().limit(MAX_DETAILS).collect(Collectors.toList());
    }

    private static List<String> getSuspects(ModManagement instanceOrServer, String text) {
        Matcher suspected = SUSPECTED.matcher(text);
        if (suspected.find() && !suspected.group(1).toLowerCase(Locale.ROOT).startsWith("none")) {
            return Arrays.stream(suspected.group(1).split(", ")).limit(MAX_SUSPECTS).collect(Collectors.toList());
        }

        // what follows describes the game, and its lines name mods that have nothing to do with it
        int end = text.indexOf("A detailed walkthrough of the error");
        String[] lines = (end < 0 ? text : text.substring(0, end)).split("\\R");
        // the real reason is the last "Caused by"
        Collections.reverse(Arrays.asList(lines));

        Set<String> ids = new LinkedHashSet<>();
        for (Pattern pattern : MOD_NAMES) {
            for (String line : lines) {
                Matcher matcher = pattern.matcher(line);
                while (matcher.find()) {
                    ids.add(matcher.group(1));
                }
            }
        }
        ids.removeAll(NOT_MODS);

        Map<Path, List<JarMod>> mods = getMods(instanceOrServer);
        if (ids.isEmpty()) {
            findInFrames(mods, lines, ids);
        }

        Map<String, String> names = new HashMap<>();
        mods.values().forEach(inFile -> inFile.forEach(mod -> names.put(mod.id, mod.name)));
        return ids.stream().map(id -> names.getOrDefault(id, id)).distinct().limit(MAX_SUSPECTS)
            .collect(Collectors.toList());
    }

    private static Map<Path, List<JarMod>> getMods(ModManagement instanceOrServer) {
        Map<Path, List<JarMod>> mods = new HashMap<>();
        for (Path file : ModUpdates.getFiles(instanceOrServer)) {
            mods.put(file, JarMod.read(file, instanceOrServer.getLoaderVersion(), instanceOrServer instanceof Server));
        }
        return mods;
    }

    /**
     * Looks for the files that have the classes in which the error happened
     */
    private static void findInFrames(Map<Path, List<JarMod>> mods, String[] reversedLines, Set<String> ids) {
        List<String> classes = new ArrayList<>();
        for (String line : reversedLines) {
            Matcher named = FRAME_MOD.matcher(line);
            Matcher frame = FRAME.matcher(line);
            if (named.find()) {
                if (!NOT_MODS.contains(named.group(1))) {
                    ids.add(named.group(1));
                }
            } else if (frame.find() && !frame.group(2).matches("(java|javax|jdk|sun|net\\.minecraft|com\\.mojang)\\..*")) {
                classes.add(frame.group(2).replaceAll("\\$.*", "").replace('.', '/') + ".class");
            }
        }

        for (Map.Entry<Path, List<JarMod>> mod : mods.entrySet()) {
            if (classes.isEmpty() || mod.getValue().isEmpty()) {
                continue;
            }
            try (ZipFile zip = new ZipFile(mod.getKey().toFile())) {
                if (classes.stream().anyMatch(name -> zip.getEntry(name) != null)) {
                    ids.add(mod.getValue().get(0).id);
                }
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't open " + mod.getKey(), e, false);
            }
        }
    }
}
