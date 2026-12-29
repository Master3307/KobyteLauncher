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
package com.atlauncher.gui.components;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.atlauncher.builders.HTMLBuilder;

public class SettingRowTest {
    @Test
    public void takesTheTextOutOfTooltips() {
        assertEquals("Only a text\"s end.", SettingRow.toPlainText("Only a text\"s end."));
        assertEquals("One two. Three", SettingRow.toPlainText("<html><p align=\"center\">One<br/>two.<br><br>Three</p></html>"));
        assertEquals("a long text", SettingRow.toPlainText(new HTMLBuilder().center().split(3).text("a long text").build()));
    }
}
