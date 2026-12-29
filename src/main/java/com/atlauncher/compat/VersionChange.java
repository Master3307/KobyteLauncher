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
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import org.joda.time.format.ISODateTimeFormat;

import com.atlauncher.FileSystem;
import com.atlauncher.Gsons;
import com.atlauncher.data.BackupMode;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.Instance;
import com.atlauncher.data.Type;
import com.atlauncher.data.installables.Installable;
import com.atlauncher.data.installables.VanillaInstallable;
import com.atlauncher.data.minecraft.VersionManifestVersion;
import com.atlauncher.data.minecraft.VersionManifestVersionType;
import com.atlauncher.data.minecraft.loaders.LoaderVersion;
import com.atlauncher.data.modrinth.ModrinthDownloadMetadata;
import com.atlauncher.data.modrinth.ModrinthProject;
import com.atlauncher.data.modrinth.ModrinthProjectType;
import com.atlauncher.data.modrinth.ModrinthSearchHit;
import com.atlauncher.data.modrinth.ModrinthSearchResult;
import com.atlauncher.data.modrinth.ModrinthVersion;
import com.atlauncher.exceptions.InvalidMinecraftVersion;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.ActivityLog;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.managers.MinecraftManager;
import com.atlauncher.utils.FileUtils;
import com.atlauncher.utils.Hashing;
import com.atlauncher.utils.LevelDat;
import com.atlauncher.utils.ModrinthApi;
import com.google.common.collect.Lists;

/**
 * Brings an instance to another version of Minecraft or of its loader.
 * <p>
 * First {@link #check} finds out what happens to the mods, packs and worlds, without changing anything. For another
 * version of Minecraft, the change is then made to a copy, so the old instance and its worlds always stay as they are.
 */
public final class VersionChange {
    /**
     * How many missing mods to look for replacements for, since each is a question to Modrinth
     */
    private static final int MOST_SEARCHES = 20;
    /**
     * How many downloads a project needs to be found by its name
     */
    private static final int POPULAR = 10_000;

    public final Instance instance;
    /**
     * The hashes of the mods, and those of the resource packs and shaders
     */
    private final Map<Path, String> mods;
    private final Map<Path, String> packs;
    private final Map<String, ModrinthVersion> installed;
    private final Map<String, ModrinthProject> projects;

    /**
     * What would happen. Nothing is changed yet.
     */
    public static final class Plan {
        public final String minecraft;
        @Nullable
        public final LoaderVersion loader;
        /**
         * Mods with a version that works, which can also be the installed one
         */
        public final List<ModUpdates.Update> fitting = new ArrayList<>();
        /**
         * Mods whose installed file allows the new versions, but nobody says that it works
         */
        public final List<UpdateSolver.Row> uncertain = new ArrayList<>();
        /**
         * Those of the uncertain ones that others need, which work there
         */
        public final Set<UpdateSolver.Row> needed = new HashSet<>();
        /**
         * Mods that don't work there
         */
        public final List<UpdateSolver.Row> missing = new ArrayList<>();
        /**
         * Mods by others with a similar name, like unofficial ports, for the missing ones
         */
        public final Map<UpdateSolver.Row, List<ModrinthSearchHit>> replacements = new HashMap<>();
        /**
         * The new versions of resource packs and shaders, by the installed file
         */
        public final Map<Path, ModrinthVersion> packs = new LinkedHashMap<>();
        /**
         * Worlds from a newer version of Minecraft, which would break
         */
        public final List<Path> tooNewWorlds = new ArrayList<>();
        /**
         * The version that the makers of the modpack offer for this version of Minecraft
         */
        @Nullable
        public ModrinthVersion ownVersion;

        /**
         * How many mods couldn't be checked because Modrinth didn't answer. They may be missing here by mistake.
         */
        public int unloaded;

        private String describe(Instance instance) {
            return instance.launcher.name + " (" + instance.id + ") for Minecraft " + minecraft
                + (loader == null ? "" : " with " + loader.getLoaderType() + " " + loader.version);
        }

