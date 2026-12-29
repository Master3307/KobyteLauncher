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
package com.atlauncher.data;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.atlauncher.constants.Constants;

public class DateFormatTest {
    @Test
    public void allowsOwnFormatsThatBothLibrariesRead() {
        for (String format : Constants.DATE_FORMATS) {
            assertTrue(Settings.isDateFormat(format), format);
        }
        assertTrue(Settings.isDateFormat("dd.MM.yyyy"));
        assertTrue(Settings.isDateFormat("EEE, d. MMM ''yy"));
    }

    @Test
    public void refusesWhatOneOfThemCantRead() {
        assertFalse(Settings.isDateFormat(null));
        assertFalse(Settings.isDateFormat("  "));
        assertFalse(Settings.isDateFormat("today"));
        assertFalse(Settings.isDateFormat("dd 'of MM"));
        // Java knows F and Joda-Time doesn't, with e it is the other way around
        assertFalse(Settings.isDateFormat("F.MM.yyyy"));
        assertFalse(Settings.isDateFormat("e.MM.yyyy"));
    }
}
