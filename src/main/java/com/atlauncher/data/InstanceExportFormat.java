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
package com.atlauncher.data;

import org.mini2Dx.gettext.GetText;

public enum InstanceExportFormat {
    CURSEFORGE, MODRINTH, CURSEFORGE_AND_MODRINTH, MULTIMC,
    /**
     * Modrinth's format with what {@link com.atlauncher.packs.PackDetails} adds
     */
    KOBYTE,
    /**
     * Only a text with the names and links
     */
    MOD_LIST;

    /**
     * For the lists to choose from
     */
    public String getName() {
        switch (this) {
            case CURSEFORGE:
                return "CurseForge";
            case MODRINTH:
                return "Modrinth";
            case CURSEFORGE_AND_MODRINTH:
                return "CurseForge & Modrinth";
            case MULTIMC:
                return "MultiMC & Prism";
            case KOBYTE:
                return "Kobyte";
            default:
                return GetText.tr("List Of Mods");
        }
    }

    /**
     * What the format is good for, in one line
     */
    public String getDescription() {
        switch (this) {
            case CURSEFORGE:
                return GetText.tr("For CurseForge and its app. Mods from other sites are put into the file.");
            case MODRINTH:
                return GetText.tr("For Modrinth and nearly every launcher.");
            case CURSEFORGE_AND_MODRINTH:
                return GetText.tr("Two files, one for each site.");
            case MULTIMC:
                return GetText.tr("For MultiMC, Prism and PolyMC, with all mods in the file.");
            case KOBYTE:
                return GetText.tr("Opens like a Modrinth pack in other launchers. Ours also gets the picture, memory and turned off mods.");
            default:
                return GetText.tr("Names and links as a text, to post or to ask for help with.");
        }
    }
}