        private List<String> getDetails() {
            List<String> details = new ArrayList<>();
            fitting.forEach(update -> details.add("works: " + update));
            uncertain.forEach(row -> details.add("might work: " + row.name));
            missing.forEach(row -> details.add("doesn't work: " + row.name
                + (row.heldBackBy == null ? "" : ", " + ModUpdates.describe(row.heldBackBy))));
            tooNewWorlds.forEach(world -> details.add("world stays behind: " + world.getFileName()));
            if (unloaded > 0) {
                details.add("couldn't be checked: " + unloaded);
            }
            return details;
        }

        private Plan(String minecraft, @Nullable LoaderVersion loader) {
            this.minecraft = minecraft;
            this.loader = loader;
        }
    }

    private VersionChange(Instance instance, Map<Path, String> mods, Map<Path, String> packs,
        Map<String, ModrinthVersion> installed, Map<String, ModrinthProject> projects) {
        this.instance = instance;
        this.mods = mods;
        this.packs = packs;
        this.installed = installed;
        this.projects = projects;
    }

    /**
     * Asks Modrinth which mods and packs these are
     */
    public static VersionChange prepare(Instance instance) {
        Map<Path, String> mods = instance.getLoaderVersion() == null ? new LinkedHashMap<>()
            : hash(ModUpdates.getFiles(instance));
        Map<Path, String> packs = hash(getZips(instance.getRoot().resolve("resourcepacks")));
        packs.putAll(hash(getZips(instance.getRoot().resolve("shaderpacks"))));

        Set<String> hashes = new HashSet<>(mods.values());
        hashes.addAll(packs.values());
        Map<String, ModrinthVersion> installed = hashes.isEmpty() ? null
            : ModrinthApi.getVersionsFromSha1Hashes(hashes.toArray(new String[0]));
        if (installed == null) {
            installed = new HashMap<>();
        }

        String[] ids = installed.values().stream().map(version -> version.projectId).distinct().toArray(String[]::new);
        Map<String, ModrinthProject> projects = ids.length == 0 ? null : ModrinthApi.getProjectsAsMap(ids);
        return new VersionChange(instance, mods, packs, installed, projects == null ? new HashMap<>() : projects);
    }

    private static Map<Path, String> hash(Collection<Path> files) {
        Map<Path, String> hashes = new LinkedHashMap<>();
        files.forEach(file -> hashes.put(file, Hashing.sha1(file).toString()));
        return hashes;
    }

