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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mini2Dx.gettext.GetText;
import org.mini2Dx.gettext.TranslationEntry;

import com.atlauncher.data.Language;

/** The languages are found by their files, and what isn't finished in them never shows. */
public class TranslationFileTest {
    @AfterEach
    public void backToEnglish() {
        Language.setLanguage("en");
    }

    private static List<TranslationEntry> read(String... lines) throws IOException {
        byte[] file = String.join("\n", lines).getBytes(StandardCharsets.UTF_8);
        return TranslationFile.read(Locale.GERMAN, new ByteArrayInputStream(file)).getEntries();
    }

    @Test
    public void readsWhatWeblateWrites() throws IOException {
        List<TranslationEntry> texts = read("# Someone, 2027", "#, fuzzy", "msgid \"\"", "msgstr \"\"",
            "\"Language: de\\n\"", "", "#. a comment (with \"quotes\")", "#: src/A.java src/B.java", "#, java-format",
            "msgid \"\"", "\"A long \"", "\"text\\nwith \\\"two\\\" lines\"", "msgstr \"Ü\"", "", "msgid \"{0} mod\"",
            "msgid_plural \"{0} mods\"", "msgstr[0] \"{0} Mod\"", "msgstr[1] \"{0} Mods\"", "", "#~ msgid \"Old\"",
            "#~ msgstr \"Alt\"");
        assertEquals(2, texts.size());
        assertEquals("A long text\nwith \"two\" lines", texts.get(0).getId());
        assertEquals("Ü", texts.get(0).getStrings().get(0));
        assertEquals("{0} mods", texts.get(1).getIdPlural());
        assertEquals("{0} Mods", texts.get(1).getStrings().get(1));
    }

    @Test
    public void leavesOutWhatIsNotFinished() throws IOException {
        assertTrue(read("#, fuzzy, java-format", "msgid \"Play\"", "msgstr \"Bezahlen\"", "", "msgid \"Stop\"",
            "msgstr \"\"", "", "msgid \"{0} mod\"", "msgid_plural \"{0} mods\"", "msgstr[0] \"{0} Mod\"",
            "msgstr[1] \"\"").isEmpty());
    }

    @Test
    public void findsTheLanguagesAndTheirPlurals() throws IOException {
        Language.init();
        assertEquals(Language.ENGLISH, Language.getAll().get(0));
        assertEquals("Deutsch", Language.get("de").name);
        // what older versions saved
        assertEquals(Language.ENGLISH, Language.get("English"));

        assertEquals("1 instance was imported.", imported(1));
        assertEquals("2 instances were imported.", imported(2));
        assertEquals("0 instances were imported.", imported(0));
        Language.setLanguage("de");
        assertEquals("Allgemein", GetText.tr("General"));
        assertEquals("1 Instanz wurde importiert.", imported(1));
        assertEquals("21 Instanzen wurden importiert.", imported(21));
        Language.setLanguage("uk");
        int[] numbers = { 1, 2, 5, 11, 21, 101, 111, 221, 1002 };
        int[] forms = { 0, 1, 2, 2, 0, 0, 2, 0, 1 };
        for (int i = 0; i < numbers.length; i++) {
            assertEquals(forms[i], Language.getPlural(numbers[i]), "for " + numbers[i]);
        }
    }

    private static String imported(int number) {
        return GetText.trn("{0} instance was imported.", "{0} instances were imported.", Language.getPlural(number),
            number);
    }

    /** Texts for users belong into GetText.tr, or nobody can translate them. */
    @Test
    public void noWindowHasFixedTexts() throws IOException {
        Pattern fixed = Pattern.compile("(?:setTitle|setContent|setText|setToolTipText|addOption|new (?:JLabel|JButton|"
            + "PrimaryButton|JCheckBox|JMenuItem|JRadioButton|SectionHeader))\\(\\s*\"([^\"]*)\"");
        // names, which are the same in every language
        List<String> names = Arrays.asList("Kobyte", "Minecraft", "NeoForge", "Forge", "Fabric", "Quilt");
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Paths.get("src/main/java/com/atlauncher"))) {
            // App asks some things before the settings and the language are loaded
            for (Path file : files.filter(f -> f.toString().endsWith(".java") && !f.endsWith("App.java"))
                .collect(Collectors.toList())) {
                Matcher texts = fixed.matcher(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
                while (texts.find()) {
                    String text = texts.group(1).replaceAll("<[^>]*(>|$)", "");
                    if (Pattern.compile("[A-Za-z]{3}").matcher(text).find() && !names.contains(text)) {
                        found.add(file.getFileName() + ": " + text);
                    }
                }
            }
        }
        assertEquals(Collections.emptyList(), found);
    }
}
