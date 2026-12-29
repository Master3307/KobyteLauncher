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
package com.atlauncher.packs;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.Instance;
import com.atlauncher.data.InstanceLauncher;
import com.atlauncher.data.minecraft.MinecraftVersion;
import com.atlauncher.data.multimc.MultiMCManifest;

/**
 * Reading what other launchers and people made
 */
public class PacksTest {
    @TempDir
    Path folder;
    @TempDir
    Path elsewhere;

    private void write(String file, String text) throws IOException {
        Path path = folder.resolve(file);
        Files.createDirectories(path.getParent());
        Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    }

    private void check(String name, String minecraft, String loader, String version) {
        FoundPack pack = FoundPack.read(folder);
        assertEquals(name, pack.name);
        assertEquals(minecraft, pack.minecraft);
        assertEquals(loader, pack.loader);
        assertEquals(version, pack.loaderVersion);
    }

    @Test
    public void readsPrism() throws IOException {
        write("instance.cfg", "[General]\nname=My Pack\n");
        write("mmc-pack.json", "{\"components\":[{\"uid\":\"net.minecraft\",\"version\":\"1.20.1\"},"
            + "{\"uid\":\"org.quiltmc.quilt-loader\",\"version\":\"0.20.2\"}],\"formatVersion\":1}");
        write("minecraft/mods/a.jar", "");
        check("My Pack", "1.20.1", "quilt", "0.20.2");
        assertTrue(FoundPack.read(folder).isMultiMC);
        assertEquals(folder.resolve("minecraft"), FoundPack.read(folder).gameFolder);
    }

    @Test
    public void readsCurseForge() throws IOException {
        write("minecraftinstance.json", "{\"name\":\"All\",\"gameVersion\":\"1.20.1\","
            + "\"baseModLoader\":{\"name\":\"fabric-0.15.11-1.20.1\"}}");
        check("All", "1.20.1", "fabric", "0.15.11");
        write("minecraftinstance.json", "{\"name\":\"All\",\"gameVersion\":\"1.20.1\","
            + "\"baseModLoader\":{\"name\":\"forge-47.2.0\"}}");
        check("All", "1.20.1", "forge", "47.2.0");
        write("minecraftinstance.json", "{\"name\":\"All\",\"gameVersion\":\"1.20.1\",\"baseModLoader\":null}");
        check("All", "1.20.1", null, null);
    }

    @Test
    public void readsATLauncher() throws IOException {
        write("instance.json", "{\"id\":\"1.21.1\",\"launcher\":{\"name\":\"Mine\","
            + "\"loaderVersion\":{\"type\":\"NeoForge\",\"version\":\"21.1.90\"}}}");
        check("Mine", "1.21.1", "neoforge", "21.1.90");
    }

    @Test
    public void readsLogs() throws IOException {
        String name = folder.getFileName().toString();
        write("logs/latest.log", "[12:00:00] [main/INFO]: Loading Minecraft 1.19.2 with Fabric Loader 0.14.9\n");
        check(name, "1.19.2", "fabric", "0.14.9");
        write("logs/latest.log", "ModLauncher running: args [--launchTarget, forgeclient, --fml.forgeVersion, "
            + "47.2.0, --fml.mcVersion, 1.20.1, --fml.forgeGroup, net.minecraftforge]\n");
        check(name, "1.20.1", "forge", "47.2.0");
        write("logs/latest.log", "args [--fml.neoForgeVersion, 21.1.90, --fml.fmlVersion, 4.0.34, "
            + "--fml.mcVersion, 1.21.1, --fml.neoFormVersion, 2024]\n");
        check(name, "1.21.1", "neoforge", "21.1.90");
        write("logs/latest.log", "[FML]: Forge Mod Loader version 14.23.5.2860 for Minecraft 1.12.2 loading\n");
        check(name, "1.12.2", "forge", "14.23.5.2860");
    }

    @Test
    public void readsGDLauncher() throws IOException {
        write("instance.json", "{\"_version\":\"1\",\"name\":\"Mine\",\"game_configuration\":{\"version\":"
            + "{\"release\":\"1.20.1\",\"modloaders\":[{\"type\":\"Forge\",\"version\":\"1.20.1-47.2.0\"}]}}}");
        check("Mine", "1.20.1", "forge", "47.2.0");
        write("instance.json", "{\"name\":\"Mine\",\"game_configuration\":{\"version\":{\"release\":\"1.20.1\"}}}");
        check("Mine", "1.20.1", null, null);
        Files.delete(folder.resolve("instance.json"));
        write("config.json", "{\"loader\":{\"loaderType\":\"fabric\",\"loaderVersion\":\"0.14.9\","
            + "\"mcVersion\":\"1.19.2\"}}");
        check(folder.getFileName().toString(), "1.19.2", "fabric", "0.14.9");
    }

