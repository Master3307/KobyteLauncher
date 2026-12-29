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
package com.atlauncher.check;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.compress.archivers.zip.ZipFile;
import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.check.Finding.Kind;
import com.atlauncher.compat.CrashReport;
import com.atlauncher.compat.JarMod;
import com.atlauncher.compat.ModFix;
import com.atlauncher.compat.ModUpdates;
import com.atlauncher.compat.UpdateSolver;
import com.atlauncher.compat.VersionRange;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.Instance;
import com.atlauncher.data.Language;
import com.atlauncher.data.ModManagement;
import com.atlauncher.data.modrinth.ModrinthDownloadMetadata;
import com.atlauncher.data.minecraft.loaders.LoaderVersion;
import com.atlauncher.gui.dialogs.KeyBindsDialog;
import com.atlauncher.gui.dialogs.ModUpdatesDialog;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.ActivityLog;
import com.atlauncher.managers.LogManager;
import com.atlauncher.security.ModScanner;
import com.atlauncher.utils.LevelDat;
import com.atlauncher.utils.OS;

/**
 * Looks for everything that can be wrong with an instance or a server: why it crashed, mods that don't fit together,
 * broken files, settings and worlds, too little memory and keys that are used twice. No fix deletes anything: files are
 * moved to the disabled mods or get another name.
 */
public final class PackCheck {
    /**
     * Added to the names of files that can't be read
     */
    private static final String BROKEN = ".broken";
    private static final int MANY_MODS = 100;
    private static final int MEMORY_FOR_MANY_MODS = 4096;
    private static final int MORE_MEMORY = 2048;
    private static final long LITTLE_SPACE = 2L * 1024 * 1024 * 1024;
    /**
     * How much newer the log can be than the crash that ended the game
     */
    private static final long SAME_START = 5 * 60 * 1000;

    private final ModManagement pack;
    private final Path root;
    private final ModFix mods;
    private final List<Finding> findings = new ArrayList<>();

    private PackCheck(ModManagement pack) {
        this.pack = pack;
        this.root = pack.getRoot();
        this.mods = new ModFix(pack);
    }

    private interface Step {
        void run() throws IOException;
    }

    /**
     * Takes some seconds with many mods, so not for Swing's thread. Needs no internet.
     *
     * @param withScan if the mods are scanned for malware too, which takes the most time
     * @return the worst first
     */
    public static List<Finding> find(ModManagement pack, boolean withScan) {
        PackCheck check = new PackCheck(pack);
        if (withScan) {
            check.findMalware();
        }
        for (Step step : new Step[] { check::findCrash, check::findBrokenFiles, check::findModProblems,
            check::findOtherLoaders, check::findTwice, check::findBrokenSettings, check::findBrokenWorlds, check::findMemory,
            check::findLittleSpace, check::findKeys }) {
            try {
                step.run();
            } catch (IOException | RuntimeException e) {
                // the other steps can still find something
                LogManager.logStackTrace("A part of the pack check didn't work", e);
            }
        }

        check.findings.sort(Comparator.comparing(finding -> finding.kind));
        ActivityLog.PACK_CHECKS.write("Checked " + pack.getName() + ", " + (check.findings.isEmpty() ? "nothing found"
            : "found " + check.findings.size()),
            check.findings.stream().map(Finding::toString).collect(Collectors.toList()));
        return check.findings;
    }

    private Finding add(Kind kind, String title, String text) {
        Finding finding = new Finding(kind, title, text);
        findings.add(finding);
        return finding;
    }

