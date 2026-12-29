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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;

import com.atlauncher.data.minecraft.loaders.LoaderVersion;
import com.atlauncher.managers.LogManager;
import com.google.common.io.ByteStreams;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * A mod as its own file describes it: the ID and version other mods ask for, and what it needs or breaks with. The
 * loader checks the same information when the game starts.
 */
public final class JarMod {
    private static final String FABRIC = "fabric.mod.json";
    private static final String QUILT = "quilt.mod.json";
    private static final String FORGE = "META-INF/mods.toml";
    private static final String NEOFORGE = "META-INF/neoforge.mods.toml";
    private static final String MANIFEST = "META-INF/MANIFEST.MF";
    private static final String OLD_FORGE = "mcmod.info";
    private static final Pattern OLD_FORGE_VALUE = Pattern
        .compile("\"(modid|name|version|mcversion)\"\\s*:\\s*\"([^\"]*)\"");
    /**
     * Far more than these files need, so that a broken or evil file can't fill the memory
     */
    private static final long MAX_SIZE = 1024 * 1024;
    private static final int MAX_DEPTH = 5;

    /**
     * "key = value" in TOML. The value may have a comment behind it.
     */
    private static final Pattern TOML_VALUE = Pattern
        .compile("^\\s*([\\w-]+)\\s*=\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|'([^']*)'|(\\[[^\\]]*\\]|[^\\s#]+)).*$");
    private static final Pattern TOML_TEXT = Pattern.compile("[\"']([^\"']+)[\"']");
    private static final Pattern TOML_INLINE_MOD = Pattern.compile(
        "\\{\\s*modId\\s*=\\s*'([^']+)',\\s*version\\s*=\\s*'([^']*)',\\s*displayName\\s*=\\s*'([^']*)'");

    public final String id;
    public final String version;
    public final String name;
    /**
     * If it is packed into another mod
     */
    public final boolean nested;
    public final List<Rule> rules = new ArrayList<>();

    /**
     * What a mod says about another one
     */
    public static final class Rule {
        public final String id;
        /**
         * One of these has to fit
         */
        public final List<String> ranges;
        /**
         * If the versions in the ranges are the ones that don't work
         */
        public final boolean breaks;
        /**
         * If the other mod may be missing, and only a wrong version of it is a problem
         */
        public final boolean optional;
        private final boolean maven;

        Rule(String id, List<String> ranges, boolean breaks, boolean optional, boolean maven) {
            this.id = id;
            this.ranges = ranges;
            this.breaks = breaks;
            this.optional = optional;
            this.maven = maven;
        }

        /**
         * If this version is in the ranges, no matter if that is wanted or not
         */
        public boolean contains(String version) {
            return ranges.isEmpty() || ranges.stream().anyMatch(
                range -> maven ? VersionRange.maven(range, version) : VersionRange.fabric(range, version));
        }
    }

    public JarMod(String id, String version, String name, boolean nested) {
        this.id = id;
        this.version = version;
        this.name = name;
        this.nested = nested;
    }

    /**
     * Reads a mod and everything packed into it. Mods other mods ask for are often only there as such a part, like
     * the ones Fabric API consists of.
     *
     * @param server if this is for a server, which leaves out mods that only run in the game, and the other way round
     * @return empty if the file can't be read or doesn't describe itself
     */
    public static List<JarMod> read(Path file, LoaderVersion loader, boolean server) {
        try (SeekableByteChannel channel = Files.newByteChannel(file)) {
            return read(channel, loader, server);
        } catch (IOException | RuntimeException e) {
            LogManager.logStackTrace("Couldn't read what " + file.getFileName() + " needs", e);
            return new ArrayList<>();
        }
    }

