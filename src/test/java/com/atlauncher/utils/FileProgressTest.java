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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Copies, packs, unpacks and deletes a folder while a listener follows, and checks that the files are still right.
 */
public class FileProgressTest {
    private static final int SIZE = 300_000;

    @TempDir
    public Path folder;

    private final List<Double> percents = new ArrayList<>();
    private final List<String> texts = new ArrayList<>();
    private byte[] content;
    private Path instance;

    @BeforeEach
    public void setUp() throws IOException {
        FileProgress.showAfter = 0;
        FileProgress.interval = 0;
        content = new byte[SIZE];
        new Random(1).nextBytes(content);
        instance = folder.resolve("instance");
        for (String name : new String[] { "mods/a.jar", "saves/World/region/r.0.0.mca", "options.txt" }) {
            Files.createDirectories(instance.resolve(name).getParent());
            Files.write(instance.resolve(name), content);
        }
        FileProgress.follow(Thread.currentThread(), (percent, text) -> {
            percents.add(percent);
            texts.add(text);
        });
    }

    @AfterEach
    public void tearDown() {
        FileProgress.unfollow(Thread.currentThread());
        FileProgress.showAfter = 500_000_000;
        FileProgress.interval = 100_000_000;
    }

    /**
     * The bar only goes forward, reaches the end and is told that it is over.
     */
    private void assertWholeStep(String lastText) {
        assertEquals(-1, percents.remove(percents.size() - 1));
        texts.remove(texts.size() - 1);
        for (int i = 1; i < percents.size(); i++) {
            assertTrue(percents.get(i) >= percents.get(i - 1), percents.toString());
        }
        assertEquals(100, percents.get(percents.size() - 1));
        assertFalse(percents.contains(-1.0), "only one step");
        assertEquals(lastText, texts.get(texts.size() - 1));
        percents.clear();
        texts.clear();
    }

    @Test
    public void testEveryActionReachesTheEnd() throws IOException {
        Path copy = folder.resolve("copy");
        assertTrue(Utils.copyDirectory(instance.toFile(), copy.toFile()));
        assertWholeStep(String.format("Copied %.1f MB of %.1f MB", 0.9, 0.9));

        Path zip = folder.resolve("backup.zip");
        assertTrue(ArchiveUtils.createZip(copy, zip));
        assertWholeStep(String.format("Packed %.1f MB of %.1f MB", 0.9, 0.9));

        Path unpacked = folder.resolve("unpacked");
        assertTrue(ArchiveUtils.extract(zip, unpacked));
        assertWholeStep(String.format("Unpacked %.1f MB of %.1f MB", 0.9, 0.9));
        assertArrayEquals(content, Files.readAllBytes(unpacked.resolve("saves/World/region/r.0.0.mca")));

        assertTrue(FileUtils.deleteDirectory(copy));
        assertWholeStep("Deleted 3 of 3 files");
        assertFalse(Files.exists(copy));
    }

    @Test
    public void testOnlyWhatIsPackedCounts() {
        assertTrue(ArchiveUtils.createZip(instance, folder.resolve("backup.zip"), ZipNameMapper.NORMAL_BACKUP));
        assertWholeStep(String.format("Packed %.1f MB of %.1f MB", 0.6, 0.6));
    }

    @Test
    public void testManyFoldersAreOneStep() {
        try (FileProgress progress = FileProgress.start(FileProgress.Action.COPYING,
            () -> FileProgress.getSize(instance.resolve("mods")) + FileProgress.getSize(instance.resolve("saves")))) {
            Utils.copyDirectory(instance.resolve("mods").toFile(), folder.resolve("copy/mods").toFile());
            Utils.copyDirectory(instance.resolve("saves").toFile(), folder.resolve("copy/saves").toFile());
        }
        assertWholeStep(String.format("Copied %.1f MB of %.1f MB", 0.6, 0.6));
    }

    @Test
    public void testNothingIsCountedWithoutAWindow() {
        FileProgress.unfollow(Thread.currentThread());
        try (FileProgress progress = FileProgress.start(FileProgress.Action.COPYING, () -> {
            throw new AssertionError("nobody looks");
        })) {
            assertTrue(Utils.copyDirectory(instance.toFile(), folder.resolve("copy").toFile()));
        }
        assertTrue(percents.isEmpty());
    }
}
