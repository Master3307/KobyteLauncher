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
package com.atlauncher.check;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Pattern;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;

/**
 * Finds settings of mods that can't be read any more. When a computer loses power or the disk is full, such files often
 * end up empty or cut off, and then the game crashes every time it starts.
 */
final class ConfigFile {
    /**
     * Real settings are much smaller, and bigger files are data that would take long to read
     */
    private static final long MAX_SIZE = 4 * 1024 * 1024;
    private static final Pattern TEXT_FILE = Pattern.compile(".*\\.(json|json5|toml|cfg|properties|ini|conf|txt)");
    private static final Pattern TOML_STRING = Pattern.compile("\"(?:[^\"\\\\]|\\\\.)*\"|'[^']*'");
    private static final Pattern TOML_LINE = Pattern
        .compile("\\[\\[?[^\\[\\]]+]]?|[^=]+=\\s*[^\\s=].*");

    private ConfigFile() {
    }

    /**
     * @return false for files of a kind that isn't known here
     */
    static boolean isBroken(Path file) throws IOException {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        long size = Files.size(file);
        if (!TEXT_FILE.matcher(name).matches() || size > MAX_SIZE) {
            return false;
        }

        String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        if (size > 0 && text.chars().allMatch(c -> c == 0)) {
            return true;
        }
        return name.endsWith(".json") ? isBrokenJson(text) : name.endsWith(".toml") && isBrokenToml(text);
    }

    /**
     * Allows comments and a comma behind the last value, because many mods do
     */
    static boolean isBrokenJson(String text) {
        String json = text.startsWith("\uFEFF") ? text.substring(1) : text;
        if (json.trim().isEmpty()) {
            return true;
        }
        return !isJson(json) && !isJson(json.replaceAll(",(\\s*[}\\]])", "$1"));
    }

    private static boolean isJson(String text) {
        try {
            JsonReader reader = new JsonReader(new StringReader(text));
            reader.setLenient(true);
            JsonParser.parseReader(reader);
            return true;
        } catch (JsonParseException | StackOverflowError e) {
            return false;
        }
    }

    /**
     * shortcut: looks for lines that are cut off, not for every mistake TOML knows. A real parser would be a new
     * library.
     */
    static boolean isBrokenToml(String text) {
        String end = null;
        int depth = 0;
        for (String line : text.replace("\uFEFF", "").split("\\R")) {
            if (end != null) {
                if (line.contains(end)) {
                    end = null;
                }
                continue;
            }

            for (String quotes : new String[] { "\"\"\"", "'''" }) {
                int start = line.indexOf(quotes);
                if (start >= 0 && line.indexOf(quotes, start + 3) < 0) {
                    end = quotes;
                }
            }
            if (end != null || line.contains("\"\"\"") || line.contains("'''")) {
                continue;
            }

            // without texts, everything else in a line is easy to tell apart
            String rest = TOML_STRING.matcher(line).replaceAll("0").replaceAll("#.*", "").trim();
            if (rest.isEmpty()) {
                continue;
            }
            if (rest.contains("\"") || rest.indexOf('\0') >= 0
                || (depth == 0 && !TOML_LINE.matcher(rest).matches())) {
                return true;
            }
            boolean isTable = depth == 0 && rest.startsWith("[");
            if (!isTable) {
                depth += rest.chars().map(c -> c == '[' || c == '{' ? 1 : c == ']' || c == '}' ? -1 : 0).sum();
            }
        }
        return end != null || depth > 0;
    }
}
