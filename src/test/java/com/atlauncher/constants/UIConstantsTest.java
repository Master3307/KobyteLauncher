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
package com.atlauncher.constants;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.atlauncher.data.Settings;

public class UIConstantsTest {
    @Test
    public void testThatSavedStartPagesOpenTheSamePageAsBefore() {
        // Create Pack, Packs, Instances, Servers, Accounts, Tools, Settings, About in ATLauncher's order, then Skins
        int[] pages = { UIConstants.LAUNCHER_CREATE_PACK_TAB, UIConstants.LAUNCHER_CREATE_PACK_TAB,
            UIConstants.LAUNCHER_INSTANCES_TAB, UIConstants.LAUNCHER_SERVERS_TAB, UIConstants.LAUNCHER_ACCOUNTS_TAB,
            UIConstants.LAUNCHER_TOOLS_TAB, UIConstants.LAUNCHER_SETTINGS_TAB, UIConstants.LAUNCHER_ABOUT_TAB,
            UIConstants.LAUNCHER_SKINS_TAB };
        for (int saved = 0; saved < pages.length; saved++) {
            assertEquals(pages[saved], UIConstants.fromSavedTab(saved));
        }
        for (int tab = UIConstants.LAUNCHER_CREATE_PACK_TAB; tab <= UIConstants.LAUNCHER_ABOUT_TAB; tab++) {
            assertEquals(tab, UIConstants.fromSavedTab(UIConstants.toSavedTab(tab)));
        }
    }

    @Test
    public void testThatTheLauncherStartsWithInstances() {
        assertEquals(UIConstants.LAUNCHER_INSTANCES_TAB,
            UIConstants.fromSavedTab(new Settings().selectedTabOnStartup));
    }
}
