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
package com.atlauncher.themes;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JPopupMenu;
import javax.swing.UIDefaults;
import javax.swing.plaf.ColorUIResource;

import com.atlauncher.App;
import com.atlauncher.data.Language;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Resources;
import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.util.ColorFunctions;

public class ATLauncherLaf extends FlatLaf {
    public static ATLauncherLaf instance;

    private static final float TITLE_SIZE = 22f;
    public static final float LOGO_SIZE = 26f;

    private final String defaultFontName = "OpenSans-Regular";
    private final String defaultBoldFontName = "OpenSans-Bold";
    private final String consoleFontName = "OpenSans-Regular";
    private final String tabFontName = "Oswald-Regular";

    public static boolean install() {
        instance = new ATLauncherLaf();

        return setup(instance);
    }

    public static ATLauncherLaf getInstance() {
        return instance;
    }

    /**
     * If user has disabled custom fonts or is using a language without a font, then
     * we should use the base "sansserif" font to let the OS font take over.
     *
     * On macOS always: Java can't add missing letters to our font there, so Chinese, Japanese and Korean names of worlds
     * and mods would be boxes. The headings and tabs keep our font, because they are our own texts.
     */
    private boolean useBaseFont() {
        return App.settings.disableCustomFonts || OS.isMac() || !canShowLanguage(defaultFontName);
    }

    /**
     * If user has disabled custom fonts or is using a language without a tab font,
     * then we should use the base "sansserif" font to let the OS font take over.
     */
    private boolean useTabFont() {
        return App.settings.disableCustomFonts || !canShowLanguage(tabFontName);
    }

    /** Whether a font of ours has the letters of the language, judged by the language's own name. */
    private static boolean canShowLanguage(String font) {
        return Resources.makeFont(font).canDisplayUpTo(Language.selected.name) == -1;
    }

    public Font getNormalFont() {
        if (useBaseFont()) {
            return Resources.makeFont("sansserif").deriveFont(Font.PLAIN, 12f);
        } else {
            return Resources.makeFont(defaultFontName).deriveFont(Font.PLAIN, 12f);
        }
    }

    public Font getBoldFont() {
        if (useBaseFont()) {
            return Resources.makeFont("sansserif").deriveFont(Font.BOLD, 12f);
        } else {
            return Resources.makeFont(defaultFontName).deriveFont(Font.BOLD, 12f);
        }
    }

    /**
     * The headings, in the font of the tabs like on our website
     */
    public Font getTitleFont() {
        return getTabFont().deriveFont(TITLE_SIZE);
    }

    public Font getConsoleFont() {
        if (useBaseFont()) {
            return Resources.makeFont("sansserif").deriveFont(Font.PLAIN, 12f);
        } else {
            return Resources.makeFont(consoleFontName).deriveFont(Font.PLAIN, 12f);
        }
    }

    public Font getTabFont() {
        if (useTabFont()) {
            return Resources.makeFont("sansserif").deriveFont(Font.PLAIN, 32f);
        } else {
            return Resources.makeFont(tabFontName).deriveFont(Font.PLAIN, 32f);
        }
    }

    public void registerFonts() {
        try {
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(Resources.makeFont(defaultFontName));
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(Resources.makeFont(defaultBoldFontName));
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(Resources.makeFont(consoleFontName));
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(Resources.makeFont(tabFontName));
        } catch (Throwable t) {
            LogManager.logStackTrace("Error registering fonts", t);
        }
    }

    @Override
    public String getName() {
        return "Kobyte Launcher";
    }

    @Override
    public String getDescription() {
        return "Default theme of Kobyte Launcher";
    }

    @Override
    public boolean isDark() {
        return true;
    }

    public boolean isIntelliJTheme() {
        return false;
    }

    @Override
    public List<Class<?>> getLafClassesForDefaultsLoading() {
        List<Class<?>> classes = new ArrayList<>();

        classes.add(FlatLaf.class); // FlatLaf class

        // Add the themes base dark/light class
        if (isDark()) {
            classes.add(FlatDarkLaf.class);

            if (isIntelliJTheme()) {
                classes.add(FlatDarculaLaf.class);
            }
        } else {
            classes.add(FlatLightLaf.class);

            if (isIntelliJTheme()) {
                classes.add(FlatIntelliJLaf.class);
            }
        }

        classes.add(ATLauncherLaf.class); // ATLauncher base class

        // Theme's class, after everything it is based on, such as Dark or Light
        int position = classes.size();
        for (Class<?> theme = getClass(); theme != ATLauncherLaf.class; theme = theme.getSuperclass()) {
            classes.add(position, theme);
        }

        return classes;
    }

    // Many themes give these another shade than the panels around them, which shows up as patches.
    static final String[] SAME_BACKGROUND_AS_PANELS = {
        "RootPane.background", "OptionPane.background", "SplitPane.background", "ScrollPane.background",
        "ScrollPane.disabledBackground", "ScrollPane.inactiveBackground", "Viewport.background",
        "EditorPane.disabledBackground", "EditorPane.inactiveBackground", "TextArea.disabledBackground",
        "TextArea.inactiveBackground", "TextPane.disabledBackground", "TextPane.inactiveBackground"
    };

