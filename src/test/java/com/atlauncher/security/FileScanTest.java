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
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.FileSystem;
import com.sun.net.httpserver.HttpServer;

/** Scans made-up files and a small server on this computer */
public class FileScanTest {
    @TempDir
    Path folder;

    private final FileScan scan = new FileScan(label -> {
    }, () -> false);

    @BeforeEach
    public void createFolders() throws IOException {
        Files.createDirectories(FileSystem.TEMP);
        Files.createDirectories(FileSystem.CACHE);
    }

    private static byte[] text(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] mod(String... texts) throws IOException {
        return JarScanTest.jar("fabric.mod.json", text("{}"), "a/A.class", JarScanTest.classWith(texts));
    }

    private void scan(String name, byte[] data) throws IOException {
        scan.scanFiles(Collections.singletonList(Files.write(folder.resolve(name), data)));
    }

    private String found() {
        StringBuilder found = new StringBuilder();
        scan.results.forEach(result -> found.append(result.name).append(" in ").append(result.place).append(' ')
            .append(result.signs));
        return found.toString();
    }

    @Test
    public void testSaysWhatIsNotFromMinecraft() throws IOException {
        scan("notes.txt", text("Hello"));
        scan("photos.zip", JarScanTest.jar("one.txt", text("1")));
        scan("tool.jar", JarScanTest.jar("a/A.class", JarScanTest.classWith("java/lang/String")));
        scan("mod.jar", mod());
        // old mods for Forge have no file about themselves
        scan("old.jar", JarScanTest.jar("a/A.class", JarScanTest.classWith("net/minecraft/block/Block")));
        assertEquals("[notes.txt, photos.zip, tool.jar]", scan.strangers.toString());
        assertEquals("[]", scan.problems.toString());
        assertEquals("", found());
    }

    @Test
    public void testLooksAtEachModInAPack() throws IOException {
        // together these two would look like malware, but they are ordinary mods
        byte[] pack = JarScanTest.jar("modrinth.index.json", text("{\"files\": [{\"path\": \"mods/x.jar\","
            + "\"downloads\": [\"http://192.168.0.1/x.jar\"]}]}"),
            "A.class", JarScanTest.classWith(),
            "overrides/mods/a.jar", JarScanTest.jar("org/sqlite/JDBC.class", JarScanTest.classWith()),
            "overrides/mods/b.jar", mod("MetaMask"));
        scan("pack.mrpack", pack);
        assertEquals("b.jar in pack.mrpack [READS_BROWSER]", found());
        assertEquals(3, scan.scanned);
        // the pack must not choose any address
        assertEquals(1, scan.problems.size());
        assertTrue(scan.problems.get(0).startsWith("x.jar"), scan.problems.get(0));
        assertEquals("[]", scan.strangers.toString());
    }

    @Test
    public void testFoldersOnlyCountModsAndPacks() throws IOException {
        Path inner = Files.createDirectories(folder.resolve("some/mods"));
        Files.write(inner.resolve("bad.jar"), mod("MetaMask"));
        Files.write(inner.resolve("readme.txt"), text("Hello"));
        scan.scanFiles(Collections.singletonList(folder));
        assertEquals("bad.jar in mods [READS_BROWSER]", found());
        assertEquals("[]", scan.strangers.toString());

        scan.scanFiles(Collections.singletonList(Files.createDirectories(folder.resolve("empty"))));
        assertEquals("[There are no mods or packs in empty.]", scan.problems.toString());
    }

    @Test
    public void testLinks() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        byte[] bad = mod("MetaMask");
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            byte[] answer = path.equals("/bad.jar") ? bad : text("<!DOCTYPE html><html></html>");
            exchange.sendResponseHeaders(path.equals("/gone.jar") ? 404 : 200, answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        server.start();
        String address = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            scan.scanLink(address + "/bad.jar?download=1");
            assertEquals("bad.jar in 127.0.0.1 [READS_BROWSER]", found());
            scan.scanLink(address + "/page");
            scan.scanLink(address + "/gone.jar");
        } finally {
            server.stop(0);
        }
        scan.scanLink("not a link");
        scan.scanLink("https://www.curseforge.com/minecraft/mc-mods/jei");
        assertEquals(4, scan.problems.size(), scan.problems.toString());
        assertTrue(scan.problems.get(0).contains("web page"));
        assertTrue(scan.problems.get(1).contains("404"));

        // nothing stays behind
        try (Stream<Path> left = Files.list(FileSystem.TEMP)) {
            assertEquals(0, left.filter(path -> path.getFileName().toString().startsWith("scan")).count());
        }
    }
}
