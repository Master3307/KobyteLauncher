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
package com.atlauncher.check;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import javax.annotation.Nullable;

import com.atlauncher.managers.LogManager;
import com.google.common.io.CharStreams;
import com.google.gson.JsonParser;

/**
 * The keys a pack uses, from Minecraft's options.txt. Mods are in there after the game has started with them once.
 */
public final class KeyBinds {
    /**
     * Forge also writes if Ctrl, Shift or Alt has to be held, as in "key_key.jei.focus:key.keyboard.f:CONTROL"
     */
    private static final Pattern LINE = Pattern
        .compile("key_(.+?):((?:key|scancode)\\.[\\w.]+|-?\\d{1,9})(?::([A-Z]+))?");
    /**
     * These only work in a menu or together with F3, so they can have the same key as something in the game
     */
    private static final Pattern NOT_IN_GAME = Pattern.compile(
        "key\\.(debug|jei|rei|emi|roughlyenoughitems)\\..*|key\\.(save|load)ToolbarActivator|key\\.spectator.*");
    private static final Pattern MINECRAFT = Pattern.compile(
        "key\\.(attack|use|forward|left|back|right|jump|sneak|sprint|drop|inventory|chat|playerlist|pickItem|command"
            + "|socialInteractions|screenshot|togglePerspective|smoothCamera|fullscreen|swapOffhand|swapHands"
            + "|advancements|quickActions|toggleGui|toggleSpectatorShaderEffects|captureKeyboard|hotbar\\.\\d)");
    /**
     * Mods share these on purpose, for example to fly forwards with the key for walking or to sort with the middle
     * button of the mouse in a chest
     */
    private static final Pattern SHARED = Pattern.compile(
        "key\\.(attack|use|forward|left|back|right|jump|sneak|sprint|playerlist|pickItem)");
    /**
     * Keys that are held together with others
     */
    private static final Pattern HELD = Pattern.compile("key\\.keyboard\\.(left|right)\\.(shift|control|alt|win)");
    private static final Pattern LANGUAGE = Pattern.compile("(?i)assets/[^/]+/lang/en_us\\.(json|lang)");
    /**
     * What to offer instead, the keys that are easy to reach first
     */
    private static final List<String> GOOD_KEYS = Arrays.asList("r", "g", "v", "b", "n", "h", "j", "k", "m", "u", "i",
        "o", "p", "z", "x", "c", "y", "f", "l", "comma", "period", "semicolon", "apostrophe", "left.bracket",
        "right.bracket", "minus", "equal", "f6", "f7", "f8", "f9", "f10", "f12", "keypad.0", "keypad.1", "keypad.2",
        "keypad.3", "keypad.4", "keypad.5", "keypad.6", "keypad.7", "keypad.8", "keypad.9", "insert", "home", "end",
        "page.up", "page.down");

    /**
     * Something in the game that has a key
     */
    public static final class Bind {
        public final String action;
        /**
         * Always one of the new names, see {@link Key}
         */
        private String key;
        @Nullable
        private String modifier;
        private boolean isChanged;
        /**
         * What to show, first made from the action, and replaced if a mod has a text for it
         */
        String name;
        String mod = "";

        private Bind(String action, String key, @Nullable String modifier) {
            this.action = action;
            this.key = key;
            this.modifier = modifier == null || modifier.equals("NONE") ? null : modifier;
            String last = action.substring(action.lastIndexOf('.') + 1).replaceAll("[_-]+", " ")
                .replaceAll("(?<=[a-z])(?=[A-Z])", " ").trim();
            // Essential writes them like "COSMETIC_STUDIO"
            last = last.equals(last.toUpperCase(Locale.ROOT)) ? last.toLowerCase(Locale.ROOT) : last;
            this.name = last.isEmpty() ? action : last.substring(0, 1).toUpperCase(Locale.ROOT) + last.substring(1);
            this.mod = isMinecraft() ? "Minecraft" : action.startsWith("keybind.name.") ? "Essential" : "";
        }

        public String getName() {
            return name;
        }

        /**
         * @return empty if it isn't known
         */
        public String getMod() {
            return mod;
        }

        public String getKey() {
            return key;
        }

        public void setKey(String key) {
            this.key = key;
            this.modifier = null;
            this.isChanged = true;
        }

        /**
         * What to press, like "CONTROL + R"
         */
        public String describeKey() {
            return (modifier == null ? "" : modifier.charAt(0) + modifier.substring(1).toLowerCase(Locale.ROOT) + " + ")
                + Key.describe(key);
        }

        boolean isMinecraft() {
            return MINECRAFT.matcher(action).matches();
        }

        private boolean canClash() {
            return !key.equals(Key.NONE) && !HELD.matcher(key).matches() && !NOT_IN_GAME.matcher(action).matches();
        }
    }

