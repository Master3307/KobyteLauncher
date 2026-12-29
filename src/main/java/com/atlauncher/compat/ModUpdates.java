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
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.ModManagement;
import com.atlauncher.data.Server;
import com.atlauncher.data.Type;
import com.atlauncher.data.minecraft.loaders.LoaderVersion;
import com.atlauncher.data.modrinth.ModrinthChannel;
import com.atlauncher.data.modrinth.ModrinthDependency;
import com.atlauncher.data.modrinth.ModrinthDependencyType;
import com.atlauncher.data.modrinth.ModrinthDownloadMetadata;
import com.atlauncher.data.modrinth.ModrinthFile;
import com.atlauncher.data.modrinth.ModrinthProject;
import com.atlauncher.data.modrinth.ModrinthVersion;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.ActivityLog;
import com.atlauncher.managers.LogManager;
import com.atlauncher.network.Download;
import com.atlauncher.utils.FileUtils;
import com.atlauncher.utils.Hashing;
import com.atlauncher.utils.ModrinthApi;
import com.google.common.base.Suppliers;

/**
 * The updates for the mods of one instance or server that work together.
 *
 * Only finds updates on Modrinth. Mods from elsewhere still count when checking what fits.
 */
public final class ModUpdates {
    /**
     * What the files on Modrinth contain, by their version. Many instances have the same mods, and people check more
     * than one version of Minecraft.
     */
    private static final Map<String, List<JarMod>> READ = new ConcurrentHashMap<>();

    /**
     * What the mods have to work with
     */
    static final class Target {
        final String minecraft;
        final LoaderVersion loader;
        final boolean isServer;
        /**
         * What Modrinth didn't answer, for example without internet. What is found is not complete then.
         */
        final Set<String> unloaded = ConcurrentHashMap.newKeySet();

        Target(String minecraft, LoaderVersion loader, boolean isServer) {
            this.minecraft = minecraft;
            this.loader = loader;
            this.isServer = isServer;
        }

        Target(ModManagement instanceOrServer) {
            this(instanceOrServer.getMinecraftVersion(), instanceOrServer.getLoaderVersion(),
                instanceOrServer instanceof Server);
        }
    }

    /**
     * How many newer versions of a mod are tried before it stays as it is
     */
    private static final int MAX_TRIES = 5;

    public final ModManagement instanceOrServer;
    private final UpdateSolver solver;

    /**
     * A mod with an update on Modrinth
     */
    public static final class Update extends UpdateSolver.Row {
        public final ModrinthProject project;
        /**
         * Null if the mod is new
         */
        @Nullable
        public final String installedVersion;
        private final Versions versions;

        private Update(ModrinthProject project, @Nullable String installedVersion, List<JarMod> installed,
            Versions versions, List<Supplier<List<JarMod>>> contents, boolean canBeLeftOut) {
            super(project.title, installed, contents, canBeLeftOut);
            this.project = project;
            this.installedVersion = installedVersion;
            this.versions = versions;
        }

        /**
         * The version to update to, null if none fits
         */
        @Nullable
        public ModrinthVersion getVersion() {
            return isUpdated() ? versions.get(getChosen()) : null;
        }

        public ModrinthVersion getNewest() {
            return versions.get(0);
        }

        /**
         * For the log, so it's not translated
         */
        @Override
        public String toString() {
            String newest = heldBackBy == null ? "" : ", newest " + getNewest().versionNumber + " left out: "
                + describe(heldBackBy);
            return name + " " + (installedVersion == null ? "(new)" : installedVersion) + " -> "
                + (getVersion() == null ? "stays" : getVersion().versionNumber) + newest;
        }
    }

    /**
     * The versions a mod could be updated to, the newest first. Asks Modrinth for the older ones only if the newest
     * doesn't fit, because it answers just 300 questions a minute.
     */
    private static final class Versions {
        private final ModrinthVersion newest;
        private final com.google.common.base.Supplier<List<ModrinthVersion>> older;

        private Versions(ModrinthVersion newest, com.google.common.base.Supplier<List<ModrinthVersion>> older) {
            this.newest = newest;
            this.older = Suppliers.memoize(older);
        }

