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
package com.atlauncher.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.atlauncher.App;
import com.atlauncher.data.Settings;

public class ErrorReportingTest {
    private Settings previous;

    @BeforeEach
    public void setUp() {
        previous = App.settings;
        App.settings = new Settings();
    }

    @AfterEach
    public void tearDown() {
        ErrorReporting.disable();
        App.settings = previous;
    }

    @Test
    public void testEnableDoesNothingWithoutConsent() {
        ErrorReporting.enable();

        assertFalse(ErrorReporting.sentryInitialised);
    }

    @Test
    public void testEnableNeedsSomewhereToSendTo() {
        App.settings.enableErrorReporting = true;
        ErrorReporting.enable();

        assertEquals(ErrorReporting.isAvailable(), ErrorReporting.sentryInitialised);
    }
}
