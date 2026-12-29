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
package com.atlauncher.themes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;

import javax.swing.UIDefaults;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import com.formdev.flatlaf.FlatLaf;

/**
 * Every theme has all colours the launcher needs.
 */
public class ThemesTest {
    @TestFactory
    public Stream<DynamicTest> coloursAreDefinedAndFitTogether() {
        return Stream.of(new Dark(), new Light(), new ATLauncher(), new ArcOrange(), new CatppuccinFrappe(), new CatppuccinLatte(),
            new CatppuccinMacchiato(), new CatppuccinMocha(), new CyanLight(), new DraculaContrast(),
            new HiberbeeDark(), new HighTechDarkness(), new MaterialPalenightContrast(), new MonokaiPro(),
            new OneDark(), new Tokyonight(), new Vuesion())
            .map(theme -> DynamicTest.dynamicTest(theme.getName(), () -> check(theme)));
    }

    private void check(ATLauncherLaf theme) {
        List<String> errors = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                errors.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(FlatLaf.class.getName());
        logger.addHandler(handler);
        UIDefaults defaults;
        try {
            defaults = theme.getDefaults();
        } finally {
            logger.removeHandler(handler);
        }

        assertEquals(Collections.emptyList(), errors);
        assertTrue(ATLauncherLaf.isCheckBoxVisible(defaults));
        assertEquals(20, Cube.getThemeIcon(theme.getClass().getName()).getIconWidth());
        // the logo's block has to stand out from the cubes around it
        double difference = ATLauncherLaf.contrast(defaults.getColor("Cube.block"), defaults.getColor("Cube.cubes"));
        assertTrue(difference >= 1.3, "The logo's colours have a contrast of only " + difference);
        for (String part : new String[] { "Panel", "Button", "Button.default", "Button.primary", "TextField", "PasswordField", "TextArea",
            "ComboBox", "List", "Table", "ToolTip", "MenuItem" }) {
            Color background = defaults.getColor(part + ".startBackground");
            if (background == null) {
                background = defaults.getColor(part + ".background");
            }
            double contrast = ATLauncherLaf.contrast(defaults.getColor(part + ".foreground"), background);
            assertTrue(contrast >= 3, part + " text has a contrast of only " + contrast);
        }
        double check = ATLauncherLaf.contrast(defaults.getColor("CheckBox.icon.checkmarkColor"),
            defaults.getColor("CheckBox.icon.selectedBackground"));
        assertTrue(check >= 3, "The check mark has a contrast of only " + check);
        double lockedCheck = ATLauncherLaf.contrast(defaults.getColor("CheckBox.icon.disabledCheckmarkColor"),
            defaults.getColor("CheckBox.icon.disabledBackground"));
        assertTrue(lockedCheck >= 3, "The check mark that can't be changed has a contrast of only " + lockedCheck);
        for (String part : new String[] { "List", "Table", "MenuItem", "ComboBox" }) {
            double contrast = ATLauncherLaf.contrast(defaults.getColor(part + ".selectionForeground"),
                defaults.getColor(part + ".selectionBackground"));
            assertTrue(contrast >= 3, "Selected " + part + " text has a contrast of only " + contrast);
        }
        for (String part : new String[] { "Foreground", "Background" }) {
            double contrast = ATLauncherLaf.contrast(defaults.getColor("ProgressBar.selection" + part),
                defaults.getColor("ProgressBar." + part.toLowerCase(Locale.ROOT)));
            assertTrue(contrast >= 4.5, "Text in progress bars has a contrast of only " + contrast);
        }
        for (String key : ATLauncherLaf.SAME_BACKGROUND_AS_PANELS) {
            assertEquals(defaults.getColor("Panel.background"), defaults.getColor(key), key);
        }
    }
}
