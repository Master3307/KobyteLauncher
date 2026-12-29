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

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UTFDataFormatException;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel;

import com.google.common.io.ByteStreams;

/**
 * Looks into a mod's file for things that malware does and mods rarely need.
 *
 * It reads the texts and names that every Java class lists at its start, and never runs anything. Malware that hides
 * its texts well gets past this, so finding nothing doesn't prove that a mod is safe.
 */
final class JarScan {
    /**
     * Mods are smaller than this. Stops a file that unpacks to endless data.
     */
    private static final long MAX_BYTES = 1_000_000_000;
    private static final int MAX_ENTRY = 100_000_000;
    private static final int MAX_DEPTH = 4;

    /**
     * Files that only mods, plugins, packs and worlds have, and what classes are called that use the game. Old mods for
     * Forge have no such file.
     */
    private static final Pattern MINECRAFT_FILE = Pattern.compile("(.*/)?((fabric|quilt)\\.mod\\.json|mcmod\\.info"
        + "|(neoforge\\.)?mods\\.toml|litemod\\.json|modrinth\\.index\\.json|mmc-pack\\.json|pack\\.mcmeta|level\\.dat"
        + "|(paper-)?plugin\\.yml|bungee\\.yml|velocity-plugin\\.json|shaders/.*\\.[fv]sh)");
    private static final Pattern MINECRAFT_CLASS = Pattern
        .compile("(?m)^L?(net/minecraft|net/neoforged|net/fabricmc|cpw/mods/fml|org/bukkit)/");
    private static final Pattern CURSEFORGE_PACK = Pattern.compile("\"minecraftModpack\"");

    private static final Pattern WEBHOOK = Pattern
        .compile("(?i)discord(app)?\\.com/api/(v\\d+/)?webhooks/|api\\.telegram\\.org/bot");
    /**
     * The start of "https://" and "http://" in Base64, which only makes sense for hiding an address. And the question
     * that reads one from a blockchain, where nobody can delete it.
     */
    private static final Pattern HIDDEN_ADDRESS = Pattern
        .compile("(?m)^aHR0c(HM6L|DovL)|\\beth_call\\b");
    /**
     * The start of a Windows program in Base64
     */
    private static final Pattern PROGRAM_AS_TEXT = Pattern.compile("(?m)^TV(qQAA|pQAA|oAAA)");
    /**
     * The names for starting programs as a text, to look them up while the game runs. Code that has nothing to hide
     * uses them directly.
     */
    private static final Pattern HIDDEN_START = Pattern.compile("(?m)^java\\.lang\\.(Runtime|ProcessBuilder)$");
    private static final Pattern LOOKS_UP_CLASS = Pattern.compile("(?m)^(forName|loadClass|findClass)$");
    /**
     * Minecraft's login, also under the names older versions of Fabric and Forge use for it
     */
    private static final Pattern LOGIN = Pattern.compile("(?m)^(getAccessToken|method_1674|func_148254_d|m_92547_)$"
        + "|launcher_accounts(_microsoft_store)?\\.json|(?m)^accounts\\.json$");
    /**
     * Where browsers keep passwords, and crypto wallets. None of these was in 1,293 real mods.
     */
    private static final Pattern BROWSER = Pattern
        .compile("[\\\\/]User Data\\b|(?m)^Login Data$|cookies\\.sqlite|logins\\.json|Local Storage[\\\\/]+leveldb"
            + "|\\bMetaMask\\b|(?m)^Exodus$");
    /**
     * The functions of Windows and Firefox that unlock saved passwords
     */
    private static final Pattern UNLOCKS_PASSWORDS = Pattern
        .compile("(?m)^([cC]ryptUnprotectData|NCryptDecrypt|PK11SDR_Decrypt)$");
    /**
     * Libraries that list all functions of Windows, no matter which ones the mod uses. All other checks still count
     * for them, because anybody can call their own code like this.
     */
    private static final Pattern WINDOWS_LIBRARY = Pattern
        .compile("(com/sun/jna/platform/win32|org/lwjgl/system/windows)/.*");
    private static final Pattern AUTOSTART = Pattern.compile("(?i)CurrentVersion\\\\+Run\\b|Programs\\\\+Startup"
        + "|\\bschtasks\\b|\\.config/(autostart|systemd/user)|Library/LaunchAgents");
    private static final Pattern STARTS_PROGRAMS = Pattern.compile("(?m)^java/lang/(ProcessBuilder|Runtime)$");
    private static final Pattern SHELL = Pattern
        .compile("(?i)\\bpowershell\\b|\\bcmd(\\.exe)? ?/c\\b|\\bwscript\\b|\\bmshta\\b|\\bbitsadmin\\b"
            + "|\\btaskkill\\b|LockWorkStation|\\bshutdown [/-][srhlpf]\\b");
    /**
     * The functions for looking at other programs and for getting more rights
     */
    private static final Pattern CONTROLS_WINDOWS = Pattern
        .compile("(?m)^(CreateToolhelp32Snapshot|AdjustTokenPrivileges|WriteProcessMemory)$");
    private static final Pattern PROTECTION = Pattern.compile("(?i)\\b(Add|Set)-MpPreference\\b"
        + "|DisableRealtimeMonitoring|DisableAntiSpyware|netsh advfirewall set \\w+ state off");
    /**
     * Keys outside the game's own window, and cameras
     */
    private static final Pattern SPIES = Pattern.compile("(?m)^(com/github/kwhat|org)/jnativehook/"
        + "|^SetWindowsHookEx[AW]?$|^com/github/sarxos/webcam/");
    private static final Pattern PICTURE_OF_SCREEN = Pattern.compile("(?m)^createScreenCapture$");
    /**
     * In the manifest: what a double click starts, and code that Java loads before the game
     */
    private static final Pattern MAIN_CLASS = Pattern.compile("(?mi)^Main-Class:");
    private static final Pattern AGENT = Pattern.compile("(?mi)^(Premain-Class|Agent-Class|Launcher-Agent-Class):");
    /**
     * A command that downloads something, or one that is both unreadable and invisible. Honest mods do one of the
     * latter: e4mc encodes the command that finds Windows' folders, FancyMenu hides the window that asks for the song.
     */
    private static final Pattern DOWNLOADS_IN_SHELL = Pattern
        .compile("(?i)DownloadFile|DownloadString|Invoke-WebRequest");
    private static final Pattern ENCODED_SHELL = Pattern.compile("(?i)-enc(odedCommand)?\\b");
    private static final Pattern INVISIBLE_SHELL = Pattern.compile("(?i)-w(indowstyle)?\\s+hidden");
    private static final Pattern LOADS_CODE = Pattern.compile("(?m)^(defineClass|java/net/URLClassLoader)$");
    private static final Pattern NETWORK = Pattern
        .compile("(?m)^(openConnection|openStream|java/net/http/HttpClient|java/net/Socket)$");

