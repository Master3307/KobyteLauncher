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
package com.atlauncher.gui.panels.packbrowser;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;

public class AllPacksPanelTest {
    @Test
    public void everyPlatformIsNearTheTop() {
        assertEquals(Arrays.asList("a1", "c1", "a2", "c2", "a3"), AllPacksPanel.mix(Arrays.asList(
            Arrays.asList("a1", "a2", "a3"), Collections.emptyList(), Arrays.asList("c1", "c2"))));
        assertEquals(Collections.emptyList(), AllPacksPanel.mix(Collections.emptyList()));
    }
}