        /**
         * @return null if there aren't that many
         */
        @Nullable
        private ModrinthVersion get(int index) {
            return index == 0 ? newest : index <= older.get().size() ? older.get().get(index - 1) : null;
        }
    }

    private ModUpdates(ModManagement instanceOrServer, UpdateSolver solver) {
        this.instanceOrServer = instanceOrServer;
        this.solver = solver;
    }

    /**
     * Looks for updates and works out which ones fit. Takes a while, so not on Swing's thread.
     *
     * @param wanted the mods to update
     */
    public static ModUpdates find(ModManagement instanceOrServer, Collection<DisableableMod> wanted) {
        LoaderVersion loader = instanceOrServer.getLoaderVersion();
        Map<String, DisableableMod> byFile = new HashMap<>();
        wanted.stream().filter(ModUpdates::canUpdate).forEach(mod -> byFile.put(mod.file, mod));

        Map<Path, String> hashes = new HashMap<>();
        List<Path> files = getFiles(instanceOrServer);
        if (loader != null) {
            files.stream().filter(file -> byFile.containsKey(file.getFileName().toString()))
                .forEach(file -> hashes.put(file, Hashing.sha1(file).toString()));
        }
        Map<String, ModrinthVersion> latest = hashes.isEmpty() ? new HashMap<>()
            : ModrinthApi.getLatestVersions(hashes.values(), instanceOrServer.getMinecraftVersion(), loader);

        Target target = new Target(instanceOrServer);
        List<UpdateSolver.Row> rows = new ArrayList<>();
        for (Path file : files) {
            List<JarMod> installed = read(target, file);
            DisableableMod mod = byFile.get(file.getFileName().toString());
            ModrinthVersion newest = latest.get(hashes.get(file));
            Versions versions = newest == null || newest.id.equals(mod.modrinthVersion.id) ? null
                : getVersions(target, mod, newest);

            rows.add(versions == null
                ? new UpdateSolver.Row(file.getFileName().toString(), installed, new ArrayList<>())
                : new Update(mod.modrinthProject, mod.modrinthVersion.versionNumber, installed, versions,
                    download(target, versions, null, null), false));
        }

        UpdateSolver solver = new UpdateSolver(getBuiltIn(target), rows);
        readTogether(solver, rows, () -> {
        });
        solver.solve((row, id) -> findMissing(target, row, id));
        return new ModUpdates(instanceOrServer, solver);
    }

    /**
     * Finds the versions of all mods for another version of Minecraft or the loader. A mod without one stays if its
     * file allows the new versions, otherwise it is left out.
     *
     * @param byName   the projects of files that Modrinth doesn't know, by their hash, see
     *                 {@link VersionChange#findByName}
     * @param latest   the newest version on Modrinth for the target, by the hash of the installed file
     * @param projects by their IDs
     * @param progress is called after each mod that was read
     */
    static ModUpdates findFor(ModManagement instanceOrServer, Target target, Map<Path, String> hashes,
        Map<String, ModrinthVersion> installedVersions, Map<String, ModrinthProject> byName,
        Map<String, ModrinthVersion> latest,
        Map<String, ModrinthProject> projects, Runnable progress) {
        List<UpdateSolver.Row> rows = new ArrayList<>();
        hashes.forEach((file, hash) -> {
            String name = file.getFileName().toString();
            List<JarMod> installed = read(target, file);
            ModrinthVersion version = installedVersions.get(hash);
            ModrinthVersion newest = latest.get(hash);
            boolean isByName = version == null && byName.containsKey(hash);
            ModrinthProject project = isByName ? byName.get(hash)
                : version == null ? null : projects.get(version.projectId);

            Versions versions = isByName ? toVersions(getNewer(target, project.id, null))
                : project == null || newest == null ? null
                : isUpdate(newest, null)
                    ? new Versions(newest, () -> getNewer(target, project.id, null).stream()
                        .filter(other -> !other.id.equals(newest.id)).collect(Collectors.toList()))
                    : toVersions(getNewer(target, project.id, null));

            UpdateSolver.Row row = versions == null
                ? new UpdateSolver.Row(project == null ? getName(installed, name) : project.title, installed,
                    new ArrayList<>(), true)
                : isByName ? new Update(project, installed.get(0).version, installed, versions,
                    onlySameMod(installed, download(target, versions, null, null)), true)
                : new Update(project, version.versionNumber, installed, versions,
                    download(target, versions, version.id, installed), true);
            row.isByName = isByName;
            row.file = file;
            rows.add(row);
        });

        UpdateSolver solver = new UpdateSolver(getBuiltIn(new Target(instanceOrServer)), getBuiltIn(target), rows);
        readTogether(solver, rows, progress);
        solver.solve((row, id) -> findMissing(target, row, id));
        return new ModUpdates(instanceOrServer, solver);
    }