    private static final Pattern DECRYPTS = Pattern.compile("(?m)^javax/crypto/Cipher$");
    private static final Pattern DEFINES_CLASS = Pattern.compile("(?m)^defineClass$");
    /**
     * A known way around the question that Windows asks before a program becomes administrator
     */
    private static final Pattern ADMIN = Pattern.compile("Elevation:Administrator!new:");
    /**
     * Programs for watching other programs. Malware does nothing while they run.
     */
    private static final Pattern ANALYSIS = Pattern
        .compile("(?im)^(wireshark|httpdebuggerui|tcpview|processhacker|x64dbg|fiddler|ollydbg)(\\.exe)?$");
    /**
     * Only Mojang as the author, in fabric.mod.json or mods.toml
     */
    private static final Pattern FAKE_MAKER = Pattern.compile("(?i)\"authors\"\\s*:\\s*\\["
        + "\\s*(\\{\\s*\"name\"\\s*:\\s*)?\"Mojang( AB| Studios)?\"\\s*}?\\s*]"
        + "|(?m)^\\s*authors\\s*=\\s*\"Mojang( AB| Studios)?\"");

    /**
     * Names like "a", "bb" or "IlIlI" that hide what the code is for. Of 1,293 real mods, none had many of them.
     */
    private static final Pattern OBSCURE_NAME = Pattern
        .compile("(?:.*/)?(?:[^/$]{1,2}|[Il1O0]+|[^/]*[^\\x00-\\x7F][^/]*)(?:\\$[^/]*)?\\.class");
    /**
     * Smaller files can look random by chance
     */
    private static final int SMALLEST_ENCRYPTED = 50_000;

    private final Set<Sign> signs = EnumSet.noneOf(Sign.class);
    private long bytes;
    private boolean webhook;
    private boolean login;
    private boolean database;
    private boolean windowsPasswords;
    private boolean decrypts;
    private boolean randomData;
    private int classes;
    private int obscureClasses;
    private boolean isMinecraft;
    private final Inner inner;

    /**
     * Gets the archives directly in a file, instead of counting what they do for the file itself
     */
    interface Inner {
        void found(String path, byte[] data) throws IOException;
    }

