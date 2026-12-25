/*
 * ATLauncher - https://github.com/ATLauncher/ATLauncher
 * Copyright (C) 2013-2022 ATLauncher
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
package com.atlauncher.utils;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.atlauncher.App;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.ModManagement;
import com.atlauncher.data.ModPlatform;
import com.atlauncher.data.curseforge.CurseForgeFingerprint;
import com.atlauncher.data.curseforge.CurseForgeProject;
import com.atlauncher.data.minecraft.FabricMod;
import com.atlauncher.data.minecraft.MCMod;
import com.atlauncher.data.modrinth.ModrinthProject;
import com.atlauncher.data.modrinth.ModrinthVersion;
import com.atlauncher.managers.LogManager;

/**
 * Finds out which project on CurseForge and Modrinth a mod's file belongs to. This was ATLauncher's code in
 * Instance, Server, EditModsDialog and ModsJCheckBoxTransferHandler, which each had a copy.
 */
public final class ModPlatforms {
    /** The number CurseForge has for a project it has approved. */
    private static final int APPROVED = 4;

    /**
     * Fills in the projects, names and descriptions of these mods, by the hashes of their files. It asks the platforms
     * that are on in the settings, so it takes a while.
     *
     * @param owner the instance or server that has the files
     * @param again also looks up mods whose project is known already
     */
    public static void identify(List<DisableableMod> mods, ModManagement owner, boolean again) {
        if (!App.settings.dontCheckModsOnCurseForge) {
            identifyOnCurseForge(mods, owner, again);
        }

        if (!App.settings.dontCheckModsOnModrinth) {
            identifyOnModrinth(mods, owner, again);
        }
    }

    /**
     * Projects that CurseForge has not approved are removed from the mod again, and it gets the name from its file.
     */
    private static void identifyOnCurseForge(List<DisableableMod> mods, ModManagement owner, boolean again) {
        Map<Long, DisableableMod> murmurHashes = new HashMap<>();

        for (DisableableMod mod : mods) {
            File file = getFile(mod, owner);

            if (file != null && (again || (mod.curseForgeProject == null && mod.curseForgeFile == null))) {
                try {
                    murmurHashes.put(Hashing.murmur(file.toPath()), mod);
                } catch (Throwable t) {
                    LogManager.logStackTrace(t);
                }
            }
        }

        if (murmurHashes.isEmpty()) {
            return;
        }

        CurseForgeFingerprint fingerprintResponse = CurseForgeApi
            .checkFingerprints(murmurHashes.keySet().toArray(new Long[0]));

        if (fingerprintResponse == null || fingerprintResponse.exactMatches == null
            || fingerprintResponse.exactMatches.isEmpty()) {
            return;
        }

        Map<Integer, CurseForgeProject> foundProjects = CurseForgeApi
            .getProjectsAsMap(fingerprintResponse.exactMatches.stream().mapToInt(em -> em.id).toArray());

        if (foundProjects == null) {
            return;
        }

        fingerprintResponse.exactMatches.stream()
            .filter(em -> em.file != null && murmurHashes.containsKey(em.file.packageFingerprint))
            .forEach(foundMod -> {
                DisableableMod mod = murmurHashes.get(foundMod.file.packageFingerprint);
                CurseForgeProject project = foundProjects.get(foundMod.id);

                if (project == null) {
                    return;
                }

                if (project.status == APPROVED) {
                    mod.curseForgeProjectId = foundMod.id;
                    mod.curseForgeFile = foundMod.file;
                    mod.curseForgeFileId = foundMod.file.id;
                    mod.curseForgeProject = project;
                    mod.name = project.name;
                    mod.description = project.summary;

                    LogManager.debug("Found matching mod from CurseForge called " + mod.curseForgeFile.displayName);
                } else {
                    mod.curseForgeProjectId = null;
                    mod.curseForgeFile = null;
                    mod.curseForgeFileId = null;
                    mod.curseForgeProject = null;
                    useNameFromFile(mod, getFile(mod, owner));
                }
            });
    }

    /**
     * Runs after CurseForge, so a mod that is on both keeps CurseForge's name unless Modrinth is the default platform.
     */
    private static void identifyOnModrinth(List<DisableableMod> mods, ModManagement owner, boolean again) {
        Map<String, DisableableMod> sha1Hashes = new HashMap<>();

        for (DisableableMod mod : mods) {
            File file = getFile(mod, owner);

            if (file != null && (again || (mod.modrinthProject == null && mod.modrinthVersion == null))) {
                try {
                    sha1Hashes.put(Hashing.sha1(file.toPath()).toString(), mod);
                } catch (Throwable t) {
                    LogManager.logStackTrace(t);
                }
            }
        }

        if (sha1Hashes.isEmpty()) {
            return;
        }

        Map<String, ModrinthVersion> modrinthVersions = ModrinthApi
            .getVersionsFromSha1Hashes(sha1Hashes.keySet().toArray(new String[0]));

        if (modrinthVersions == null || modrinthVersions.isEmpty()) {
            return;
        }

        Map<String, ModrinthProject> foundProjects = ModrinthApi
            .getProjectsAsMap(modrinthVersions.values().stream().map(mv -> mv.projectId).toArray(String[]::new));

        if (foundProjects == null) {
            return;
        }

        modrinthVersions.forEach((hash, version) -> {
            DisableableMod mod = sha1Hashes.get(hash);
            ModrinthProject project = foundProjects.get(version.projectId);

            if (mod == null || project == null) {
                return;
            }

            mod.modrinthProject = project;
            mod.modrinthVersion = version;

            if (!mod.isFromCurseForge() || App.settings.defaultModPlatform == ModPlatform.MODRINTH) {
                mod.name = project.title;
                mod.description = project.description;
            }

            LogManager.debug(String.format("Found matching mod from Modrinth called %s with file %s", project.title,
                version.name));
        });
    }

    /** Where the file is right now: disabled mods are in a folder of their own. Null if its name isn't possible here. */
    private static File getFile(DisableableMod mod, ModManagement owner) {
        return mod.disabled ? mod.getDisabledFile(owner) : mod.getFile(owner);
    }

    /**
     * The name and description that the mod's author wrote into the file. Stays as it is if there are none.
     */
    private static void useNameFromFile(DisableableMod mod, File file) {
        MCMod mcMod = Utils.getMCModForFile(file);

        if (mcMod != null) {
            mod.name = Optional.ofNullable(mcMod.name).orElse(file.getName());
            mod.description = mcMod.description;
            return;
        }

        FabricMod fabricMod = Utils.getFabricModForFile(file);

        if (fabricMod != null) {
            mod.name = Optional.ofNullable(fabricMod.name).orElse(file.getName());
            mod.description = fabricMod.description;
        }
    }

    private ModPlatforms() {
    }
}