    @Test
    public void readsXMCLAndFTBAndTechnicAndModrinth() throws IOException {
        write("instance.json", "{\"name\":\"Mine\",\"runtime\":{\"minecraft\":\"1.21.1\",\"forge\":\"\","
            + "\"neoForged\":\"21.1.90\"}}");
        check("Mine", "1.21.1", "neoforge", "21.1.90");
        write("instance.json", "{\"name\":\"Mine\",\"mcVersion\":\"1.20.1\",\"modLoader\":\"1.20.1-forge-47.2.0\"}");
        check("Mine", "1.20.1", "forge", "47.2.0");
        Files.delete(folder.resolve("instance.json"));
        write("bin/version.json", "{\"id\":\"1.7.10-Forge10.13.4.1614-1.7.10\",\"inheritsFrom\":\"1.7.10\"}");
        check(folder.getFileName().toString(), "1.7.10", "forge", "10.13.4.1614");
        write("profile.json", "{\"metadata\":{\"name\":\"Mine\",\"game_version\":\"1.20.1\",\"loader\":\"quilt\","
            + "\"loader_version\":{\"id\":\"0.20.0-beta.1\"}}}");
        check("Mine", "1.20.1", "quilt", "0.20.0-beta.1");
    }

    @Test
    public void readsMinecraftsOwnLauncher() throws IOException {
        write("launcher_profiles.json", "{\"profiles\":{\"a\":{\"name\":\"\",\"lastVersionId\":\"latest-release\"},"
            + "\"b\":{\"name\":\"Modded\",\"lastVersionId\":\"quilt-loader-0.20.0-beta.1-1.20.1\"},"
            + "\"c\":{\"name\":\"Never played\",\"lastVersionId\":\"1.20.1\",\"gameDir\":\"elsewhere\"}}}");
        write("versions/version_manifest_v2.json", "{\"latest\":{\"release\":\"26.1\",\"snapshot\":\"26w1a\"}}");
        write("versions/quilt-loader-0.20.0-beta.1-1.20.1/quilt-loader-0.20.0-beta.1-1.20.1.json",
            "{\"id\":\"quilt-loader-0.20.0-beta.1-1.20.1\",\"inheritsFrom\":\"1.20.1\"}");
        write("versions/HMCL pack/HMCL pack.json", "{\"id\":\"HMCL pack\",\"patches\":[{\"id\":\"game\","
            + "\"version\":\"1.21.1\"},{\"id\":\"neoforge\",\"version\":\"21.1.90\"}]}");
        write("versions/HMCL pack/saves/world/level.dat", "");
        write("saves/world/level.dat", "");
        write("options.txt", "");
        write("launcher_accounts.json", "secret");
        write("libraries/a.jar", "");

        assertEquals("[Latest Release 26.1 null null, Modded 1.20.1 quilt 0.20.0-beta.1, "
            + "HMCL pack 1.21.1 neoforge 21.1.90]", FoundPack.readMinecraft(folder).stream()
            .map(pack -> pack.name + " " + pack.minecraft + " " + pack.loader + " " + pack.loaderVersion)
            .collect(Collectors.toList()).toString());

        Path target = Files.createDirectories(elsewhere.resolve("target"));
        FoundPack.readMinecraft(folder).get(0).toManifest().copyGame(folder, target);
        try (Stream<Path> copied = Files.list(target)) {
            assertEquals("[options.txt, saves]",
                copied.map(path -> path.getFileName().toString()).sorted()
                    .collect(Collectors.toList()).toString());
        }
    }

    @Test
    public void refusesOtherFolders() throws IOException {
        assertNull(FoundPack.read(folder));
        write("instance.json", "[1, 2]");
        assertNull(FoundPack.read(folder));
        write("minecraftinstance.json", "not json {");
        assertNull(FoundPack.read(folder));
    }

    @Test
    public void tellsTheInstaller() throws IOException {
        write("minecraftinstance.json", "{\"name\":\"All\",\"gameVersion\":\"1.20.1\","
            + "\"baseModLoader\":{\"name\":\"forge-47.2.0\"}}");
        MultiMCManifest manifest = FoundPack.read(folder).toManifest();
        assertEquals("All", manifest.config.name);
        assertEquals("net.minecraftforge", manifest.components.get(1).uid);
        assertEquals(folder, manifest.getGameFolder(folder.resolve("elsewhere")));
        assertNull(manifest.config.preLaunchCommand);
    }