    /**
     * @param file only the needed parts of it are read, so it can also be on a server
     */
    static List<JarMod> read(SeekableByteChannel file, LoaderVersion loader, boolean server) throws IOException {
        List<JarMod> mods = new ArrayList<>();
        Map<String, String> texts = new HashMap<>();

        // without the second option it would read a bit before every single entry when opening the file
        try (ZipFile zip = ZipFile.builder().setSeekableByteChannel(file).setIgnoreLocalFileHeader(true).get()) {
            Enumeration<ZipArchiveEntry> entries = zip.getEntriesInPhysicalOrder();
            while (entries.hasMoreElements()) {
                ZipArchiveEntry entry = entries.nextElement();
                if (isInteresting(entry.getName())) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        readEntry(entry.getName(), in, texts, mods, loader, server, 0);
                    }
                }
            }
        }

        mods.addAll(0, describe(texts, loader, server, false));
        return mods;
    }

    /**
     * If a mod was made for this loader. {@link #read} also describes the ones for others.
     */
    public static boolean isFor(Path file, LoaderVersion loader) {
        List<String> descriptions = loader.isNeoForge() ? Arrays.asList(NEOFORGE, FORGE)
            : loader.isForge() ? Arrays.asList(FORGE, OLD_FORGE)
                : loader.isQuilt() ? Arrays.asList(QUILT, FABRIC) : Collections.singletonList(FABRIC);
        try (ZipFile zip = ZipFile.builder().setFile(file.toFile()).setIgnoreLocalFileHeader(true).get()) {
            return descriptions.stream().anyMatch(name -> zip.getEntry(name) != null);
        } catch (IOException e) {
            return false;
        }
    }

    private static boolean isInteresting(String name) {
        return name.equals(FABRIC) || name.equals(QUILT) || name.equals(FORGE) || name.equals(NEOFORGE)
            || name.equals(OLD_FORGE) || name.equals(MANIFEST)
            || (name.startsWith("META-INF/") && name.endsWith(".jar"));
    }

    private static void readEntry(String name, InputStream in, Map<String, String> texts, List<JarMod> mods,
        LoaderVersion loader, boolean server, int depth) throws IOException {
        if (!name.endsWith(".jar")) {
            texts.put(name, new String(ByteStreams.toByteArray(ByteStreams.limit(in, MAX_SIZE)),
                StandardCharsets.UTF_8));
            return;
        }

        if (depth >= MAX_DEPTH) {
            return;
        }

        // not closed, because that would also close the file around it
        ZipInputStream zip = new ZipInputStream(in);
        Map<String, String> nestedTexts = new HashMap<>();
        for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
            if (isInteresting(entry.getName())) {
                readEntry(entry.getName(), zip, nestedTexts, mods, loader, server, depth + 1);
            }
        }
        mods.addAll(describe(nestedTexts, loader, server, true));
    }

    /**
     * Many files work with several loaders and describe themselves once for each. Takes the description this loader
     * reads, or any other one, because there are mods that run mods of another loader.
     */
    private static List<JarMod> describe(Map<String, String> texts, LoaderVersion loader, boolean server,
        boolean nested) {
        String[] order = loader != null && loader.isNeoForge() ? new String[] { NEOFORGE, FORGE, FABRIC, QUILT, OLD_FORGE }
            : loader != null && loader.isForge() ? new String[] { FORGE, NEOFORGE, FABRIC, QUILT, OLD_FORGE }
                : loader != null && loader.isQuilt() ? new String[] { QUILT, FABRIC, NEOFORGE, FORGE }
                    : new String[] { FABRIC, QUILT, NEOFORGE, FORGE };

        for (String file : order) {
            String text = texts.get(file);
            if (text != null) {
                if (file.equals(FORGE) || file.equals(NEOFORGE)) {
                    return fromToml(text, texts.get(MANIFEST), server, nested);
                }

                if (file.equals(OLD_FORGE)) {
                    return fromOldForge(text, nested);
                }

                List<JarMod> mods = file.equals(FABRIC) ? fromFabric(text, server, nested)
                    : fromQuilt(text, server, nested);
                return order[0].equals(FORGE) || order[0].equals(NEOFORGE) ? withForgeNames(mods) : mods;
            }
        }

        return Collections.emptyList();
    }

    /**
     * Forge allows no "-" in names, so Sinytra Connector, which runs Fabric mods there, changes them to "_"
     */
    private static List<JarMod> withForgeNames(List<JarMod> mods) {
        List<JarMod> renamed = new ArrayList<>();
        for (JarMod mod : mods) {
            JarMod other = new JarMod(mod.id.replace('-', '_'), mod.version, mod.name, mod.nested);
            mod.rules.forEach(rule -> other.rules
                .add(new Rule(rule.id.replace('-', '_'), rule.ranges, rule.breaks, rule.optional, rule.maven)));
            renamed.add(other);
        }
        return renamed;
    }

    /**
     * How mods up to Minecraft 1.12.2 describe themselves. Many of these files are broken JSON, which that Forge
     * accepted, so this only looks for the values. What a mod needs is mostly written in its code instead, and not
     * found here.
     */
    private static List<JarMod> fromOldForge(String text, boolean nested) {
        List<JarMod> mods = new ArrayList<>();
        for (String part : text.split("(?=\"modid\"\\s*:)")) {
            Map<String, String> values = new HashMap<>();
            Matcher value = OLD_FORGE_VALUE.matcher(part);
            while (value.find()) {
                values.putIfAbsent(value.group(1), value.group(2));
            }
            String id = values.get("modid");
            if (id == null) {
                continue;
            }

            JarMod mod = new JarMod(id, values.getOrDefault("version", ""), values.getOrDefault("name", id), nested);
            Matcher minecraft = Pattern.compile("^1\\.(\\d+)(\\.\\d+)?$").matcher(values.getOrDefault("mcversion", ""));
            if (minecraft.matches()) {
                int number = Integer.parseInt(minecraft.group(1));
                mod.rules.add(new Rule("minecraft",
                    Collections.singletonList("[1." + number + ",1." + (number + 1) + ")"), false, false, true));
            }
            // Forge for 1.13 and newer wants another file. Also catches wrong or missing values above.
            mod.rules.add(new Rule("minecraft", Collections.singletonList("[,1.13)"), false, false, true));
            mods.add(mod);
        }
        return mods;
    }

    private static List<JarMod> fromFabric(String text, boolean server, boolean nested) {
        JsonObject json = JsonParser.parseString(text).getAsJsonObject();
        if (isForOtherSide(string(json, "environment", "*"), server)) {
            return Collections.emptyList();
        }

        String id = json.get("id").getAsString();
        JarMod mod = new JarMod(id, string(json, "version", ""), string(json, "name", id), nested);
        addFabricRules(mod, json, "depends", false);
        addFabricRules(mod, json, "breaks", true);

        List<JarMod> mods = new ArrayList<>();
        mods.add(mod);
        if (json.has("provides")) {
            json.getAsJsonArray("provides")
                .forEach(other -> mods.add(new JarMod(other.getAsString(), mod.version, mod.name, true)));
        }
        return mods;
    }

    private static void addFabricRules(JarMod mod, JsonObject json, String key, boolean breaks) {
        if (json.has(key) && json.get(key).isJsonObject()) {
            json.getAsJsonObject(key).entrySet().forEach(
                rule -> mod.rules.add(new Rule(rule.getKey(), strings(rule.getValue()), breaks, false, false)));
        }
    }

    private static List<JarMod> fromQuilt(String text, boolean server, boolean nested) {
        JsonObject json = JsonParser.parseString(text).getAsJsonObject();
        JsonObject loader = json.getAsJsonObject("quilt_loader");
        JsonObject about = loader.has("metadata") ? loader.getAsJsonObject("metadata") : new JsonObject();
        JsonObject minecraft = json.has("minecraft") ? json.getAsJsonObject("minecraft") : new JsonObject();
        if (isForOtherSide(string(minecraft, "environment", "*"), server)) {
            return Collections.emptyList();
        }

        String id = loader.get("id").getAsString();
        JarMod mod = new JarMod(id, string(loader, "version", ""), string(about, "name", id), nested);
        addQuiltRules(mod, loader, "depends", false);
        addQuiltRules(mod, loader, "breaks", true);

        List<JarMod> mods = new ArrayList<>();
        mods.add(mod);
        if (loader.has("provides")) {
            for (JsonElement other : loader.getAsJsonArray("provides")) {
                String otherId = other.isJsonObject() ? string(other.getAsJsonObject(), "id", "") : other.getAsString();
                mods.add(new JarMod(withoutGroup(otherId), mod.version, mod.name, true));
            }
        }
        return mods;
    }

    private static void addQuiltRules(JarMod mod, JsonObject loader, String key, boolean breaks) {
        if (!loader.has(key) || !loader.get(key).isJsonArray()) {
            return;
        }

        for (JsonElement element : loader.getAsJsonArray(key)) {
            if (element.isJsonPrimitive()) {
                mod.rules.add(new Rule(withoutGroup(element.getAsString()), new ArrayList<>(), breaks, false, false));
            } else if (element.isJsonObject() && !element.getAsJsonObject().has("unless")) {
                JsonObject rule = element.getAsJsonObject();
                // shortcut: "versions" may also be an object with nested conditions, which counts as every version
                boolean simple = rule.has("versions") && !rule.get("versions").isJsonObject();
                if (breaks && rule.has("versions") && !simple) {
                    continue;
                }
                mod.rules.add(new Rule(withoutGroup(string(rule, "id", "")),
                    simple ? strings(rule.get("versions")) : new ArrayList<>(), breaks,
                    rule.has("optional") && rule.get("optional").getAsBoolean(), false));
            }
        }
    }

    /**
     * Quilt may write "group:id"
     */
    private static String withoutGroup(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    /**
     * shortcut: reads only the simple lines of a TOML file, which is all that Forge's own examples use, and what
     * Modrinth writes. Other inline tables would need a real parser.
     */
    private static List<JarMod> fromToml(String text, String manifest, boolean server, boolean nested) {
        List<Map<String, String>> tables = new ArrayList<>();
        Map<String, String> table = new HashMap<>();
        String longText = null;

        for (String line : text.split("\\R")) {
            if (longText != null) {
                longText = line.contains(longText) ? null : longText;
                continue;
            }

            String trimmed = line.trim();
            if (trimmed.startsWith("[")) {
                table = new HashMap<>();
                table.put("[", trimmed.replaceAll("[\\[\\]\"'\\s]|#.*", ""));
                tables.add(table);
                continue;
            }

            Matcher longStart = Pattern.compile("=\\s*('''|\"\"\")(.*)").matcher(line);
            if (longStart.find()) {
                longText = longStart.group(2).contains(longStart.group(1)) ? null : longStart.group(1);
                continue;
            }

            Matcher value = TOML_VALUE.matcher(line);
            if (value.matches()) {
                table.put(value.group(1), value.group(2) != null ? value.group(2)
                    : value.group(3) != null ? value.group(3) : value.group(4));
            }
        }

        List<JarMod> mods = new ArrayList<>();
        for (Map<String, String> mod : tables) {
            if (mod.get("[").equals("mods") && mod.containsKey("modId")) {
                String id = mod.get("modId");
                String version = mod.getOrDefault("version", "");
                // filled in by the loader from the file's manifest
                version = version.contains("${") ? manifestVersion(manifest) : version;
                String name = mod.getOrDefault("displayName", id);
                mods.add(new JarMod(id, version, name, nested));

                // also something of Sinytra Connector, a list in one line
                Matcher provided = TOML_TEXT.matcher(mod.getOrDefault("provides", ""));
                while (provided.find()) {
                    mods.add(new JarMod(provided.group(1), version, name, true));
                }
            }
        }

        // how Modrinth writes it for data packs that it turns into mods
        Matcher inline = TOML_INLINE_MOD.matcher(text);
        while (inline.find()) {
            mods.add(new JarMod(inline.group(1), inline.group(2), inline.group(3), nested));
        }

        for (Map<String, String> rule : tables) {
            if (!rule.get("[").startsWith("dependencies.") || !rule.containsKey("modId")
                || isForOtherSide(rule.getOrDefault("side", "BOTH"), server)) {
                continue;
            }

            // Forge says "mandatory", NeoForge replaced it by "type"
            String type = rule.getOrDefault("type", "false".equals(rule.get("mandatory")) ? "optional" : "required")
                .toLowerCase(Locale.ROOT);
            if (type.equals("discouraged")) {
                continue;
            }

            List<String> ranges = new ArrayList<>();
            if (!rule.getOrDefault("versionRange", "").isEmpty()) {
                ranges.add(rule.get("versionRange"));
            }

            String owner = rule.get("[").substring("dependencies.".length());
            mods.stream().filter(mod -> mod.id.equals(owner)).forEach(mod -> mod.rules.add(
                new Rule(rule.get("modId"), ranges, type.equals("incompatible"), type.equals("optional"), true)));
        }

        return mods;
    }

    private static String manifestVersion(String manifest) {
        if (manifest == null) {
            return "";
        }

        try {
            String version = new Manifest(new ByteArrayInputStream(manifest.getBytes(StandardCharsets.UTF_8)))
                .getMainAttributes().getValue(Attributes.Name.IMPLEMENTATION_VERSION);
            return version == null ? "" : version;
        } catch (IOException e) {
            return "";
        }
    }

    private static boolean isForOtherSide(String side, boolean server) {
        return side.equalsIgnoreCase(server ? "client" : "server")
            || side.equalsIgnoreCase(server ? "client" : "dedicated_server");
    }

    private static String string(JsonObject json, String key, String otherwise) {
        return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : otherwise;
    }

    private static List<String> strings(JsonElement json) {
        List<String> strings = new ArrayList<>();
        if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            array.forEach(element -> strings.add(element.getAsString()));
        } else if (json.isJsonPrimitive()) {
            strings.add(json.getAsString());
        }
        return strings;
    }
}
