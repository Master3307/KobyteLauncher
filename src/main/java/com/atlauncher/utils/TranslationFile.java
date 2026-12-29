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
package com.atlauncher.utils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.mini2Dx.gettext.PoFile;
import org.mini2Dx.gettext.TranslationEntry;

/**
 * Reads the .po files that Weblate writes. The gettext library's own reader stumbles over some of their comments, uses
 * texts that still need a check, and doesn't find texts with a line break.
 */
public final class TranslationFile {
    private TranslationFile() {
    }

    public static PoFile read(Locale locale, InputStream file) throws IOException {
        PoFile texts = new PoFile(locale);
        BufferedReader reader = new BufferedReader(new InputStreamReader(file, StandardCharsets.UTF_8));
        TranslationEntry entry = new TranslationEntry();
        boolean needsCheck = false;
        String part = "";
        StringBuilder text = new StringBuilder();

        while (true) {
            String line = reader.readLine();
            String trimmed = line == null ? "" : line.trim();
            if (trimmed.startsWith("\"")) {
                // a long text goes on in the next line
                text.append(unquote(trimmed));
                continue;
            }

            set(entry, part, text.toString());
            part = "";
            if (trimmed.startsWith("msg")) {
                int space = trimmed.indexOf(' ');
                part = trimmed.substring(0, space);
                text = new StringBuilder(unquote(trimmed.substring(space + 1)));
            } else if (trimmed.startsWith("#,") && trimmed.contains("fuzzy")) {
                needsCheck = true;
            } else if (trimmed.isEmpty()) {
                // the entry without an id has facts about the file, and one with a gap would leave the user without a text
                if (!needsCheck && entry.getId() != null && !entry.getId().isEmpty() && !entry.getStrings().isEmpty()
                    && !entry.getStrings().contains("")) {
                    texts.getEntries().add(entry);
                }
                entry = new TranslationEntry();
                needsCheck = false;
            }
            if (line == null) {
                return texts;
            }
        }
    }

    private static void set(TranslationEntry entry, String part, String text) {
        if (part.equals("msgctxt")) {
            entry.setContext(text);
        } else if (part.equals("msgid")) {
            entry.setId(text);
        } else if (part.equals("msgid_plural")) {
            entry.setIdPlural(text);
        } else if (part.equals("msgstr")) {
            entry.setString(0, text);
        } else if (part.startsWith("msgstr[")) {
            entry.setString(Integer.parseInt(part.substring(7, part.length() - 1)), text);
        }
    }

    private static String unquote(String quoted) {
        StringBuilder text = new StringBuilder();
        for (int i = 1; i < quoted.length() - 1; i++) {
            char letter = quoted.charAt(i);
            if (letter == '\\') {
                letter = quoted.charAt(++i);
                letter = letter == 'n' ? '\n' : letter == 't' ? '\t' : letter;
            }
            text.append(letter);
        }
        return text.toString();
    }
}