    private static List<Path> getZips(Path folder) {
        List<Path> files = new ArrayList<>();
        if (Files.isDirectory(folder)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder, "*.zip")) {
                stream.forEach(files::add);
            } catch (IOException e) {
                LogManager.logStackTrace(e);
            }
        }
        return files;
    }

    /**
     * All releases and the present version, the newest first
     */
    public List<VersionManifestVersion> getMinecraftVersions() {
        List<VersionManifestVersion> versions = new ArrayList<>(
            MinecraftManager.getFilteredMinecraftVersions(VersionManifestVersionType.RELEASE));
        if (versions.stream().noneMatch(version -> version.id.equals(instance.id))) {
            try {
                versions.add(0, MinecraftManager.getMinecraftVersion(instance.id));
            } catch (InvalidMinecraftVersion e) {
                LogManager.logStackTrace(e);
            }
        }
        return versions;
    }

    /**
     * How many of the mods Modrinth knows, see {@link #countModsFor}
     */
    public int countMods() {
        return (int) getProjects().count();
    }

    /**
     * How many mods have a version for this version of Minecraft. Only {@link #check} knows if they fit together.
     */
    public int countModsFor(String minecraft) {
        return (int) getProjects()
            .filter(project -> project.gameVersions != null && project.gameVersions.contains(minecraft)).count();
    }

    private Stream<ModrinthProject> getProjects() {
        return mods.values().stream().map(installed::get).filter(Objects::nonNull)
            .map(version -> projects.get(version.projectId)).filter(Objects::nonNull).distinct();
    }

    /**
     * Finds out what would happen to everything in the instance.
     *
     * @param progress is called with the number of mods that were read so far
     */
    public Plan check(String minecraft, @Nullable LoaderVersion loader, IntConsumer progress) {
        Plan plan = new Plan(minecraft, loader);
        boolean isNewMinecraft = !minecraft.equals(instance.id);

        if (loader != null && !mods.isEmpty()) {
            checkMods(plan, new ModUpdates.Target(minecraft, loader, false), isNewMinecraft, progress);
        }

        if (isNewMinecraft) {
            checkPacks(plan, "resourcepacks", "minecraft");
            checkPacks(plan, "shaderpacks", "iris", "optifine", "canvas");
            checkWorlds(plan);

            ModrinthProject pack = instance.launcher.modrinthProject;
            List<ModrinthVersion> own = pack == null ? null : ModrinthApi.getVersions(pack.id, minecraft, null, false);
            if (own != null && !own.isEmpty()) {
                plan.ownVersion = own.get(0);
            }
        }

        ActivityLog.VERSION_CHANGES.write("Checked " + plan.describe(instance), plan.getDetails());
        return plan;
    }

    private void checkMods(Plan plan, ModUpdates.Target target, boolean isNewMinecraft,
        IntConsumer progress) {
        // with only another loader, the mods can stay as they are if they all fit
        if (!isNewMinecraft && ModUpdates.fits(instance, target, mods.keySet())) {
            return;
        }

        Map<String, ModrinthVersion> latest = ModrinthApi.getLatestVersions(mods.values(), target.minecraft,
            target.loader);
        Map<String, ModrinthProject> foundByName = findByName(target);
        AtomicInteger read = new AtomicInteger();
        ModUpdates found = ModUpdates.findFor(instance, target, mods, installed, foundByName, latest, projects,
            () -> progress.accept(read.incrementAndGet()));

        plan.unloaded = target.unloaded.size();

        for (UpdateSolver.Row row : found.getRows()) {
            if (row.isLeftOut()) {
                plan.missing.add(row);
            } else if (row.isUpdated()) {
                plan.fitting.add((ModUpdates.Update) row);
            } else if (isNewMinecraft && !isListedFor(row, target.minecraft)) {
                plan.uncertain.add(row);
            }
        }

        plan.needed.addAll(found.getNeeded(plan.fitting));
        plan.needed.retainAll(plan.uncertain);

        Comparator<UpdateSolver.Row> byName = Comparator.comparing(row -> row.name, String.CASE_INSENSITIVE_ORDER);
        plan.fitting.sort(byName);
        plan.uncertain.sort(byName);
        plan.missing.sort(byName);
        // over a big step, the uncertain ones hardly ever work either
        boolean isSmallStep = isSmallStep(instance.id, target.minecraft);
        Stream.concat(plan.missing.stream(), plan.uncertain.stream()
            .filter(row -> !isSmallStep && !plan.needed.contains(row))).limit(MOST_SEARCHES).forEach(row -> {
            List<ModrinthSearchHit> hits = findReplacements(row, target);
            if (!hits.isEmpty()) {
                plan.replacements.put(row, hits);
            }
        });
    }

    /**
     * Files from CurseForge often differ from those on Modrinth, so it doesn't know them, mostly in old packs. This
     * finds their projects by the ID and the name of the mod. To not get another mod by chance, or on purpose, the
     * whole name has to be the same, the project has to be a popular one, and {@link ModUpdates#onlySameMod} looks
     * into the file.
     *
     * @return the projects by the hash of the installed file
     */
    private Map<String, ModrinthProject> findByName(ModUpdates.Target target) {
        Map<String, JarMod> unknown = new HashMap<>();
        mods.forEach((file, hash) -> {
            if (!installed.containsKey(hash)) {
                ModUpdates.read(target, file).stream().filter(mod -> !mod.nested).findFirst()
                    .ifPresent(mod -> unknown.put(hash, mod));
            }
        });

        List<String> slugs = unknown.values().stream().flatMap(mod -> getSlugs(mod).stream()).distinct()
            .collect(Collectors.toList());
        Map<String, ModrinthProject> bySlug = new HashMap<>();
        for (List<String> some : Lists.partition(slugs, 100)) {
            Map<String, ModrinthProject> found = ModrinthApi.getProjectsAsMap(some.toArray(new String[0]));
            if (found != null) {
                found.values().forEach(project -> bySlug.put(project.slug, project));
            }
        }

        Map<String, ModrinthProject> byHash = new HashMap<>();
        unknown.forEach((hash, mod) -> getSlugs(mod).stream().map(bySlug::get)
            .filter(project -> project != null && isSame(mod, project)).findFirst()
            .ifPresent(project -> byHash.put(hash, project)));
        return byHash;
    }

    /**
     * What the address of the mod's page on Modrinth probably ends with
     */
    static List<String> getSlugs(JarMod mod) {
        String id = mod.id.toLowerCase(Locale.ENGLISH);
        String name = mod.name.replaceAll("[(\\[].*?[)\\]]", "").replaceAll("['’]", "").trim()
            .replaceAll("[^A-Za-z0-9]+", "-").toLowerCase(Locale.ENGLISH);
        return Stream.of(id, id.replace('_', '-'), name).filter(slug -> slug.matches("[a-z0-9][a-z0-9_-]{2,63}"))
            .distinct().collect(Collectors.toList());
    }

    static boolean isSame(JarMod mod, ModrinthProject project) {
        return project.downloads >= POPULAR && simplify(mod.name).equals(simplify(project.title));
    }

    private boolean isListedFor(UpdateSolver.Row row, String minecraft) {
        ModrinthVersion version = installed.get(mods.get(row.file));
        return version != null && version.gameVersions != null && version.gameVersions.contains(minecraft);
    }

    /**
     * Unofficial ports usually keep the name of the mod, so this finds them by it
     */
    private List<ModrinthSearchHit> findReplacements(UpdateSolver.Row row, ModUpdates.Target target) {
        String name = simplify(row.name);
        if (name.length() < 4) {
            return Collections.emptyList();
        }

        ModrinthVersion own = installed.get(mods.get(row.file));
        ModrinthSearchResult result = ModrinthApi.searchModrinth(Collections.singletonList(target.minecraft),
            row.name.replaceAll("[(\\[].*?[)\\]]", "").trim(), 0, "relevance",
            Collections.singletonList(ModrinthApi.getLoaders(target.minecraft, target.loader)),
            ModrinthProjectType.MOD);
        if (result == null || result.hits == null) {
            return Collections.emptyList();
        }
        return result.hits.stream().filter(hit -> own == null || !hit.projectId.equals(own.projectId))
            .filter(hit -> simplify(hit.title).contains(name)).limit(2).collect(Collectors.toList());
    }

    /**
     * Only the letters and digits of a name, without what is in brackets
     */
    /**
     * If only the last number of the version differs, like 1.21.10 and 1.21.11. Old mods often work then, but hardly
     * ever over a bigger step.
     */
    public static boolean isSmallStep(String from, String to) {
        return from.replaceAll("^(\\d+\\.\\d+).*", "$1").equals(to.replaceAll("^(\\d+\\.\\d+).*", "$1"));
    }

    static String simplify(String name) {
        return name.replaceAll("[(\\[].*?[)\\]]", "").replaceAll("[^\\p{L}\\p{N}]", "").toLowerCase(Locale.ENGLISH);
    }

    private void checkPacks(Plan plan, String folder, String... loaders) {
        Map<Path, String> own = packs.entrySet().stream()
            .filter(entry -> entry.getKey().getParent().getFileName().toString().equals(folder))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        Map<String, ModrinthVersion> latest = ModrinthApi.getLatestVersions(own.values(), plan.minecraft,
            Arrays.asList(loaders));
        own.forEach((file, hash) -> {
            ModrinthVersion version = latest.get(hash);
            ModrinthVersion now = installed.get(hash);
            if (version != null && now != null && !version.id.equals(now.id)
                && projects.containsKey(now.projectId)) {
                plan.packs.put(file, version);
            }
        });
    }

    private void checkWorlds(Plan plan) {
        Path saves = instance.getRoot().resolve("saves");
        if (!Files.isDirectory(saves)) {
            return;
        }
        try (DirectoryStream<Path> worlds = Files.newDirectoryStream(saves)) {
            for (Path world : worlds) {
                if (Files.isRegularFile(world.resolve("level.dat"))
                    && isNewer(LevelDat.getVersion(world), plan.minecraft, instance.id)) {
                    plan.tooNewWorlds.add(world);
                }
            }
        } catch (IOException e) {
            LogManager.logStackTrace(e);
        }
    }

    /**
     * @param version  null or an unknown one counts as the fallback
     * @param fallback the version of the instance, which has opened the world before
     */
    private static boolean isNewer(@Nullable String version, String than, String fallback) {
        try {
            return getTime(than) < (version != null && MinecraftManager.isMinecraftVersion(version)
                ? getTime(version) : getTime(fallback));
        } catch (InvalidMinecraftVersion e) {
            LogManager.logStackTrace(e);
            // the safe answer: the world stays where it is
            return true;
        }
    }

    private static long getTime(String minecraft) throws InvalidMinecraftVersion {
        return ISODateTimeFormat.dateTimeParser()
            .parseDateTime(MinecraftManager.getMinecraftVersion(minecraft).releaseTime).getMillis();
    }

    /**
     * Copies the instance for another version of Minecraft, without the worlds that would break there.
     *
     * @return null if that failed, then nothing is left of the copy
     */
    @Nullable
    public Instance createCopy(Plan plan) {
        String name = getNewName(instance.launcher.name, instance.id, plan.minecraft);
        for (int i = 2; isTaken(name); i++) {
            name = getNewName(instance.launcher.name, instance.id, plan.minecraft) + " " + i;
        }

        if (!InstanceManager.cloneInstance(instance, name, new HashSet<>(plan.tooNewWorlds))) {
            FileUtils.delete(FileSystem.INSTANCES.resolve(toFolder(name)));
            return null;
        }

        Instance copy = InstanceManager.getInstanceByName(name);
        detach(copy, plan.minecraft);
        copy.save();
        return copy;
    }

    /**
     * Prepares changing the instance itself instead of a copy: saves all of its files first. Must not be used if
     * {@link Plan#tooNewWorlds} has any, because they would stay in there and break.
     *
     * @return the instance for {@link #install}, null if the backup failed. Then nothing was changed.
     */
    @Nullable
    public Instance backUpAndDetach(Plan plan) {
        if (!plan.tooNewWorlds.isEmpty() || !instance.createBackup(BackupMode.FULL)) {
            return null;
        }

        // only an object in memory, so that the real one stays right if installing fails early
        Instance changed = Gsons.DEFAULT.fromJson(Gsons.DEFAULT.toJson(instance), Instance.class);
        changed.ROOT = instance.ROOT;
        changed.uuid = instance.getUUID();
        detach(changed, plan.minecraft);
        return changed;
    }

    /**
     * Cuts the connection to the modpack it came from
     */
    static void detach(Instance instance, String minecraft) {
        // its mods are chosen by us from now on. An update of the pack would bring the old ones back.
        instance.launcher.mods.forEach(mod -> mod.userAdded = true);
        instance.launcher.overridePaths = new ArrayList<>();
        instance.launcher.vanillaInstance = true;
        instance.launcher.pack = "Minecraft";
        instance.launcher.packId = null;
        instance.launcher.externalPackId = null;
        instance.launcher.kobytePackId = null;
        instance.launcher.version = minecraft;
        instance.launcher.curseForgeManifest = null;
        instance.launcher.curseForgeProject = null;
        instance.launcher.curseForgeProjectDescription = null;
        instance.launcher.curseForgeFile = null;
        instance.launcher.multiMCManifest = null;
        instance.launcher.modrinthProject = null;
        instance.launcher.modrinthVersion = null;
        instance.launcher.modrinthManifest = null;
        instance.launcher.ftbPackManifest = null;
        instance.launcher.ftbPackVersionManifest = null;
        instance.launcher.technicModpack = null;
        // another version of Minecraft can need another Java, so Minecraft's own choice is right again
        instance.launcher.java = null;
        instance.launcher.javaPath = null;
        instance.launcher.javaRuntimeOverride = null;
    }

    /**
     * "My Pack 1.20.1" becomes "My Pack 1.21.4", and "My Pack" too
     */
    static String getNewName(String name, String from, String to) {
        return name.contains(from) ? name.replace(from, to) : name + " " + to;
    }

    private static String toFolder(String name) {
        return name.replaceAll("[^A-Za-z0-9]", "");
    }

    private static boolean isTaken(String name) {
        return InstanceManager.getInstanceByName(name) != null
            || InstanceManager.getInstanceBySafeName(toFolder(name)) != null
            || Files.exists(FileSystem.INSTANCES.resolve(toFolder(name)));
    }

    /**
     * Installs Minecraft and the loader. Shows its own window, so it has to be called where Swing runs.
     *
     * @return if it worked
     */
    public static boolean install(Instance target, Plan plan) {
        try {
            Installable installable = new VanillaInstallable(MinecraftManager.getMinecraftVersion(plan.minecraft),
                plan.loader, target.launcher.description);
            installable.instance = target;
            installable.instanceName = target.launcher.name;
            installable.isReinstall = true;
            installable.changingLoader = true;
            installable.saveMods = true;
            return installable.startInstall();
        } catch (InvalidMinecraftVersion e) {
            LogManager.logStackTrace(e);
            return false;
        }
    }

    /**
     * Brings the mods, resource packs and shaders to the versions of the plan. Mods that don't work are only disabled.
     *
     * @param target  the instance or its copy, after {@link #install}
     * @param without uncertain mods that the user doesn't want to try
     */
    public void apply(Instance target, Plan plan, Collection<UpdateSolver.Row> without, ProgressDialog<Void> dialog) {
        for (ModUpdates.Update update : plan.fitting) {
            ModrinthVersion now = update.file == null ? null : installed.get(mods.get(update.file));
            if (now == null || !now.id.equals(update.getVersion().id)) {
                replace(target, update.file, update.project, update.getVersion(), Type.mods, dialog);
            }
            dialog.doneTask();
        }

        List<UpdateSolver.Row> disabled = new ArrayList<>(plan.missing);
        disabled.addAll(without);
        disabled.forEach(row -> disable(target, toTarget(target, row.file)));

        plan.packs.forEach((file, version) -> {
            Type type = file.getParent().getFileName().toString().equals("shaderpacks") ? Type.shaderpack
                : Type.resourcepack;
            replace(target, file, projects.get(version.projectId), version, type, dialog);
            renameInOptions(target.getRoot(), file.getFileName().toString(), version.getPrimaryFile().filename);
            dialog.doneTask();
        });
        target.save();
        ActivityLog.VERSION_CHANGES.write("Changed " + plan.describe(instance) + " in " + target.launcher.name,
            disabled.stream().map(row -> "disabled: " + row.name).collect(Collectors.toList()));
    }

    private Path toTarget(Instance target, Path file) {
        return target.getRoot().resolve(instance.getRoot().relativize(file));
    }

    private void replace(Instance target, @Nullable Path file, ModrinthProject project, ModrinthVersion version,
        Type type, ProgressDialog<Void> dialog) {
        target.addFileFromModrinth(project, version, null, type,
            file == null ? ModrinthDownloadMetadata.Reason.DEPENDENCY : ModrinthDownloadMetadata.Reason.UPDATE, dialog);

        // files that were added by hand are not known to belong to the same mod
        Path old = file == null ? null : toTarget(target, file);
        if (old != null && !old.getFileName().toString().equals(version.getPrimaryFile().filename)) {
            FileUtils.delete(old);
            target.launcher.mods.removeIf(mod -> old.getFileName().toString().equals(mod.file));
        }
    }

    private static void disable(Instance target, Path file) {
        for (DisableableMod mod : target.launcher.mods) {
            if (file.getFileName().toString().equals(mod.file) && !mod.isDisabled()) {
                mod.disable(target);
            }
        }
        // those that were put there by hand
        if (Files.exists(file)) {
            Path folder = target.getRoot().resolve("disabledmods");
            FileUtils.createDirectory(folder);
            FileUtils.moveFile(file, folder.resolve(file.getFileName()), true);
        }
    }

    /**
     * Minecraft and Iris remember the chosen packs by their files, so the new ones are chosen again
     */
    static void renameInOptions(Path root, String from, String to) {
        for (String name : new String[] { "options.txt", "optionsshaders.txt", "config/iris.properties" }) {
            Path file = root.resolve(name);
            if (Files.isRegularFile(file)) {
                try {
                    String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                    if (text.contains(from)) {
                        Files.write(file, text.replace(from, to).getBytes(StandardCharsets.UTF_8));
                    }
                } catch (IOException e) {
                    LogManager.logStackTrace("Couldn't change the name of a pack in " + file, e);
                }
            }
        }
    }
}