    /**
     * What a scan found out
     */
    static final class Report {
        final Set<Sign> signs;
        final boolean isMinecraft;

        private Report(Set<Sign> signs, boolean isMinecraft) {
            this.signs = signs;
            this.isMinecraft = isMinecraft;
        }
    }

    private JarScan(Inner inner) {
        this.inner = inner;
    }

    static Report scan(Path file) {
        return scan(file, null);
    }

    /**
     * @param inner for packs: their mods have nothing to do with each other, and together they would look dangerous
     */
    static Report scan(Path file, Inner inner) {
        JarScan scan = new JarScan(inner);
        try (SeekableByteChannel in = Files.newByteChannel(file)) {
            // a file can be a program and a mod at once, because one is read from the start and the other from the end
            scan.addIf(Sign.HIDDEN_PROGRAM, isWindowsProgram(readStart(file)));
            scan.scanZip(in, 0);
        } catch (IOException | RuntimeException e) {
            scan.signs.add(Sign.UNREADABLE);
        }

        if (scan.webhook) {
            scan.signs.add(scan.login ? Sign.SENDS_LOGIN : Sign.SENDS_MESSAGES);
        }
        // Browsers keep passwords in a SQLite database, locked with this part of Windows. Minecraft already has the
        // library for the second one, so a mod that brings both of them wants to be sure.
        scan.addIf(Sign.PASSWORD_TOOLS, scan.database && scan.windowsPasswords);
        // What two newer real files have in common, which were sent to players. No real mod has the first one,
        // and with one of the others there is no doubt.
        scan.addIf(Sign.KNOWN_MALWARE, scan.signs.contains(Sign.PASSWORD_TOOLS)
            && (scan.signs.contains(Sign.FAKE_MAKER) || scan.signs.contains(Sign.HIDES_CODE)
            || scan.signs.contains(Sign.READS_BROWSER)));
        scan.addIf(Sign.ENCRYPTED_DATA, scan.decrypts && scan.randomData);
        scan.addIf(Sign.OBSCURE_NAMES, scan.classes >= 10 && scan.obscureClasses * 10 > scan.classes * 3);
        return new Report(scan.signs, scan.isMinecraft);
    }

