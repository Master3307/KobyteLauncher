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
package com.atlauncher.packs;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.Instance;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.Pair;

/**
 * The names and links of an instance's mods as a text, to post or to ask for help with. Markdown, so that it is a real
 * list on GitHub, Discord and most forums, and still readable everywhere else.
 */
public final class ModList {
    private ModList() {}

    /**
     * @return the file, and nothing to ask for permission for
     */
    public static Pair<Path, String> save(Instance instance, String name, String version, Path folder) {
        StringBuilder text = new StringBuilder("# " + name + " " + version + "\n\nMinecraft " + instance.id);
        if (instance.launcher.loaderVersion != null) {
            text.append(", ").append(instance.launcher.loaderVersion.type).append(' ')
                .append(instance.launcher.loaderVersion.version);
        }
        text.append("\n\n");
        instance.launcher.mods.stream().filter(mod -> mod.name != null)
            .sorted(Comparator.comparing(mod -> mod.name, String.CASE_INSENSITIVE_ORDER))
            .forEach(mod -> text.append(toLine(mod)));

        Path file = folder.resolve(name.replaceAll("[\\\\/\"?:*<>|]", "") + " mods.md");
        try {
            Files.write(file, text.toString().getBytes(StandardCharsets.UTF_8));
            return new Pair<>(file, null);
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't save the list of mods", e);
            return new Pair<>(null, null);
        }
    }

    static String toLine(DisableableMod mod) {
        String link = null;
        if (mod.modrinthProject != null) {
            link = "https://modrinth.com/project/" + mod.modrinthProject.slug;
        } else if (mod.curseForgeProject != null && mod.curseForgeProject.hasWebsiteUrl()) {
            link = mod.curseForgeProject.getWebsiteUrl();
        }
        return "- " + (link == null ? mod.name : "[" + mod.name.replace("[", "(").replace("]", ")") + "](" + link + ")")
            + (mod.version == null || "Unknown".equals(mod.version) ? "" : " " + mod.version)
            + (mod.disabled ? " (off)" : "") + "\n";
    }
}