    private void findCrash() throws IOException {
        List<CrashReport> crashes = CrashReport.find(Collections.singletonList(pack), 1);
        Path log = root.resolve("logs/latest.log");
        if (crashes.isEmpty() || (Files.exists(log) && Files.getLastModifiedTime(log).toMillis()
            > Files.getLastModifiedTime(crashes.get(0).file).toMillis() + SAME_START)) {
            return;
        }

        CrashReport crash = crashes.get(0);
        String title = GetText.tr("It Crashed The Last Time");
        Finding finding;
        switch (crash.cause) {
            case OUT_OF_MEMORY:
                finding = add(Kind.PROBLEM, title, GetText.tr("Minecraft ran out of memory."));
                int more = getMemory() + MORE_MEMORY;
                if (pack instanceof Instance && more <= OS.getSafeMaximumRam()) {
                    // #. {0} is an amount of memory in MB
                    finding.fix(GetText.tr("Give It {0} MB", more), progress -> setMemory(more));
                }
                break;
            case WRONG_JAVA:
                finding = add(Kind.PROBLEM, title, GetText.tr("Minecraft or a mod needs a newer Java."));
                if (pack instanceof Instance && ((Instance) pack).hasDisabledJavaRuntime()) {
                    finding.fix(GetText.tr("Use Minecraft's Java"), progress -> {
                        ((Instance) pack).launcher.useJavaProvidedByMinecraft = true;
                        pack.save();
                    });
                }
                break;
            case GRAPHICS:
                finding = add(Kind.PROBLEM, title, GetText.tr("The graphics card's driver had a problem. Update the driver. If that doesn't help, disable mods that change how the game looks."));
                break;
            case MODS_DONT_FIT:
                finding = add(Kind.PROBLEM, title, GetText.tr("Some mods don't fit together, or one is missing. The mod loader says:")
                    + "\n" + String.join("\n", crash.details));
                break;
            case MOD:
                finding = add(Kind.PROBLEM, title,
                    // #. {0} is the name of a mod, or several
                    GetText.tr("Probably because of {0}. Look for an update, or disable it and try again. This is a guess, so it can be wrong.",
                        String.join(", ", crash.suspects)));
                addSuspects(finding, crash.suspects);
                break;
            default:
                finding = add(Kind.PROBLEM, title, GetText.tr("The report doesn't say which mod caused it. If you added or updated a mod recently, disable it and try again."));
        }
        finding.open(GetText.tr("Open Report"), window -> OS.openFile(crash.file));
    }

    private void addSuspects(Finding finding, List<String> names) {
        Map<Path, JarMod> suspects = new HashMap<>();
        mods.getInstalled().forEach((file, inFile) -> inFile.stream()
            .filter(mod -> !mod.nested && names.contains(mod.name)).findFirst()
            .ifPresent(mod -> suspects.put(file, mod)));

        List<DisableableMod> updatable = suspects.keySet().stream().map(file -> ModScanner.getMod(pack, file))
            .filter(mod -> mod != null && ModUpdates.canUpdate(mod)).collect(Collectors.toList());
        if (!updatable.isEmpty()) {
            finding.open(GetText.tr("Check For Updates"),
                window -> ModUpdatesDialog.check(window, Collections.singletonMap(pack, updatable)));
        }
        // the likeliest one only, or somebody would disable all of them at once
        names.stream().map(name -> suspects.entrySet().stream().filter(entry -> entry.getValue().name.equals(name))
            .findFirst().orElse(null)).filter(entry -> entry != null).findFirst()
            .ifPresent(suspect -> finding.offer(GetText.tr("Disable {0}", suspect.getValue().name),
                progress -> disable(suspect.getKey())));
    }

    private void findMalware() {
        List<ModScanner.Result> dangerous = ModScanner.scan(pack).stream().filter(ModScanner.Result::isDangerous)
            .collect(Collectors.toList());
        for (ModScanner.Result result : dangerous) {
            add(Kind.PROBLEM, GetText.tr("{0} Is Dangerous", result.name),
                GetText.tr("It does things that no mod needs, like those that steal accounts."))
                    .fix(GetText.tr("Disable"), progress -> disable(result.file));
        }
    }

