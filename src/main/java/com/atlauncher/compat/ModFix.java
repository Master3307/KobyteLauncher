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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.ModManagement;
import com.atlauncher.data.Type;
import com.atlauncher.data.modrinth.ModrinthDependencyType;
import com.atlauncher.data.modrinth.ModrinthDownloadMetadata;
import com.atlauncher.data.modrinth.ModrinthProject;
import com.atlauncher.data.modrinth.ModrinthChannel;
import com.atlauncher.data.modrinth.ModrinthVersion;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.security.ModScanner;
import com.atlauncher.utils.Hashing;
import com.atlauncher.utils.ModrinthApi;

/**
 * Finds mods that don't work together as they are installed, and versions on Modrinth that do. {@link ModUpdates} leaves
 * such mods alone, because it only makes sure that an update doesn't make it worse.
 */
public final class ModFix {
    /**
     * How many versions of a mod are looked at. Each one costs a request or two.
     */
    private static final int MAX_TRIES = 12;

    private final ModManagement instanceOrServer;
    private final ModUpdates.Target target;
    /**
     * What each file contains
     */
    private final Map<Path, List<JarMod>> installed = new LinkedHashMap<>();

    public ModFix(ModManagement instanceOrServer) {
        this.instanceOrServer = instanceOrServer;
        this.target = new ModUpdates.Target(instanceOrServer);
        ModUpdates.getFiles(instanceOrServer).stream().sorted()
            .forEach(file -> installed.put(file, ModUpdates.read(target, file)));
    }

    public Map<Path, List<JarMod>> getInstalled() {
        return installed;
    }

    /**
     * Needs no internet
     */
    public List<UpdateSolver.Problem> getProblems() {
        return getProblems(installed.values());
    }

    private List<UpdateSolver.Problem> getProblems(Iterable<List<JarMod>> mods) {
        List<UpdateSolver.Row> rows = new ArrayList<>();
        mods.forEach(mod -> rows.add(new UpdateSolver.Row("", mod, new ArrayList<>())));
        return new UpdateSolver(ModUpdates.getBuiltIn(target), rows).getInstalledProblems();
    }

    /**
     * @return the file with this mod, null if it isn't one, like Minecraft
     */
    @Nullable
    public Path getFile(@Nullable JarMod mod) {
        return installed.entrySet().stream().filter(file -> file.getValue().contains(mod)).map(Map.Entry::getKey)
            .findFirst().orElse(null);
    }

    /**
     * Looks on Modrinth for a version of one of the two mods that solves it, and installs that
     *
     * @throws IOException with a message for the user if there is none
     */
    public void solve(UpdateSolver.Problem problem, String failed, ProgressDialog<Void> progress) throws IOException {
        Set<String> before = getProblems().stream().map(UpdateSolver.Problem::key).collect(Collectors.toSet());

        // the other mod first: a mod usually asks for something newer than what is there
        Map<String, Path> projects = new LinkedHashMap<>();
        if (problem.other == null) {
            getPossibleProjects(problem).forEach(id -> projects.put(id, null));
        } else {
            for (JarMod mod : new JarMod[] { problem.other, problem.mod }) {
                Path file = getFile(mod);
                String id = file == null ? null : getProject(file);
                if (id != null) {
                    projects.put(id, file);
                }
            }
        }

        for (Map.Entry<String, Path> project : projects.entrySet()) {
            ModrinthVersion version = findVersion(project.getKey(), project.getValue(), problem, before);
            ModrinthProject details = version == null ? null : ModrinthApi.getProject(project.getKey());
            if (details != null) {
                install(details, version, project.getValue(), progress);
                return;
            }
        }
        throw new IOException(failed);
    }

    /**
     * What the mod's page says it needs, and projects that are called like the missing mod
     */
    private Set<String> getPossibleProjects(UpdateSolver.Problem problem) {
        Set<String> ids = new LinkedHashSet<>();
        Path file = getFile(problem.mod);
        DisableableMod mod = file == null ? null : ModScanner.getMod(instanceOrServer, file);
        if (mod != null && mod.isFromModrinth() && mod.modrinthVersion.dependencies != null) {
            mod.modrinthVersion.dependencies.stream()
                .filter(dependency -> dependency.dependencyType == ModrinthDependencyType.REQUIRED)
                .filter(dependency -> dependency.projectId != null).forEach(dependency -> ids.add(dependency.projectId));
        }
        String id = problem.rule.id;
        ids.add(id.equals("fabric") ? "fabric-api" : id);
        ids.add(id.replace('_', '-'));
        return ids;
    }

    @Nullable
    private String getProject(Path file) {
        DisableableMod mod = ModScanner.getMod(instanceOrServer, file);
        if (mod != null && mod.isFromModrinth()) {
            return mod.modrinthProject.id;
        }
        ModrinthVersion version = ModrinthApi.getVersionFromSha1Hash(Hashing.sha1(file).toString());
        return version == null ? null : version.projectId;
    }

    @Nullable
    private ModrinthVersion findVersion(String project, @Nullable Path replaced, UpdateSolver.Problem problem,
        Set<String> before) {
        List<ModrinthVersion> versions = ModrinthApi.getVersions(project, target.minecraft, target.loader, false);
        if (versions == null) {
            return null;
        }

        // releases first, then betas, the newest first in both
        List<ModrinthVersion> sorted = versions.stream()
            .sorted(Comparator.comparing((ModrinthVersion version) -> version.versionType == null
                ? ModrinthChannel.RELEASE : version.versionType).thenComparing(ModUpdates::date, Comparator.reverseOrder()))
            .limit(MAX_TRIES).collect(Collectors.toList());
        for (ModrinthVersion version : sorted) {
            List<JarMod> contents = ModUpdates.readRemote(target, version);
            if (contents != null && isSolution(contents, replaced, problem, before)) {
                return version;
            }
        }
        return null;
    }

    /**
     * It may need something that is missing too, because that is found the next time
     */
    boolean isSolution(List<JarMod> contents, @Nullable Path replaced, UpdateSolver.Problem problem,
        Set<String> before) {
        Map<Path, List<JarMod>> then = new LinkedHashMap<>(installed);
        then.remove(replaced);
        List<List<JarMod>> mods = new ArrayList<>(then.values());
        mods.add(contents);
        if (problem.other == null && contents.stream().noneMatch(mod -> mod.id.equals(problem.rule.id))) {
            return false;
        }
        return getProblems(mods).stream().allMatch(left -> !left.key().equals(problem.key())
            && (left.other == null || before.contains(left.key())));
    }

    private void install(ModrinthProject project, ModrinthVersion version, @Nullable Path replaced,
        ProgressDialog<Void> progress) throws IOException {
        // the launcher only replaces files it knows
        if (replaced != null && Files.exists(replaced) && !ModScanner.disable(instanceOrServer, replaced)) {
            throw new IOException(replaced.getFileName().toString());
        }
        instanceOrServer.addFileFromModrinth(project, version, null, Type.mods,
            replaced == null ? ModrinthDownloadMetadata.Reason.DEPENDENCY : ModrinthDownloadMetadata.Reason.UPDATE,
            progress);
    }
}
