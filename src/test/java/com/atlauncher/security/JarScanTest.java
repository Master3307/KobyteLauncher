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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

import com.google.common.primitives.Bytes;

/** Scans made-up files. They only have the words in them that malware has, and do nothing. */
public class JarScanTest {
    @TempDir
    Path folder;

    static byte[] classWith(String... texts) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V1_8, 0, "Made/Up", null, "java/lang/Object", null);
        // two entries of the table in one, the usual mistake when reading it
        writer.newConst(1L);
        Arrays.stream(texts).forEach(writer::newUTF8);
        writer.visitEnd();
        return writer.toByteArray();
    }

    static byte[] jar(Object... files) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (int i = 0; i < files.length; i += 2) {
                zip.putNextEntry(new ZipEntry((String) files[i]));
                zip.write((byte[]) files[i + 1]);
            }
        }
        return bytes.toByteArray();
    }

    private String scan(byte[] file) throws IOException {
        return JarScan.scan(Files.write(folder.resolve("mod.jar"), file)).signs.toString();
    }

    private String scanClass(String... texts) throws IOException {
        return scan(jar("Made/Up.class", classWith(texts)));
    }

    @Test
    public void testFindsWhatMalwareDoes() throws IOException {
        assertEquals("[SENDS_LOGIN]", scan(jar("a.class", classWith("getAccessToken"), "b.class",
            classWith("https://discord.com/api/webhooks/1/x"))));
        assertEquals("[READS_BROWSER]", scanClass("\\Google\\Chrome\\User Data\\"));
        assertEquals("[HIDES_ADDRESS]", scanClass("aHR0cHM6Ly9kaXNjb3JkLmNvbS9hcGk="));
        assertEquals("[STARTS_WITH_COMPUTER]",
            scanClass("HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"));
        assertEquals("[HIDDEN_COMMANDS]",
            scanClass("java/lang/ProcessBuilder", "powershell -w hidden -enc AAAA"));
        assertEquals("[HIDDEN_COMMANDS]",
            scanClass("java/lang/ProcessBuilder", "powershell", "(New-Object Net.WebClient).DownloadString('x')"));
        // as in e4mc and FancyMenu
        assertEquals("[COMMANDS]", scanClass("java/lang/ProcessBuilder", "powershell", "-EncodedCommand"));
        assertEquals("[COMMANDS]", scanClass("java/lang/ProcessBuilder", "powershell", "-WindowStyle Hidden"));
    }

    /**
     * How two real files looked that people were sent as mods. They stole passwords and controlled the computer.
     */
    @Test
    public void testFindsRealMalware() throws IOException {
        assertEquals("[FAKE_MAKER]", scan(jar("fabric.mod.json", text("{\"authors\": [\n \"Mojang\"\n ]}"))));
        assertEquals("[FAKE_MAKER]", scan(jar("META-INF/mods.toml", text("[[mods]]\nauthors=\"Mojang\"\n"))));
        assertEquals("[HIDES_CODE]", scanClass("javax/crypto/Cipher", "defineClass"));
        assertEquals("[BECOMES_ADMIN]", scanClass("Elevation:Administrator!new:{0}"));
        assertEquals("[AVOIDS_ANALYSIS]", scanClass("Wireshark.exe"));
        assertEquals("[READS_BROWSER]", scanClass("PK11SDR_Decrypt"));
        assertEquals("[CONTROLS_WINDOWS]", scanClass("CreateToolhelp32Snapshot"));
        // the game's own library lists all functions, but is checked for everything else
        assertEquals("[]", scan(jar("org/lwjgl/system/windows/Crypt32.class", classWith("CryptUnprotectData"))));
        assertEquals("[READS_BROWSER]", scan(jar("org/lwjgl/system/windows/A.class", classWith("MetaMask"))));
        assertEquals("[KNOWN_MALWARE, READS_BROWSER, PASSWORD_TOOLS, CONTROLS_WINDOWS]", scan(jar("org/sqlite/JDBC.class",
            classWith(), "com/sun/jna/platform/win32/Crypt32.class", classWith(), "a/Main.class", classWith("MetaMask"))));
        assertEquals("[TURNS_OFF_PROTECTION]", scanClass("Add-MpPreference -ExclusionPath C:"));
        assertEquals("[SPIES]", scanClass("com/github/kwhat/jnativehook/GlobalScreen"));
        assertEquals("[SPIES]", scanClass("java/awt/Robot", "createScreenCapture"));
        assertEquals("[]", scanClass("java/awt/Robot", "mouseMove"));
        assertEquals("[STARTS_ALONE]", scan(jar("META-INF/MANIFEST.MF", text("Manifest-Version: 1.0\r\nMain-Class: a.B\r\n"))));
        assertEquals("[HOOKS_JAVA]", scan(jar("META-INF/MANIFEST.MF", text("Premain-Class: a.B\n"))));
        // libraries in a mod can be programs
        assertEquals("[]", scan(jar("META-INF/jars/lib.jar", jar("META-INF/MANIFEST.MF", text("Main-Class: a.B\n")))));
        assertEquals("[FAKE_MAKER]", scan(jar("net/fabric/abcxyz.class", classWith())));
        assertEquals("[KNOWN_MALWARE, PASSWORD_TOOLS, FAKE_MAKER, CONTROLS_WINDOWS]", scan(jar("org/sqlite/JDBC.class", classWith(),
            "com/sun/jna/platform/win32/Crypt32.class", classWith(),
            "META-INF/mods.toml", text("authors=\"Mojang\""))));
        assertEquals("[PASSWORD_TOOLS, CONTROLS_WINDOWS]", scan(jar("org/sqlite/JDBC.class", classWith(),
            "com/sun/jna/platform/win32/Crypt32Util.class", classWith())));

        assertEquals("[]", scan(jar("fabric.mod.json", text("{\"authors\": [\"Someone\", \"Mojang\"]}"),
            "org/sqlite/JDBC.class", classWith("javax/crypto/Cipher"))));
    }

    private static byte[] text(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    public void testLooksIntoPackedAndRenamedFiles() throws IOException {
        byte[] program = new byte[80];
        program[0] = 'M';
        program[1] = 'Z';
        program[60] = 64;
        program[64] = 'P';
        program[65] = 'E';
        byte[] inner = jar("picture.png", program, "data.bin", classWith("\\User Data\\"));
        assertEquals("[READS_BROWSER, HIDDEN_PROGRAM]", scan(jar("icons.dat", inner)));
        assertEquals("[PROGRAM]", scan(jar("tool.exe", program)));
        assertEquals("[]", scan(jar("sound.dll", program)));
        assertEquals("[]", scan(jar("sound.dylib", new byte[] { (byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE,
            0, 0, 0, 2, 1, 0, 0, 7 })));
    }

    /**
     * Java loads the mod in all of these, so the scan has to see it too
     */
    @Test
    public void testSeesWhatJavaSees() throws IOException {
        byte[] mod = jar("a.txt", text("some words, some words"), "A.class", classWith("MetaMask"));
        byte[] moved = Bytes.concat(text("anything"), mod);
        assertEquals("[READS_BROWSER]", scan(moved));
        assertEquals("[READS_BROWSER]", scan(jar("lib.jar", moved)));
        assertEquals("[READS_BROWSER]", scan(jar("A.class/", classWith("MetaMask"))));
        // the first file's packed data starts after its header of 30 bytes and its name
        byte[] broken = mod.clone();
        Arrays.fill(broken, 35, 45, (byte) 0xFF);
        assertEquals("[READS_BROWSER, UNREADABLE]", scan(broken));
    }

    @Test
    public void testFindsHiddenTexts() throws IOException {
        assertEquals("[HIDES_ADDRESS]", scanClass("aHR0cHM6Ly9leGFtcGxlLmNvbQ=="));
        assertEquals("[HIDDEN_PROGRAM]", scanClass("TVqQAAMAAAAEAAAA"));
        assertEquals("[HIDDEN_COMMANDS]", scanClass("java.lang.Runtime", "forName"));
        // a list of what scripts may not use
        assertEquals("[]", scanClass("java.lang.Runtime"));
    }

    @Test
    public void testLeavesNormalModsAlone() throws IOException {
        assertEquals("[]", scanClass("getAccessToken", "https://discord.gg/invite", "https://example.com",
            "java/lang/Runtime", "availableProcessors", "Current user data"));
        assertEquals("[SENDS_MESSAGES]", scanClass("https://discord.com/api/webhooks/"));
        assertEquals("[LOADS_CODE]", scanClass("defineClass", "openConnection"));
        assertTrue(Arrays.stream(new Sign[] { Sign.SENDS_MESSAGES, Sign.LOADS_CODE }).noneMatch(s -> s.dangerous));
    }

    @Test
    public void testSaysWhenAFileCantBeRead() throws IOException {
        assertEquals("[UNREADABLE]",
            scan(jar("a.class", new byte[] { (byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE, 1 })));
    }

    @Test
    public void testFindsHiddenCode() throws IOException {
        List<Object> obscure = new ArrayList<>();
        List<Object> readable = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            obscure.addAll(Arrays.asList("com/x/" + (char) ('a' + i) + ".class", classWith()));
            readable.addAll(Arrays.asList("com/x/Block" + i + "$a.class", classWith()));
        }
        assertEquals("[OBSCURE_NAMES]", scan(jar(obscure.toArray())));
        assertEquals("[]", scan(jar(readable.toArray())));

        byte[] random = new byte[60_000];
        new Random(1).nextBytes(random);
        assertEquals("[ENCRYPTED_DATA]", scan(jar("data.bin", random, "A.class", classWith("javax/crypto/Cipher"))));
        byte[] picture = random.clone();
        System.arraycopy(new byte[] { (byte) 0x89, 'P', 'N', 'G' }, 0, picture, 0, 4);
        assertEquals("[]", scan(jar("icon.png", picture, "A.class", classWith("javax/crypto/Cipher"))));
        // nothing in the mod could unlock it
        assertEquals("[]", scan(jar("data.bin", random)));
        assertEquals("[]", scan(jar("text.txt", new byte[60_000], "A.class", classWith("javax/crypto/Cipher"))));
    }
}
