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
package com.atlauncher.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.data.ModManagement;
import com.atlauncher.data.minecraft.loaders.LoaderVersion;

public class CrashReportTest {
    @TempDir
    Path folder;

    private final ModManagement instance = mock(ModManagement.class);

    @BeforeEach
    public void setUp() throws IOException {
        when(instance.getRoot()).thenReturn(folder);
        when(instance.getMinecraftVersion()).thenReturn("1.21");
        when(instance.getLoaderVersion()).thenReturn(new LoaderVersion("1", false, "Fabric"));
        Files.createDirectories(folder.resolve("mods"));
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(folder.resolve("mods/zoom.jar")))) {
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            zip.write("{\"id\":\"zoom\",\"name\":\"Better Zoom\",\"version\":\"1\"}".getBytes());
            zip.putNextEntry(new ZipEntry("org/zoom/Camera.class"));
        }
    }

    private CrashReport read(String text) throws IOException {
        return CrashReport.read(instance, Files.write(folder.resolve("report.txt"), text.getBytes()));
    }

    @Test
    public void testBlamesTheModInTheLastCause() throws IOException {
        CrashReport crash = read("java.lang.RuntimeException: errors, provided by 'map' at 'x.Map'!\n"
            + "\tat net.fabricmc.loader.impl.FabricLoaderImpl.invoke(FabricLoaderImpl.java:413)\n"
            + "Caused by: InjectionError: setMin(D)D in zoom.mixins.json:MixinGui from mod zoom failed\n"
            + "A detailed walkthrough of the error, its code path and all known details is as follows:\n"
            + "from mod innocent\n");
        assertEquals(CrashReport.Cause.MOD, crash.cause);
        assertEquals("[Better Zoom, map]", crash.suspects.toString());
    }

    @Test
    public void testFindsTheModOfAClass() throws IOException {
        assertEquals("[Better Zoom]", read("java.lang.NullPointerException: x\n"
            + "\tat knot//net.minecraft.client.Minecraft.run(Minecraft.java:1)\n"
            + "\tat knot//org.zoom.Camera$Inner.move(Camera.java:12)\n").suspects.toString());
        assertEquals("[create]", read("java.lang.NullPointerException: x\n"
            + "\tat TRANSFORMER/minecraft@1.21/net.minecraft.client.Minecraft.run(Minecraft.java:1)\n"
            + "\tat TRANSFORMER/create@6.0.4/com.simibubi.create.Create.tick(Create.java:9)\n").suspects.toString());
        assertEquals(CrashReport.Cause.UNKNOWN, read("java.lang.Error: x\n\tat java.a.B.c(B.java:1)\n").cause);
    }

    @Test
    public void testSaysWhatTheLoaderSaidAboutMods() throws IOException {
        Files.createDirectories(folder.resolve("logs"));
        Files.write(folder.resolve("logs/latest.log"), ("[main/ERROR]: Incompatible mods found!\n"
            + "Some of your mods are incompatible with the game or each other!\n\t - Install fabric-api, any version.\n"
            + "\tat net.fabricmc.loader.Main.main(Main.java:1)\n").getBytes());
        CrashReport crash = CrashReport.find(Collections.singletonList(instance), 5).get(0);
        assertEquals(CrashReport.Cause.MODS_DONT_FIT, crash.cause);
        assertEquals("[Install fabric-api, any version.]", crash.details.toString());
        assertEquals(CrashReport.Cause.OUT_OF_MEMORY, read("java.lang.OutOfMemoryError: Java heap space").cause);
    }
}