    /**
     * If the installed mods work with this version of the loader as they are
     */
    static boolean fits(ModManagement instanceOrServer, Target target, Collection<Path> files) {
        List<UpdateSolver.Row> rows = files.stream()
            .map(file -> new UpdateSolver.Row(file.toString(), read(target, file), new ArrayList<>()))
            .collect(Collectors.toList());
        return new UpdateSolver(getBuiltIn(new Target(instanceOrServer)), getBuiltIn(target), rows)
            .getProblems(new HashSet<>()).isEmpty();
    }

    private static String getName(List<JarMod> installed, String file) {
        return installed.stream().filter(mod -> !mod.nested).map(mod -> mod.name).findFirst().orElse(file);
    }

    /**
     * The mods that these can't work without
     */
    Set<UpdateSolver.Row> getNeeded(Collection<? extends UpdateSolver.Row> rows) {
        return solver.getNeeded(rows);
    }

    List<UpdateSolver.Row> getRows() {
        return solver.getRows();
    }

    /**
     * If updates for this mod can be found and checked here
     */
    public static boolean canUpdate(DisableableMod mod) {
        return mod.isFromModrinth() && !mod.isDisabled() && mod.type == Type.mods;
    }

    /**
     * @return also those whose update doesn't fit, see {@link Update#getVersion()}
     */
    public List<Update> getUpdates() {
        return solver.getRows().stream().filter(row -> row instanceof Update).map(row -> (Update) row)
            .sorted(Comparator.comparing((Update update) -> update.name, String.CASE_INSENSITIVE_ORDER))
            .collect(Collectors.toList());
    }

    /**
     * What would no longer work if only these updates were installed
     */
    public List<UpdateSolver.Problem> getProblems(Set<UpdateSolver.Row> selected) {
        return solver.getProblems(selected);
    }

    /**
     * Downloads and installs these updates
     */
    public void install(Collection<Update> updates, ProgressDialog<Void> dialog) {
        ActivityLog.MOD_UPDATES.write("Updated mods in " + instanceOrServer.getName(),
            updates.stream().map(Update::toString).collect(Collectors.toList()));
        for (Update update : updates) {
            instanceOrServer.addFileFromModrinth(update.project, update.getVersion(), null, Type.mods,
                update.installedVersion == null ? ModrinthDownloadMetadata.Reason.DEPENDENCY
                    : ModrinthDownloadMetadata.Reason.UPDATE,
                dialog);
            dialog.doneTask();
        }
    }