    @Override
    public UIDefaults getDefaults() {
        UIDefaults defaults = super.getDefaults();
        for (String key : SAME_BACKGROUND_AS_PANELS) {
            defaults.put(key, defaults.getColor("Panel.background"));
        }

        // Empty checkboxes are nearly invisible in some themes.
        if (!isCheckBoxVisible(defaults)) {
            defaults.put("CheckBox.icon.borderColor", new ColorUIResource(ColorFunctions.mix(
                defaults.getColor("Panel.foreground"), defaults.getColor("Panel.background"), 0.5f)));
        }

        // The check mark of a box that can't be changed looks like none in many themes.
        Color box = defaults.getColor("CheckBox.icon.disabledBackground");
        if (contrast(defaults.getColor("CheckBox.icon.disabledCheckmarkColor"), box) < 3) {
            defaults.put("CheckBox.icon.disabledCheckmarkColor", new ColorUIResource(ColorFunctions.mix(
                defaults.getColor("Panel.foreground"), box, 0.75f)));
        }

        // The small text in a progress bar, first on its filled part and then on the empty one.
        makeReadable(defaults, "ProgressBar.selectionForeground", "ProgressBar.foreground");
        makeReadable(defaults, "ProgressBar.selectionBackground", "ProgressBar.background");

        return defaults;
    }

    static boolean isCheckBoxVisible(UIDefaults defaults) {
        Color panel = defaults.getColor("Panel.background");
        return contrast(defaults.getColor("CheckBox.icon.borderColor"), panel) >= 1.5
            || contrast(defaults.getColor("CheckBox.icon.background"), panel) >= 1.5;
    }

    /**
     * Turns a text black or white if the theme's own colour is hard to read on this background.
     */
    private static void makeReadable(UIDefaults defaults, String text, String background) {
        Color behind = defaults.getColor(background);
        // more than the usual 4.5, because this text is very small
        if (contrast(defaults.getColor(text), behind) < 7) {
            defaults.put(text, new ColorUIResource(
                contrast(Color.BLACK, behind) > contrast(Color.WHITE, behind) ? Color.BLACK : Color.WHITE));
        }
    }

    static double contrast(Color a, Color b) {
        double lumaA = ColorFunctions.luma(a) + 0.05;
        double lumaB = ColorFunctions.luma(b) + 0.05;
        return Math.max(lumaA, lumaB) / Math.min(lumaA, lumaB);
    }

    public String getIconPath(String icon) {
        // check for a theme specific icon first
        String themeSpecificPath = "/assets/icon/" + (isDark() ? "dark" : "light") + "/" + icon + ".png";
        if (App.class.getResource(themeSpecificPath) != null) {
            return themeSpecificPath;
        }

        // if no theme specific icon, then return path to where a general one should be
        return "/assets/icon/" + icon + ".png";
    }

    public String getResourcePath(String path, String icon) {
        // check for a theme specific icon first
        String themeSpecificPath = "/assets/" + path + "/" + (isDark() ? "dark" : "light") + "/" + icon + ".png";
        if (App.class.getResource(themeSpecificPath) != null) {
            return themeSpecificPath;
        }

        // if no theme specific icon, then return path to where a general one should be
        return "/assets/" + path + "/" + icon + ".png";
    }

    public void updateUIFonts() {
        EventQueue.invokeLater(() -> {
            for (Window w : Window.getWindows()) {
                updateFontInComponentTree(w);
            }
        });
    }

    private void updateFontInComponentTree(Component c) {
        if (c == null) {
            return;
        }

        if (c instanceof JComponent) {
            JComponent jc = (JComponent) c;
            JPopupMenu jpm = jc.getComponentPopupMenu();
            if (jpm != null) {
                updateFontInComponentTree(jpm);
            }
        }
        Component[] children = null;
        if (c instanceof JMenu) {
            children = ((JMenu) c).getMenuComponents();
        } else if (c instanceof Container) {
            children = ((Container) c).getComponents();
        }
        if (children != null) {
            for (Component child : children) {
                updateFontInComponentTree(child);
            }
        }

        Font f = c.getFont();
        if (f != null) {
            Font newFont = App.THEME.getNormalFont();

            if (f.isBold()) {
                newFont = App.THEME.getBoldFont();
            }

            if (f.getSize() == 32f) {
                newFont = App.THEME.getTabFont();
            } else if (f.getSize() == TITLE_SIZE || f.getSize() == LOGO_SIZE) {
                newFont = App.THEME.getTabFont().deriveFont(f.getSize2D());
            } else if (f.getSize() == 17f) {
                newFont = App.THEME.getNormalFont().deriveFont(17.0F);
            } else {
                newFont = newFont.deriveFont(f.getSize());
            }

            c.setFont(newFont);
        }
    }
}
