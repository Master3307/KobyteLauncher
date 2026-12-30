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
package com.atlauncher.sync;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.Gsons;
import com.atlauncher.data.Settings;
import com.atlauncher.managers.LogManager;
import com.google.common.hash.Hashing;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

/**
 * The settings that make sense on every computer. Never add folders, memory, Java, proxy or keys, which differ between
 * computers or are secret. Never add commands either: whoever gets into the server could run programs with them.
 */
public final class SettingsItem extends SyncItem {
    /**
     * Fields of {@link Settings}. The server gets them under the same names, so renaming one there loses it here.
     */
    private static final String[] NAMES = { "language", "theme", "cubeBlockColour", "cubeCubesColour", "detailedCube",
        "dateFormat", "instanceTitleFormat", "defaultInstanceSorting", "selectedTabOnStartup",
        "showPackNameAndVersion", "keepLauncherOpen",
        "enableConsole", "enableTrayMenu", "disableCustomFonts", "useRecycleBin", "defaultModPlatform",
        "defaultExportFormat", "addModRestriction", "enableAddedModsByDefault",
        "showFabricModsWhenSinytraInstalled", "allowCurseForgeAlphaBetaFiles", "dontCheckModsOnCurseForge",
        "dontCheckModsOnModrinth", "scanModsOnLaunch", "windowWidth", "windowHeight", "maximiseMinecraft",
        "ignoreJavaOnInstanceLaunch", "useJavaProvidedByMinecraft", "enableAutomaticBackupAfterLaunch",
        "backupMode" };

    public SettingsItem() {
        super("settings");
    }

    @Override
    public boolean exists() {
        return true;
    }

    @Override
    public String getFingerprint() {
        return Hashing.sha256().hashString(getContent(), StandardCharsets.UTF_8).toString();
    }

    @Override
    public void write(Path file, SyncProgress progress) throws IOException {
        Files.write(file, getContent().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Takes over what this version of the launcher knows and leaves the rest, which may come from a newer one.
     */
    @Override
    public void read(Path file) throws IOException {
        try {
            take(Gsons.DEFAULT.fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8),
                JsonObject.class), NAMES);
        } catch (JsonParseException e) {
            throw new IOException("The synced settings can't be read", e);
        }
    }

    /**
     * Takes over some settings from JSON and saves them. Also for those of ATLauncher, whose names are the same.
     *
     * @param names fields of {@link Settings}. Those that the JSON doesn't have stay as they are.
     */
    public static void take(JsonObject content, String... names) throws IOException {
        try {
            for (String name : names) {
                JsonElement value = content.get(name);
                if (value == null || (name.equals("theme") && !isTheme(value.getAsString()))) {
                    continue;
                }

                Field field = Settings.class.getField(name);
                Object parsed = Gsons.DEFAULT.fromJson(value, field.getGenericType());
                // without own colours for the logo, it takes the theme's
                if (parsed != null || name.startsWith("cube")) {
                    field.set(App.settings, parsed);
                }
            }
        } catch (JsonParseException | IllegalStateException | ReflectiveOperationException e) {
            throw new IOException("These settings can't be read", e);
        }

        App.settings.validate();
        App.settings.save();
    }

    /**
     * The other computer's settings win, so that a new computer gets them. This one's stay in a file.
     */
    @Override
    public boolean keepBoth(Path file) throws IOException {
        Path copy = FileSystem.CONFIGS.resolve("settings-before-sync.json");
        Files.write(copy, getContent().getBytes(StandardCharsets.UTF_8));
        LogManager.info("Got the settings of another computer. The ones from before are in " + copy);
        read(file);
        return false;
    }

    /**
     * The settings as JSON, always in the same order, so that equal settings have the same fingerprint.
     */
    private static String getContent() {
        JsonObject content = new JsonObject();
        try {
            for (String name : NAMES) {
                content.add(name, Gsons.DEFAULT.toJsonTree(Settings.class.getField(name).get(App.settings)));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return content.toString();
    }

    /**
     * The launcher doesn't start with a theme it doesn't have.
     */
    private static boolean isTheme(String name) {
        try {
            return name.startsWith("com.atlauncher.themes.") && Class.forName(name) != null;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