    /**
     * The mods as the loader finds them, because people also put files there by hand
     */
    public static List<Path> getFiles(ModManagement instanceOrServer) {
        List<Path> files = new ArrayList<>();
        Path folder = instanceOrServer.getRoot().resolve("mods");

        for (Path directory : new Path[] { folder, folder.resolve(instanceOrServer.getMinecraftVersion()) }) {
            if (Files.isDirectory(directory)) {
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, "*.jar")) {
                    stream.forEach(files::add);
                } catch (IOException e) {
                    LogManager.logStackTrace(e);
                }
            }
        }

        return files;
    }

    static List<JarMod> read(Target target, Path file) {
        return JarMod.read(file, target.loader, target.isServer);
    }

    static List<JarMod> getBuiltIn(Target target) {
        List<JarMod> builtIn = new ArrayList<>();
        builtIn.add(new JarMod("minecraft", target.minecraft, "Minecraft", false));

        LoaderVersion loader = target.loader;
        if (loader != null) {
            String id = loader.isFabric() || loader.isLegacyFabric() ? "fabricloader"
                : loader.isQuilt() ? "quilt_loader" : loader.isNeoForge() ? "neoforge" : "forge";
            builtIn.add(new JarMod(id, loader.version, loader.type, false));

            // exceptions in the loaders themselves, see VersionSupportMatrix in them
            if (loader.isNeoForge() && target.minecraft.equals("1.21.1")) {
                builtIn.add(new JarMod("minecraft", "1.21", "Minecraft", false));
                builtIn.add(new JarMod(id, "21.0.166", loader.type, false));
            } else if (loader.isForge() && target.minecraft.equals("1.19.2")) {
                builtIn.add(new JarMod("minecraft", "1.19.1", "Minecraft", false));
                builtIn.add(new JarMod(id, "42.0.9", loader.type, false));
            }
        }

        return builtIn;
    }

    /**
     * @param newest what Modrinth has as the newest version for this file
     * @return null if there is no update
     */
    @Nullable
    private static Versions getVersions(Target target, DisableableMod mod, ModrinthVersion newest) {
        String projectId = mod.modrinthProject.id;
        if (isUpdate(newest, mod.modrinthVersion)) {
            return new Versions(newest, () -> getNewer(target, projectId, mod.modrinthVersion).stream()
                .filter(version -> date(version).isBefore(date(newest))).collect(Collectors.toList()));
        }

        // it's a beta, but there can be a release before it
        return date(newest).isAfter(date(mod.modrinthVersion))
            ? toVersions(getNewer(target, projectId, mod.modrinthVersion)) : null;
    }

    @Nullable
    private static Versions toVersions(List<ModrinthVersion> versions) {
        return versions.isEmpty() ? null
            : new Versions(versions.get(0), () -> versions.subList(1, versions.size()));
    }

    /**
     * Leaves out betas, except for those who already use one
     */
    private static boolean isUpdate(ModrinthVersion version, @Nullable ModrinthVersion installed) {
        ModrinthChannel channel = installed == null || installed.versionType == null ? ModrinthChannel.RELEASE
            : installed.versionType;
        return (version.versionType == null || version.versionType.compareTo(channel) <= 0)
            && (installed == null || date(version).isAfter(date(installed)));
    }

    /**
     * The versions after this one, the newest first
     */
    private static List<ModrinthVersion> getNewer(Target target, String projectId,
        @Nullable ModrinthVersion installed) {
        List<ModrinthVersion> versions = ModrinthApi.getVersions(projectId, target.minecraft,
            target.loader, false);
        if (versions == null) {
            target.unloaded.add(projectId);
            return new ArrayList<>();
        }

        List<ModrinthVersion> newer = sort(versions.stream().filter(version -> isUpdate(version, installed)));
        // some new mods only have betas so far
        return newer.isEmpty() && installed == null ? sort(versions.stream()) : newer;
    }

    private static List<ModrinthVersion> sort(Stream<ModrinthVersion> versions) {
        return versions.sorted(Comparator.comparing(ModUpdates::date).reversed()).limit(MAX_TRIES)
            .collect(Collectors.toList());
    }

    static OffsetDateTime date(ModrinthVersion version) {
        return OffsetDateTime.parse(version.datePublished);
    }

    /**
     * Reads the versions that are most likely needed at the same time. The solver would read one after the other, which
     * takes minutes if many mods need a newer loader.
     */
    private static void readTogether(UpdateSolver solver, List<UpdateSolver.Row> rows, Runnable progress) {
        ExecutorService executor = Executors.newFixedThreadPool(Math.max(1, App.settings.concurrentConnections));
        rows.stream().filter(row -> row instanceof Update).forEach(row -> executor.execute(() -> {
            solver.readAhead(row);
            progress.run();
        }));
        executor.shutdown();
        try {
            // whatever isn't there by then is read by the solver
            executor.awaitTermination(5, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static List<Supplier<List<JarMod>>> download(Target target, Versions versions,
        @Nullable String installedVersion, @Nullable List<JarMod> installed) {
        return IntStream.range(0, MAX_TRIES).mapToObj(index -> (Supplier<List<JarMod>>) () -> {
            ModrinthVersion version = versions.get(index);
            if (version == null) {
                return null;
            }
            if (version.id.equals(installedVersion)) {
                return installed;
            }

            String key = version.id + target.loader.type + target.isServer;
            List<JarMod> contents = READ.get(key);
            if (contents == null) {
                contents = readRemote(target, version);
                if (contents != null) {
                    READ.put(key, contents);
                }
            }
            return contents;
        }).collect(Collectors.toList());
    }

    /**
     * Leaves out files that don't contain the installed mod, because a project can have the same name by chance
     */
    static List<Supplier<List<JarMod>>> onlySameMod(List<JarMod> installed, List<Supplier<List<JarMod>>> files) {
        Set<String> ids = installed.stream().filter(mod -> !mod.nested).map(mod -> mod.id)
            .collect(Collectors.toSet());
        return files.stream().map(file -> (Supplier<List<JarMod>>) () -> {
            List<JarMod> contents = file.get();
            return contents != null && contents.stream().anyMatch(mod -> !mod.nested && ids.contains(mod.id))
                ? contents : null;
        }).collect(Collectors.toList());
    }

    /**
     * Reads what a file on Modrinth contains, null if that fails
     */
    @Nullable
    static List<JarMod> readRemote(Target target, ModrinthVersion version) {
        ModrinthFile file = version.getPrimaryFile();
        if (file.size != null) {
            try (RemoteFile remote = new RemoteFile(file.url, file.size)) {
                return JarMod.read(remote, target.loader, target.isServer);
            } catch (IOException | RuntimeException e) {
                LogManager.debug("Couldn't read only a part of " + file.filename + ": " + e);
            }
        }

        try {
            // where installing it looks first, so nothing is downloaded twice
            Path path = FileUtils.resolveInside(FileSystem.DOWNLOADS, file.filename);
            Download download = Download.build().setUrl(file.url).downloadTo(path).hash(file.hashes.get("sha512"))
                .size(file.size == null ? 0 : file.size);
            if (download.needToDownload()) {
                download.downloadFile();
            }
            return read(target, path);
        } catch (IOException | RuntimeException e) {
            LogManager.logStackTrace("Couldn't download " + file.filename + " to check it", e);
            target.unloaded.add(version.projectId);
            return null;
        }
    }

    /**
     * Looks for a mod that is needed but not installed, among those the update's page on Modrinth names
     */
    @Nullable
    private static UpdateSolver.Row findMissing(Target target, UpdateSolver.Row row, String id) {
        ModrinthVersion version = row instanceof Update ? ((Update) row).getVersion() : null;
        if (version == null || version.dependencies == null) {
            return null;
        }

        for (ModrinthDependency dependency : version.dependencies) {
            if (dependency.dependencyType != ModrinthDependencyType.REQUIRED || dependency.projectId == null) {
                continue;
            }

            Versions versions = toVersions(getNewer(target, dependency.projectId, null));
            ModrinthProject project = versions == null ? null : ModrinthApi.getProject(dependency.projectId);
            if (project != null) {
                Update found = new Update(project, null, new ArrayList<>(), versions,
                    download(target, versions, null, null), false);
                if (found.contains(id)) {
                    return found;
                }
            }
        }

        return null;
    }

    /**
     * A problem in words, for people who never heard of dependencies
     */
    public static String describe(UpdateSolver.Problem problem) {
        String versions = problem.rule.ranges.stream().map(VersionRange::describe)
            .collect(Collectors.joining(GetText.tr(" or ")));

        if (problem.other == null) {
            // #. {0} is a mod, {1} is another mod that it needs
            return GetText.tr("{0} needs {1}, which isn't installed", problem.mod.name, problem.rule.id);
        }
        if (problem.rule.breaks) {
            // #. {0} is a mod, {1} is another mod, {2} is its version
            return GetText.tr("{0} doesn't work with {1} {2}", problem.mod.name, problem.other.name,
                problem.other.version);
        }
        // #. {0} is a mod, {1} is another mod, {2} is the version it needs, like "1.2 or newer"
        return GetText.tr("{0} needs {1} {2}", problem.mod.name, problem.other.name, versions);
    }
}