    private Instance createInstance(String name) throws IOException {
        Instance instance = new Instance(new MinecraftVersion());
        instance.launcher = new InstanceLauncher();
        instance.ROOT = Files.createDirectories(folder.resolve(name));
        return instance;
    }

    @Test
    public void detailsSurviveARoundTrip() throws IOException {
        Instance from = createInstance("from");
        from.launcher.description = "Grüße";
        from.launcher.maximumMemory = 6144;
        from.launcher.preLaunchCommand = "something";
        write("from/instance.png", "picture");
        write("from/disabledmods/off.jar", "mod");
        write("from/disabledmods/notes.txt", "private");
        Path pack = Files.createDirectories(folder.resolve("pack"));
        PackDetails.write(from, "Me", pack);

        assertTrue(Files.exists(pack.resolve("overrides/disabledmods/off.jar")));
        assertFalse(Files.exists(pack.resolve("overrides/disabledmods/notes.txt")));
        assertFalse(new String(Files.readAllBytes(pack.resolve("kobyte.json"))).contains("something"));

        Instance to = createInstance("to");
        PackDetails.apply(pack, to);
        assertEquals("Grüße", to.launcher.description);
        assertEquals(6144, to.launcher.maximumMemory);
        assertArrayEquals("picture".getBytes(), Files.readAllBytes(to.getRoot().resolve("instance.png")));
    }

    @Test
    public void ignoresCommandsAndNonsense() throws IOException {
        write("pack/kobyte.json", "{\"memory\":99999999,\"preLaunchCommand\":\"bad\",\"javaPath\":\"bad\"}");
        Instance to = createInstance("to");
        PackDetails.apply(folder.resolve("pack"), to);
        assertNull(to.launcher.maximumMemory);
        assertNull(to.launcher.preLaunchCommand);
        assertNull(to.launcher.javaPath);

        write("pack/kobyte.json", "nonsense");
        PackDetails.apply(folder.resolve("pack"), to);
    }

    @Test
    public void takesOnlyMods() throws IOException {
        assertNull(ModsFromPack.getTarget(folder, "mods/../../evil.jar"));
        assertNull(ModsFromPack.getTarget(folder, "overrides/mods/..\\evil.jar"));
        assertNull(ModsFromPack.getTarget(folder, "config/a.jar"));
        assertNull(ModsFromPack.getTarget(folder, "mods/a.exe"));
        assertEquals(folder.resolve("mods/a.jar"), ModsFromPack.getTarget(folder, "mods/a.jar"));
        write("disabledmods/a.jar", "");
        assertNull(ModsFromPack.getTarget(folder, "mods/a.jar"));

        assertTrue(ModsFromPack.isAllowed("https://cdn.modrinth.com/data/a.jar"));
        assertFalse(ModsFromPack.isAllowed("http://cdn.modrinth.com/data/a.jar"));
        assertFalse(ModsFromPack.isAllowed("https://cdn.modrinth.com.example.org/a.jar"));
        assertFalse(ModsFromPack.isAllowed("https://cdn.modrinth.com@example.org/a.jar"));
    }

    @Test
    public void addsModsOfAPack() throws IOException {
        Path file = folder.resolve("a.mrpack");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            for (String[] entry : new String[][] {
                { "modrinth.index.json", "{\"files\":[],\"dependencies\":{\"minecraft\":\"1.20.1\"}}" },
                { "overrides/mods/a.jar", "a" }, { "overrides/disabledmods/b.jar", "b" },
                { "overrides/config/c.jar", "c" }, { "overrides/options.txt", "d" } }) {
                zip.putNextEntry(new ZipEntry(entry[0]));
                zip.write(entry[1].getBytes(StandardCharsets.UTF_8));
            }
        }
        Path instance = folder.resolve("instance");
        ModsFromPack pack = new ModsFromPack(file);
        assertEquals("1.20.1", pack.getMinecraft());
        assertEquals(2, pack.addTo(instance));
        assertTrue(Files.exists(instance.resolve("disabledmods/b.jar")));
        assertFalse(Files.exists(instance.resolve("config")));
        assertEquals(0, pack.addTo(instance));

        write("no.mrpack", "no zip");
        assertThrows(IOException.class, () -> new ModsFromPack(folder.resolve("no.mrpack")));
    }

    @Test
    public void listsMods() {
        DisableableMod mod = new DisableableMod();
        mod.name = "Sodium [Fabric]";
        mod.version = "0.5";
        assertEquals("- Sodium [Fabric] 0.5\n", ModList.toLine(mod));
        mod.disabled = true;
        assertEquals("- Sodium [Fabric] 0.5 (off)\n", ModList.toLine(mod));
    }
}