    private final Path file;
    private final List<String> lines;
    private final Map<Integer, Bind> binds = new LinkedHashMap<>();
    private final boolean isOld;

    private KeyBinds(Path file, List<String> lines) {
        this.file = file;
        this.lines = lines;
        boolean hasNumbers = false;
        for (int i = 0; i < lines.size(); i++) {
            Matcher line = LINE.matcher(lines.get(i));
            if (line.matches()) {
                hasNumbers |= line.group(2).matches("-?\\d+");
                binds.put(i, new Bind(line.group(1), Key.toName(line.group(2)), line.group(3)));
            }
        }
        this.isOld = hasNumbers;
    }

    /**
     * Every byte is one letter in this encoding, so nothing changes in lines that aren't touched. Old versions of
     * Minecraft wrote the file in the encoding of the computer.
     *
     * @param folder where the pack is
     * @return without any keys if the game hasn't been started yet
     */
    public static KeyBinds read(Path folder) throws IOException {
        Path file = folder.resolve("options.txt");
        return new KeyBinds(file, Files.isRegularFile(file)
            ? Arrays.asList(new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1).split("\r?\n"))
            : new ArrayList<>());
    }

    public Collection<Bind> getBinds() {
        return binds.values();
    }

    /**
     * Looks up how a mod calls its keys
     *
     * @param jar of a mod or of Minecraft
     */
    void addNames(Path jar, String mod) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                if (!LANGUAGE.matcher(entry.getName()).matches()) {
                    continue;
                }
                try (Reader in = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
                    Map<String, String> texts = readTexts(in, entry.getName().endsWith(".json"));
                    for (Bind bind : binds.values()) {
                        String text = texts.get(bind.action);
                        if (text != null) {
                            bind.name = text;
                        }
                        if (text != null || texts.containsKey("key." + bind.action)) {
                            bind.mod = mod;
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            LogManager.debug("Couldn't read the names of the keys in " + jar.getFileName() + ": " + e);
        }
    }

    private static Map<String, String> readTexts(Reader in, boolean isJson) throws IOException {
        Map<String, String> texts = new HashMap<>();
        if (isJson) {
            JsonParser.parseReader(in).getAsJsonObject().entrySet().stream()
                .filter(text -> text.getValue().isJsonPrimitive())
                .forEach(text -> texts.put(text.getKey(), text.getValue().getAsString()));
        } else {
            for (String line : CharStreams.readLines(in)) {
                int end = line.indexOf('=');
                if (end > 0) {
                    texts.put(line.substring(0, end), line.substring(end + 1));
                }
            }
        }
        return texts;
    }

    /**
     * @return what has the same key, without those where that can't be a problem
     */
    public List<List<Bind>> getClashes() {
        Map<String, List<Bind>> byKey = new LinkedHashMap<>();
        binds.values().stream().filter(Bind::canClash)
            .forEach(bind -> byKey.computeIfAbsent(bind.key + bind.modifier, key -> new ArrayList<>()).add(bind));
        return byKey.values().stream().filter(same -> same.size() > 1)
            .filter(same -> same.stream().noneMatch(bind -> SHARED.matcher(bind.action).matches())).collect(Collectors.toList());
    }

    /**
     * Gives everything that clashes a key nobody uses. Minecraft's own keys stay, because people know them.
     */
    public void separate() {
        Set<String> used = binds.values().stream().map(bind -> bind.key).collect(Collectors.toCollection(HashSet::new));
        for (List<Bind> same : getClashes()) {
            Bind stays = same.stream().filter(Bind::isMinecraft).findFirst().orElse(same.get(0));
            for (Bind bind : same) {
                String free = GOOD_KEYS.stream().map(key -> "key.keyboard." + key).filter(key -> !used.contains(key))
                    .findFirst().orElse(null);
                if (bind != stays && !bind.isMinecraft() && free != null) {
                    bind.setKey(free);
                    used.add(free);
                }
            }
        }
    }

    /**
     * Only changes the lines of keys that were changed, and keeps the file as it was beside it
     */
    public void save() throws IOException {
        List<String> changed = new ArrayList<>(lines);
        for (Map.Entry<Integer, Bind> entry : binds.entrySet()) {
            Matcher line = LINE.matcher(lines.get(entry.getKey()));
            Bind bind = entry.getValue();
            if (bind.isChanged && line.matches()) {
                changed.set(entry.getKey(), "key_" + bind.action + ":"
                    + (isOld ? Key.toOldNumber(bind.key) : bind.key));
            }
        }
        if (changed.equals(lines)) {
            return;
        }

        Files.copy(file, file.resolveSibling("options.txt.bak"), StandardCopyOption.REPLACE_EXISTING);
        Path written = file.resolveSibling("options.txt.new");
        Files.write(written, (String.join("\n", changed) + "\n").getBytes(StandardCharsets.ISO_8859_1));
        Files.move(written, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