    /**
     * If it can be opened as a zip, whatever its name says
     */
    static boolean isArchive(Path file) {
        try (ZipFile zip = ZipFile.builder().setPath(file).setIgnoreLocalFileHeader(true).get()) {
            return zip.getEntries().hasMoreElements();
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /**
     * If it only holds other files, like a modpack or a zip full of mods, and has no code of its own. Packs from
     * Modrinth always count, or a single class in one would hide its list of mods.
     */
    static boolean isContainer(Path file) {
        try (ZipFile zip = ZipFile.builder().setPath(file).setIgnoreLocalFileHeader(true).get()) {
            return zip.getEntry("modrinth.index.json") != null || Collections.list(zip.getEntries()).stream()
                .noneMatch(entry -> entry.getName().replaceAll("/+$", "").endsWith(".class"));
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /**
     * Enough to see what kind of file it is
     */
    static byte[] readStart(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            return ByteStreams.toByteArray(ByteStreams.limit(in, 4096));
        }
    }

    /**
     * Uses the list of files at the end, like Java does when it starts the mod. Reading from the start would miss
     * everything behind a few extra bytes or one broken file.
     */
    private void scanZip(SeekableByteChannel in, int depth) throws IOException {
        try (ZipFile zip = ZipFile.builder().setSeekableByteChannel(in).setIgnoreLocalFileHeader(true).get()) {
            for (ZipArchiveEntry entry : Collections.list(zip.getEntries())) {
                byte[] data;
                try (InputStream file = zip.getInputStream(entry)) {
                    data = ByteStreams.toByteArray(ByteStreams.limit(file, MAX_ENTRY + 1L));
                } catch (IOException | RuntimeException e) {
                    signs.add(Sign.UNREADABLE);
                    continue;
                }

                bytes += data.length;
                if (data.length > MAX_ENTRY || bytes > MAX_BYTES) {
                    signs.add(Sign.UNREADABLE);
                    return;
                }
                // Java also finds a class that is named like a folder, so only empty ones are left out
                if (data.length > 0) {
                    String path = entry.getName().replaceAll("/+$", "");
                    if (inner != null && isZip(data)) {
                        inner.found(path, data);
                    } else {
                        scanFile(path, data, depth);
                    }
                }
            }
        }
    }

    private void scanFile(String path, byte[] data, int depth) {
        isMinecraft |= MINECRAFT_FILE.matcher(path).matches() || (path.endsWith("manifest.json")
            && CURSEFORGE_PACK.matcher(new String(data, StandardCharsets.UTF_8)).find());
        // Fabric's own classes are in net/fabricmc
        addIf(Sign.FAKE_MAKER, path.startsWith("net/fabric/") && path.endsWith(".class"));
        database |= path.startsWith("org/sqlite/");
        windowsPasswords |= path.startsWith("com/sun/jna/platform/win32/Crypt32");
        if (path.endsWith("fabric.mod.json") || path.endsWith("mods.toml")) {
            addIf(Sign.FAKE_MAKER, FAKE_MAKER.matcher(new String(data, StandardCharsets.UTF_8)).find());
        }

        // parts packed into a mod are ordinary libraries, and some of those are programs too
        if (depth == 0 && path.equalsIgnoreCase("META-INF/MANIFEST.MF")) {
            String manifest = new String(data, StandardCharsets.UTF_8);
            addIf(Sign.STARTS_ALONE, MAIN_CLASS.matcher(manifest).find());
            addIf(Sign.HOOKS_JAVA, AGENT.matcher(manifest).find());
        }

        // what it really is, because names can lie
        if (isClass(data)) {
            // libraries inside don't count
            if (depth == 0) {
                classes++;
                obscureClasses += OBSCURE_NAME.matcher(path).matches() ? 1 : 0;
            }
            addIf(Sign.CONTROLS_WINDOWS, path.startsWith("com/sun/jna/platform/win32/"));
            scanClass(data, WINDOWS_LIBRARY.matcher(path).matches());
        } else if (isZip(data)) {
            if (depth == MAX_DEPTH) {
                signs.add(Sign.UNREADABLE);
                return;
            }
            try {
                scanZip(new SeekableInMemoryByteChannel(data), depth + 1);
            } catch (IOException | RuntimeException e) {
                signs.add(Sign.UNREADABLE);
            }
        } else if (isWindowsProgram(data)) {
            String name = path.toLowerCase(Locale.ROOT);
            // libraries for sound, video and the like come as .dll, and some call it .so everywhere
            if (!name.endsWith(".dll") && !name.endsWith(".so")) {
                signs.add(name.endsWith(".exe") ? Sign.PROGRAM : Sign.HIDDEN_PROGRAM);
            }
        } else {
            randomData |= isRandom(data);
        }
    }

    /**
     * If all bytes are equally common, like in encrypted data
     */
    private static boolean isRandom(byte[] data) {
        if (data.length < SMALLEST_ENCRYPTED || isCompressed(data)) {
            return false;
        }

        int[] counts = new int[256];
        for (byte b : data) {
            counts[b & 0xFF]++;
        }
        double bits = 0;
        for (int count : counts) {
            double share = (double) count / data.length;
            bits -= count == 0 ? 0 : share * Math.log(share) / Math.log(2);
        }
        return bits > 7.99;
    }

    /**
     * Compressed files look random too, but they say at the start what they are: PNG, JPEG, Ogg, gzip, Zstandard and
     * patches made by bsdiff
     */
    private static boolean isCompressed(byte[] data) {
        return startsWith(data, 0x89, 'P', 'N', 'G') || startsWith(data, 0xFF, 0xD8, 0xFF)
            || startsWith(data, 'O', 'g', 'g', 'S') || startsWith(data, 0x1F, 0x8B)
            || startsWith(data, 0x28, 0xB5, 0x2F, 0xFD) || startsWith(data, 'B', 'S', 'D', 'I', 'F', 'F');
    }

    private static boolean startsWith(byte[] data, int... start) {
        if (data.length < start.length) {
            return false;
        }
        for (int i = 0; i < start.length; i++) {
            if ((data[i] & 0xFF) != start[i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * Libraries for macOS start with the same four bytes, but then comes a small number. Java's versions start at 45.
     */
    private static boolean isClass(byte[] data) {
        return startsWith(data, 0xCA, 0xFE, 0xBA, 0xBE)
            && (data.length < 8 || ((data[6] & 0xFF) << 8 | (data[7] & 0xFF)) >= 45);
    }

    /**
     * Also if there is something in front of it, by the mark at the end and the length of the comment after it
     */
    private static boolean isZip(byte[] data) {
        if (startsWith(data, 'P', 'K', 3, 4)) {
            return true;
        }
        for (int i = data.length - 22; i >= 0 && i >= data.length - 22 - 0xFFFF; i--) {
            if (data[i] == 'P' && data[i + 1] == 'K' && data[i + 2] == 5 && data[i + 3] == 6
                && i + 22 + ((data[i + 20] & 0xFF) | (data[i + 21] & 0xFF) << 8) == data.length) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks more than the first two letters, because a picture or text can start with them by chance
     */
    static boolean isWindowsProgram(byte[] data) {
        if (!startsWith(data, 'M', 'Z') || data.length < 64) {
            return false;
        }
        int header = (data[60] & 0xFF) | (data[61] & 0xFF) << 8 | (data[62] & 0xFF) << 16 | (data[63] & 0xFF) << 24;
        return header >= 0 && header < data.length - 1 && data[header] == 'P' && data[header + 1] == 'E';
    }

    private void scanClass(byte[] data, boolean isWindowsLibrary) {
        String texts;
        try {
            texts = readTexts(data);
        } catch (IOException e) {
            signs.add(Sign.UNREADABLE);
            return;
        }

        isMinecraft |= MINECRAFT_CLASS.matcher(texts).find();
        decrypts |= DECRYPTS.matcher(texts).find();
        webhook |= WEBHOOK.matcher(texts).find();
        login |= LOGIN.matcher(texts).find();
        addIf(Sign.HIDES_ADDRESS, HIDDEN_ADDRESS.matcher(texts).find());
        addIf(Sign.HIDES_CODE, DECRYPTS.matcher(texts).find() && DEFINES_CLASS.matcher(texts).find());
        addIf(Sign.AVOIDS_ANALYSIS, ANALYSIS.matcher(texts).find());
        addIf(Sign.BECOMES_ADMIN, ADMIN.matcher(texts).find());
        addIf(Sign.TURNS_OFF_PROTECTION, PROTECTION.matcher(texts).find());
        if (!isWindowsLibrary) {
            addIf(Sign.CONTROLS_WINDOWS, CONTROLS_WINDOWS.matcher(texts).find());
            addIf(Sign.SPIES, SPIES.matcher(texts).find() || PICTURE_OF_SCREEN.matcher(texts).find());
            addIf(Sign.READS_BROWSER, UNLOCKS_PASSWORDS.matcher(texts).find());
        }
        addIf(Sign.READS_BROWSER, BROWSER.matcher(texts).find());
        addIf(Sign.STARTS_WITH_COMPUTER, AUTOSTART.matcher(texts).find());
        addIf(Sign.HIDDEN_PROGRAM, PROGRAM_AS_TEXT.matcher(texts).find());
        addIf(Sign.HIDDEN_COMMANDS, HIDDEN_START.matcher(texts).find() && LOOKS_UP_CLASS.matcher(texts).find());
        if (STARTS_PROGRAMS.matcher(texts).find() && SHELL.matcher(texts).find()) {
            signs.add(DOWNLOADS_IN_SHELL.matcher(texts).find()
                || (ENCODED_SHELL.matcher(texts).find() && INVISIBLE_SHELL.matcher(texts).find())
                ? Sign.HIDDEN_COMMANDS : Sign.COMMANDS);
        }
        addIf(Sign.LOADS_CODE, LOADS_CODE.matcher(texts).find() && NETWORK.matcher(texts).find());
    }

    private void addIf(Sign sign, boolean found) {
        if (found) {
            signs.add(sign);
        }
    }

    /**
     * All texts and names of a class, one per line. They're in a table at its start, see chapter 4.4 of the Java
     * Virtual Machine Specification.
     */
    private static String readTexts(byte[] data) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        in.readInt();
        in.readInt();
        int count = in.readUnsignedShort();
        StringBuilder texts = new StringBuilder();

        for (int i = 1; i < count; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1:
                    try {
                        texts.append(in.readUTF()).append('\n');
                    } catch (UTFDataFormatException e) {
                        // it was read completely, only its letters make no sense
                    }
                    break;
                case 5:
                case 6:
                    // these count as two
                    i++;
                    in.readLong();
                    break;
                case 7:
                case 8:
                case 16:
                case 19:
                case 20:
                    in.readShort();
                    break;
                case 15:
                    in.readByte();
                    in.readShort();
                    break;
                case 3:
                case 4:
                case 9:
                case 10:
                case 11:
                case 12:
                case 17:
                case 18:
                    in.readInt();
                    break;
                default:
                    throw new IOException("Not a class: " + tag);
            }
        }

        return texts.toString();
    }
}
