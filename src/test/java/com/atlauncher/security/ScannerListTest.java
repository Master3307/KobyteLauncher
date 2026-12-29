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
package com.atlauncher.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class ScannerListTest {
    private static Set<Sign> apply(String hash, Sign... found) {
        Set<Sign> signs = EnumSet.noneOf(Sign.class);
        signs.addAll(java.util.Arrays.asList(found));
        ScannerList.parse("{\"malware\": {\"aa\": \"Bad\"}, \"fine\": {\"bb\": \"Good\"}}").apply(hash, signs);
        return signs;
    }

    @Test
    public void addsMalwareAndClearsSuspicions() {
        assertEquals(EnumSet.of(Sign.KNOWN_MALWARE), apply("aa"));
        assertTrue(apply("bb", Sign.READS_BROWSER).isEmpty());
        assertEquals(EnumSet.of(Sign.COMMANDS), apply("cc", Sign.COMMANDS));
    }

    @Test
    public void neverClearsCertainMalware() {
        assertEquals(EnumSet.of(Sign.VIRUS), apply("bb", Sign.VIRUS));
    }

    @Test
    public void worksWithAnEmptyList() {
        Set<Sign> signs = EnumSet.of(Sign.COMMANDS);
        ScannerList.parse("{}").apply("aa", signs);
        assertEquals(EnumSet.of(Sign.COMMANDS), signs);
    }

    /**
     * A mistake in it would reach everyone with the next push
     */
    @Test
    public void ourOwnListIsValid() throws IOException {
        JsonObject list = JsonParser.parseString(new String(
            Files.readAllBytes(Paths.get("website/public/scanner/list.json")), StandardCharsets.UTF_8)).getAsJsonObject();
        for (String part : new String[] { "malware", "fine" }) {
            list.getAsJsonObject(part).entrySet().forEach(entry -> assertTrue(entry.getKey().matches("[0-9a-f]{128}")));
        }
    }
}
