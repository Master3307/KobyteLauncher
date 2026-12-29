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
package com.atlauncher.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.evnt.manager.RelocalizationManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.TranslationFile;
import com.atlauncher.utils.Utils;

/**
 * A language of the launcher. There is one for each .po file in /assets/lang, so nothing here has to change for a new one:
 * the build writes them into a list (listLanguages in build.gradle), because the folders in a jar can't be read reliably.
 */
public class Language {
    public static final Language ENGLISH = new Language("en", "English", 100, "");
    private static final List<Language> all = new ArrayList<>(Collections.singletonList(ENGLISH));
    public static Language selected = ENGLISH;

    /** Like "de". Also the name of its file and what the settings save. */
    public final String code;
    /** In the language itself, like "Deutsch". */
    public final String name;
    /** How much of it is translated. The rest shows in English. */
    public final int percent;
    /** Which plural form each number from 0 to 199 has. After that, it goes on like from 100 to 199. */
    private final String plurals;
    private boolean isLoaded;

    private Language(String code, String name, int percent, String plurals) {
        this.code = code;
        this.name = name;
        this.percent = percent;
        this.plurals = plurals;
    }

    /** Finds the languages. Without the list, there is only English. */
    public static void init() throws IOException {
        try (InputStream list = Utils.getResourceInputStream("/assets/lang/languages.txt")) {
            if (list == null) {
                return;
            }
            all.clear();
            all.add(ENGLISH);
            BufferedReader reader = new BufferedReader(new InputStreamReader(list, StandardCharsets.UTF_8));
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                String[] parts = line.split("\t");
                all.add(new Language(parts[0], parts[1], Integer.parseInt(parts[2]), parts[3]));
            }
        }
    }

    /** English first, then the others by their name. */
    public static List<Language> getAll() {
        return Collections.unmodifiableList(all);
    }

    /** The language with this code, or English if there is none. */
    public static Language get(String code) {
        return all.stream().filter(language -> language.code.equals(code)).findFirst().orElse(ENGLISH);
    }

    public static void setLanguage(String code) {
        Language language = get(code);
        if (selected == language) {
            return;
        }

        Locale locale = Locale.forLanguageTag(language.code);
        if (language != ENGLISH && !language.isLoaded) {
            try (InputStream file = Utils.getResourceInputStream("/assets/lang/" + language.code + ".po")) {
                GetText.add(TranslationFile.read(locale, file));
                language.isLoaded = true;
            } catch (IOException e) {
                LogManager.logStackTrace("Failed loading the language " + language.code, e);
                return;
            }
        }

        LogManager.info("Language set to " + language.code);
        selected = language;
        GetText.setLocale(locale);
        RelocalizationManager.post();
    }

    /**
     * What GetText.trn needs as its number. It doesn't know the rules of a language and takes the place of a plural form
     * instead, or for English anything over 1.
     */
    public static int getPlural(long number) {
        if (selected.plurals.isEmpty()) {
            return number == 1 ? 1 : 2;
        }
        return selected.plurals.charAt((int) (number < 200 ? number : 100 + number % 100)) - '0';
    }

    /** For the lists where the language is chosen. */
    @Override
    public String toString() {
        return percent == 100 ? name : name + " (" + percent + " %)";
    }
}
