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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.App;
import com.atlauncher.data.Settings;
import com.atlauncher.data.minecraft.loaders.LoaderVersion;
import com.sun.net.httpserver.HttpServer;

public class JarModTest {
    private static final LoaderVersion FABRIC = new LoaderVersion("1", false, "Fabric");
    private static final LoaderVersion NEOFORGE = new LoaderVersion("1", false, "NeoForge");

    @TempDir
    Path folder;

    /**
     * @param files names and contents in turn, a content is a text or the bytes of another jar
     */
    private static byte[] jar(Object... files) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (int i = 0; i < files.length; i += 2) {
                zip.putNextEntry(new ZipEntry((String) files[i]));
                zip.write(files[i + 1] instanceof byte[] ? (byte[]) files[i + 1]
                    : ((String) files[i + 1]).getBytes(StandardCharsets.UTF_8));
            }
        }
        return bytes.toByteArray();
    }

    private List<JarMod> read(byte[] jar, LoaderVersion loader, boolean server) throws IOException {
        return JarMod.read(Files.write(folder.resolve("mod.jar"), jar), loader, server);
    }

    @Test
    public void testReadsFabricModsAndWhatIsPackedIntoThem() throws IOException {
        byte[] inner = jar("fabric.mod.json", "{\"id\":\"inner\",\"version\":\"3\"}");
        List<JarMod> mods = read(jar("META-INF/jars/inner.jar", inner, "fabric.mod.json",
            "{\"id\":\"outer\",\"version\":\"1.2\",\"provides\":[\"old-name\"],"
                + "\"depends\":{\"a\":[\">=1 <2\",\"5.x\"]},\"breaks\":{\"b\":\"<3\"}}"),
            FABRIC, false);

        assertEquals("[outer, old-name, inner]",
            mods.stream().map(mod -> mod.id).collect(Collectors.toList()).toString());
        assertTrue(mods.get(2).nested);
        JarMod.Rule needs = mods.get(0).rules.get(0);
        assertTrue(needs.contains("1.5") && needs.contains("5.1") && !needs.contains("2.0"));
        assertTrue(mods.get(0).rules.get(1).breaks);
    }

    @Test
    public void testReadsTheDescriptionForTheLoader() throws IOException {
        String toml = "license=\"MIT\"\n[[mods]] # the mod\nmodId=\"m\"\nversion=\"${file.jarVersion}\"\n"
            + "description='''\nmodId=\"not this\"\n'''\n"
            + "[[dependencies.m]]\nmodId='needed'\ntype=\"required\"\nversionRange=\"[1,2)\" # comment\n"
            + "[[dependencies.m]]\nmodId=\"bad\"\ntype=\"incompatible\"\n"
            + "[[dependencies.m]]\nmodId=\"maybe\"\nmandatory=false\nversionRange=\"[4,)\"\n"
            + "[[dependencies.m]]\nmodId=\"game\"\nside=\"CLIENT\"\n";
        byte[] jar = jar("META-INF/neoforge.mods.toml", toml, "META-INF/MANIFEST.MF",
            "Manifest-Version: 1.0\nImplementation-Version: 7.1\n", "fabric.mod.json",
            "{\"id\":\"for-fabric\",\"version\":\"1\"}");

        JarMod mod = read(jar, NEOFORGE, true).get(0);
        assertEquals("m 7.1", mod.id + " " + mod.version);
        assertEquals("[needed, bad, maybe]",
            mod.rules.stream().map(rule -> rule.id).collect(Collectors.toList()).toString());
        assertFalse(mod.rules.get(0).contains("2.0"));
        assertTrue(mod.rules.get(1).breaks);
        assertTrue(mod.rules.get(2).optional);
        assertEquals("for-fabric", read(jar, FABRIC, false).get(0).id);
    }

    @Test
    public void testLeavesOutModsForTheOtherSideAndBrokenFiles() throws IOException {
        byte[] client = jar("fabric.mod.json", "{\"id\":\"menu\",\"version\":\"1\",\"environment\":\"client\"}");
        assertEquals(1, read(client, FABRIC, false).size());
        assertEquals(0, read(client, FABRIC, true).size());
        assertEquals(0, read(new byte[] { 1, 2, 3 }, FABRIC, false).size());
        assertEquals(0, read(jar("fabric.mod.json", "{"), FABRIC, false).size());
    }

    @Test
    public void testReadsFabricModsOnForge() throws IOException {
        JarMod mod = read(jar("fabric.mod.json",
            "{\"id\":\"owo-lib\",\"version\":\"1\",\"depends\":{\"fabric-api\":\"*\"}}"), NEOFORGE, false).get(0);
        assertEquals("owo_lib fabric_api", mod.id + " " + mod.rules.get(0).id);

        List<JarMod> api = read(jar("META-INF/neoforge.mods.toml",
            "[[mods]]\nmodId = \"fabric_api\"\nversion = \"2\"\nprovides = [\"fabric\", \"fabric-api\"]\n"), NEOFORGE,
            false);
        assertEquals("[fabric_api, fabric, fabric-api]",
            api.stream().map(m -> m.id).collect(Collectors.toList()).toString());
        assertEquals("a_pack", read(jar("META-INF/neoforge.mods.toml",
            "mods = [\n\t{ modId = 'a_pack', version = '1', displayName = 'A' },\n]\n"), NEOFORGE, false).get(0).id);
    }

    @Test
    public void testReadsAFileOnAServerInParts() throws IOException {
        byte[] picture = new byte[700_000];
        new Random(1).nextBytes(picture);
        byte[] jar = jar("picture.png", picture, "fabric.mod.json", "{\"id\":\"far\",\"version\":\"1\"}");

        Settings settings = App.settings;
        App.settings = new Settings();
        AtomicInteger sent = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String[] range = exchange.getRequestHeaders().getFirst("Range").substring("bytes=".length()).split("-");
            byte[] part = Arrays.copyOfRange(jar, Integer.parseInt(range[0]), Integer.parseInt(range[1]) + 1);
            sent.addAndGet(part.length);
            exchange.sendResponseHeaders(206, part.length);
            exchange.getResponseBody().write(part);
            exchange.close();
        });
        server.start();
        try (RemoteFile file = new RemoteFile("http://127.0.0.1:" + server.getAddress().getPort() + "/", jar.length)) {
            assertEquals("far", JarMod.read(file, FABRIC, false).get(0).id);
            assertTrue(sent.get() < jar.length / 2);
        } finally {
            server.stop(0);
            App.settings = settings;
        }
    }

    @Test
    public void testReadsModsOfOldForge() throws IOException {
        LoaderVersion forge = new LoaderVersion("14.23.5", false, "Forge");
        // the missing comma and the line break inside a text are what real files look like
        List<JarMod> mods = read(jar("mcmod.info", "[{\"modid\": \"old\", \"name\": \"Old Mod\"\n\"version\": \"1.5\", "
            + "\"description\": \"two\nlines\", \"mcversion\": \"1.12.2\"}, {\"modid\": \"part\", "
            + "\"mcversion\": \"${mcversion}\"}]"), forge, false);

        assertEquals(2, mods.size());
        assertEquals("Old Mod", mods.get(0).name);
        assertEquals("1.5", mods.get(0).version);
        JarMod.Rule minecraft = mods.get(0).rules.get(0);
        assertEquals("minecraft", minecraft.id);
        assertTrue(minecraft.contains("1.12.1"));
        assertFalse(minecraft.contains("1.20.1"));
        // both don't run on newer versions, also the one that doesn't say its version of Minecraft
        assertTrue(mods.stream().allMatch(mod -> mod.rules.stream()
            .anyMatch(rule -> rule.contains("1.12.2") && !rule.contains("1.20.1"))));
    }
}