    private void findBrokenFiles() throws IOException {
        List<Path> files = new ArrayList<>(mods.getInstalled().keySet());
        files.addAll(list(root.resolve("resourcepacks"), "*.zip"));
        files.addAll(list(root.resolve("shaderpacks"), "*.zip"));

        for (Path file : files) {
            if (isArchive(file)) {
                continue;
            }
            Finding finding = add(Kind.PROBLEM, GetText.tr("{0} Is Broken", file.getFileName().toString()),
                GetText.tr("The file can't be opened. It was probably not downloaded completely."));
            DisableableMod mod = ModScanner.getMod(pack, file);
            if (mod != null && mod.isFromModrinth()) {
                finding.fix(GetText.tr("Download Again"), progress -> {
                    pack.addFileFromModrinth(mod.modrinthProject, mod.modrinthVersion, null, mod.type,
                        ModrinthDownloadMetadata.Reason.UPDATE, progress);
                    if (!isArchive(file) && Files.exists(file)) {
                        throw new IOException(GetText.tr("The file is still broken. Try again later or disable it."));
                    }
                });
                finding.offer(GetText.tr("Disable"), progress -> disable(file));
            } else {
                finding.fix(GetText.tr("Disable"), progress -> disable(file));
            }
        }
    }

    private static boolean isArchive(Path file) {
        try (ZipFile zip = ZipFile.builder().setFile(file.toFile()).setIgnoreLocalFileHeader(true).get()) {
            return zip.getEntries().hasMoreElements();
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private void findModProblems() {
        LoaderVersion loader = pack.getLoaderVersion();
        if (loader == null || loader.isPaper() || loader.isPurpur()) {
            return;
        }

        List<String> known = new ArrayList<>();
        for (UpdateSolver.Problem problem : mods.getProblems()) {
            String text = ModUpdates.describe(problem);
            // several mods in a file can say the same
            if (known.contains(text)) {
                continue;
            }
            known.add(text);

            Finding finding = add(Kind.PROBLEM, problem.other == null
                // #. {0} is the name of a mod
                ? GetText.tr("{0} Is Missing", problem.rule.id)
                : GetText.tr("{0} And {1} Don't Fit Together", problem.mod.name, problem.other.name), text + ".");
            finding.fix(problem.other == null ? GetText.tr("Add It") : GetText.tr("Find A Version That Fits"),
                progress -> mods.solve(problem, problem.other == null
                    ? GetText.tr("Modrinth has no version of {0} for this pack.", problem.rule.id)
                    : GetText.tr("Modrinth has no version that fits. Disable {0} or change the version of Minecraft or the loader.",
                        problem.mod.name),
                    progress));
            Path file = mods.getFile(problem.mod);
            if (file != null) {
                finding.offer(GetText.tr("Disable {0}", problem.mod.name), progress -> disable(file));
            }
        }
    }

    private void findOtherLoaders() {
        LoaderVersion loader = pack.getLoaderVersion();
        if (loader == null || loader.isPaper() || loader.isPurpur()
            || pack.isForgeLikeAndHasInstalledSinytraConnector()) {
            return;
        }

        mods.getInstalled().forEach((file, inFile) -> {
            JarMod mod = inFile.stream().filter(some -> !some.nested).findFirst().orElse(null);
            if (mod != null && !JarMod.isFor(file, loader)) {
                add(Kind.HINT, GetText.tr("{0} Is For Another Loader", mod.name),
                    // #. {0} is a loader, like Fabric
                    GetText.tr("It does nothing here, because this pack uses {0}.", loader.type))
                        .offer(GetText.tr("Disable"), progress -> disable(file));
            }
        });
    }

    /**
     * Fabric takes the newest file then, Forge doesn't start at all
     */
    private void findTwice() {
        if (pack.getLoaderVersion() == null) {
            return;
        }
        Map<String, List<Path>> byId = new HashMap<>();
        Map<Path, JarMod> main = new HashMap<>();
        mods.getInstalled().forEach((file, inFile) -> inFile.stream().filter(mod -> !mod.nested).findFirst()
            .ifPresent(mod -> {
                main.put(file, mod);
                byId.computeIfAbsent(mod.id, id -> new ArrayList<>()).add(file);
            }));

        byId.values().stream().filter(files -> files.size() > 1).forEach(files -> {
            // a newer one for another loader is worse than an old one for this
            files.sort(Comparator.comparing((Path file) -> !JarMod.isFor(file, pack.getLoaderVersion()))
                .thenComparing((a, b) -> VersionRange.compareMaven(main.get(b).version, main.get(a).version)));
            List<Path> old = files.subList(1, files.size());
            add(Kind.PROBLEM, GetText.tr("{0} Is There Twice", main.get(files.get(0)).name),
                files.stream().map(file -> file.getFileName().toString()).collect(Collectors.joining("\n")))
                    // #. {0} is the name of a file
                    .fix(GetText.tr("Keep {0}", files.get(0).getFileName().toString()), progress -> {
                        for (Path file : old) {
                            disable(file);
                        }
                    });
        });
    }

    private void findBrokenSettings() throws IOException {
        List<Path> folders = new ArrayList<>(Arrays.asList(root.resolve("config"), root.resolve("defaultconfigs")));
        getWorlds().forEach(world -> folders.add(world.resolve("serverconfig")));

        List<Path> broken = new ArrayList<>();
        for (Path folder : folders) {
            if (Files.isDirectory(folder)) {
                try (Stream<Path> files = Files.walk(folder)) {
                    for (Path file : files.filter(Files::isRegularFile).collect(Collectors.toList())) {
                        if (ConfigFile.isBroken(file)) {
                            broken.add(file);
                        }
                    }
                }
            }
        }

        for (Path file : broken) {
            add(Kind.PROBLEM, GetText.tr("{0} Can't Be Read", file.getFileName().toString()),
                GetText.tr("This file with a mod's settings is empty, cut off or has a mistake in it. After a reset, the mod makes a new one with its normal settings. The old file stays beside it.")
                    + "\n" + root.relativize(file))
                        .fix(GetText.tr("Reset It"), progress -> setAside(file))
                        .open(GetText.tr("Open"), window -> OS.openFile(file));
        }
    }

    private void findBrokenWorlds() {
        for (Path world : getWorlds()) {
            Path level = world.resolve("level.dat");
            Path old = world.resolve("level.dat_old");
            if (LevelDat.isReadable(level)) {
                continue;
            }

            String title = GetText.tr("The World {0} Is Damaged", world.getFileName().toString());
            if (LevelDat.isReadable(old)) {
                add(Kind.PROBLEM, title,
                    GetText.tr("Its main file can't be read, but Minecraft kept the one from the save before."))
                        .fix(GetText.tr("Restore It"), progress -> {
                            if (Files.exists(level)) {
                                setAside(level);
                            }
                            Files.copy(old, level);
                        });
            } else {
                add(Kind.PROBLEM, title, GetText.tr("Its main file can't be read. If you have a backup, restore that."));
            }
        }
    }

    private List<Path> getWorlds() {
        // a server has its worlds beside its own files
        Path folder = pack instanceof Instance ? root.resolve("saves") : root;
        return list(folder, "*").stream()
            .filter(world -> Files.exists(world.resolve("level.dat")) || Files.exists(world.resolve("level.dat_old")))
            .collect(Collectors.toList());
    }

    private void findMemory() {
        if (!(pack instanceof Instance)) {
            return;
        }

        int memory = getMemory();
        int safe = OS.getSafeMaximumRam();
        int all = OS.getMaximumRam();
        if (memory > all * 0.85) {
            add(Kind.PROBLEM, GetText.tr("Too Much Memory"),
                // #. {0} and {1} are amounts of memory in MB
                GetText.tr("Minecraft may use {0} MB, but the computer only has {1} MB and needs some for itself.", memory, all))
                    .fix(GetText.tr("Give It {0} MB", safe), progress -> setMemory(safe));
        } else if (mods.getInstalled().size() >= MANY_MODS && memory < MEMORY_FOR_MANY_MODS
            && safe >= MEMORY_FOR_MANY_MODS) {
            add(Kind.HINT, GetText.tr("Little Memory"),
                // #. {0} is a number of mods, {1} is an amount of memory in MB
                GetText.tr("{0} mods with {1} MB of memory can make the game stutter or crash.",
                    mods.getInstalled().size(), memory))
                        .fix(GetText.tr("Give It {0} MB", MEMORY_FOR_MANY_MODS),
                            progress -> setMemory(MEMORY_FOR_MANY_MODS));
        }
    }

    private int getMemory() {
        return Optional.ofNullable(pack instanceof Instance ? ((Instance) pack).launcher.maximumMemory : null)
            .orElse(App.settings.maximumMemory);
    }

    private void setMemory(int megabytes) {
        ((Instance) pack).launcher.maximumMemory = megabytes;
        pack.save();
    }

    private void findLittleSpace() throws IOException {
        if (Files.getFileStore(root).getUsableSpace() < LITTLE_SPACE) {
            add(Kind.PROBLEM, GetText.tr("The Disk Is Almost Full"),
                GetText.tr("Minecraft can lose worlds and settings if it can't save them. The Tools page has a few things that make space."));
        }
    }

    private void findKeys() throws IOException {
        int clashes = pack instanceof Instance ? KeyBinds.read(root).getClashes().size() : 0;
        if (clashes > 0) {
            add(Kind.HINT, GetText.tr("Some Keys Are Used Twice"),
                GetText.trn("{0} key does more than one thing, so a mod may not react to it.",
                    "{0} keys do more than one thing, so a mod may not react to them.",
                    Language.getPlural(clashes), clashes))
                        .open(GetText.tr("Change Keys"), window -> KeyBindsDialog.show(window, (Instance) pack));
        }
    }

    /**
     * Reads the keys with the names the mods have for them
     */
    public static KeyBinds readKeys(Instance instance) throws IOException {
        KeyBinds keys = KeyBinds.read(instance.getRoot());
        keys.addNames(instance.getMinecraftJarLibraryPath(), "Minecraft");
        new ModFix(instance).getInstalled().forEach((file, inFile) -> keys.addNames(file, inFile.stream()
            .filter(mod -> !mod.nested).map(mod -> mod.name).findFirst().orElse(file.getFileName().toString())));
        return keys;
    }

    private void disable(Path file) throws IOException {
        // two findings can be about the same file
        if (Files.exists(file) && !ModScanner.disable(pack, file)) {
            throw new IOException(GetText.tr("Couldn't move {0}. Is the game still running?",
                file.getFileName().toString()));
        }
    }

    static void setAside(Path file) throws IOException {
        Files.move(file, file.resolveSibling(file.getFileName() + BROKEN), StandardCopyOption.REPLACE_EXISTING);
    }

    private static List<Path> list(Path folder, String pattern) {
        List<Path> files = new ArrayList<>();
        if (Files.isDirectory(folder)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder, pattern)) {
                stream.forEach(files::add);
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't list " + folder, e);
            }
        }
        Collections.sort(files);
        return files;
    }

    /**
     * Does what a button says, and writes it down
     *
     * @return what didn't work, for the user
     */
    public static List<String> run(ModManagement pack, Collection<Finding.Action> actions,
        ProgressDialog<Void> progress) {
        List<String> failed = new ArrayList<>();
        for (Finding.Action action : actions) {
            try {
                action.fix.run(progress);
                ActivityLog.PACK_CHECKS.write(pack.getName() + ": " + action.name);
            } catch (IOException | RuntimeException e) {
                LogManager.logStackTrace("A fix of the pack check didn't work", e);
                failed.add(e.getMessage() == null ? action.name : e.getMessage());
            }
        }
        return failed;
    }
}
