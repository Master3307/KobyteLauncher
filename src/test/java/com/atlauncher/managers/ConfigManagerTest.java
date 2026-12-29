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
package com.atlauncher.managers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.atlauncher.Data;
import com.atlauncher.Gsons;

/** Finding switches in config.json. */
public class ConfigManagerTest {
    private Map<String, Object> config;

    @BeforeEach
    public void setUp() {
        config = Data.CONFIG;
        Data.CONFIG = Gsons.DEFAULT.fromJson("{\"a\":{\"b\":{\"c\":false},\"text\":\"x\"},\"top\":1}", Map.class);
        Data.CONFIG_OVERRIDES = Gsons.DEFAULT.fromJson("{\"a\":{\"text\":\"y\"}}", Map.class);
    }

    @AfterEach
    public void tearDown() {
        Data.CONFIG = config;
        Data.CONFIG_OVERRIDES = null;
    }

    @Test
    public void testFindsValuesAtEveryDepth() {
        assertEquals(1.0, ConfigManager.getConfigItem("top", 2.0));
        assertEquals(false, ConfigManager.getConfigItem("a.b.c", true));
        assertEquals("y", ConfigManager.getConfigItem("a.text", "z"));
    }

    @Test
    public void testUsesTheDefaultForWhatIsMissing() {
        for (String key : new String[] { "no", "a.no", "a.b.no", "a.no.c", "a.text.c", "a.b.c.d" }) {
            assertEquals("default", ConfigManager.getConfigItem(key, "default"), key);
        }
    }
}
