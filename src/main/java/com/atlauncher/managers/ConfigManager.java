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
package com.atlauncher.managers;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;

import com.atlauncher.App;
import com.atlauncher.Data;
import com.atlauncher.Gsons;
import com.atlauncher.network.ErrorReporting;
import com.google.gson.JsonIOException;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;

public class ConfigManager {

    /**
     * Gets a config item. Use dot notation to get an item from the config
     * ("loaders.fabric.enabled"). The overrides from the command line come first.
     */
    @SuppressWarnings("unchecked")
    public static <T> T getConfigItem(String key, T defaultValue) {
        for (Object value : Arrays.asList(Data.CONFIG_OVERRIDES, Data.CONFIG)) {
            for (String part : key.split("\\.")) {
                value = value instanceof Map ? ((Map<String, Object>) value).get(part) : null;
            }

            if (value != null) {
                return (T) value;
            }
        }

        return defaultValue;
    }

    /**
     * Loads the config for use in the Launcher
     */
    public static void loadConfig() {
        PerformanceManager.start();
        LogManager.debug("Loading config");

        java.lang.reflect.Type type = new TypeToken<Map<String, Object>>() {
        }.getType();

        try {
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(App.class.getResourceAsStream("/config.json"), StandardCharsets.UTF_8));

            Data.CONFIG = Gsons.DEFAULT.fromJson(in, type);
            in.close();
        } catch (JsonIOException | JsonSyntaxException | IOException e) {
            LogManager.logStackTrace(e);
        }

        if (App.configOverride != null) {
            try {
                Data.CONFIG_OVERRIDES = Gsons.DEFAULT.fromJson(App.configOverride, type);
            } catch (JsonIOException | JsonSyntaxException e) {
                LogManager.logStackTrace("Failed to read in config overrides", e);
            }
        }

        afterConfigLoaded();

        LogManager.debug("Finished loading config");
        PerformanceManager.end();
    }

    private static void afterConfigLoaded() {
        if (!App.disableErrorReporting && ConfigManager.getConfigItem("errorReporting.enabled", true)) {
            ErrorReporting.ignoredMessages.clear();
            ErrorReporting.ignoredMessages
                    .addAll(ConfigManager.getConfigItem("errorReporting.ignoredMessages", new ArrayList<>()));

            // not initiated, so start it up
            if (!ErrorReporting.sentryInitialised) {
                ErrorReporting.enable();
            }
        }

        // error reporting disabled, but we have a client initated, so close it
        if (!ConfigManager.getConfigItem("errorReporting.enabled", true) && ErrorReporting.sentryInitialised) {
            ErrorReporting.disable();
        }
    }
}
