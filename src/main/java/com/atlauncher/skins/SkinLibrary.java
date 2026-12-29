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
package com.atlauncher.skins;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.atlauncher.FileSystem;
import com.atlauncher.Gsons;
import com.atlauncher.managers.LogManager;
import com.google.gson.JsonParseException;

/**
 * The skins the user collected: a folder with one picture for each, and skins.json with their names and the rest.
 */
public class SkinLibrary {
    /**
     * The user's own. Sync changes it while the Skins page shows it, so there must only be one.
     */
    public static final SkinLibrary OWN = new SkinLibrary(FileSystem.SKIN_LIBRARY);

    private static final String INDEX = "skins.json";

    private final Path folder;
    private List<Skin> skins;

    public SkinLibrary(Path folder) {
        this.folder = folder;
    }

    /**
     * @return the newest first
     */
    public synchronized List<Skin> getSkins() {
        if (skins == null) {
            skins = load();
        }
        return new ArrayList<>(skins);
    }

    private List<Skin> load() {
        List<Skin> found = new ArrayList<>();
        Path index = folder.resolve(INDEX);
        if (Files.exists(index)) {
            try {
                Index saved = Gsons.DEFAULT.fromJson(
                    new String(Files.readAllBytes(index), StandardCharsets.UTF_8), Index.class);
                if (saved != null && saved.skins != null) {
                    saved.skins.stream().filter(s -> s != null && s.id != null && s.id.matches("[0-9a-f]{32}")
                        && Files.exists(getFile(s))).forEach(found::add);
                }
            } catch (IOException | JsonParseException e) {
                LogManager.logStackTrace("Couldn't read the names of the skins, so they are named anew", e);
                try {
                    Files.move(index, folder.resolve(INDEX + ".broken"), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ex) {
                    LogManager.logStackTrace(ex);
                }
            }
        }

        // pictures the list doesn't know, for example because it was broken
        if (Files.isDirectory(folder)) {
            List<String> known = found.stream().map(s -> s.id + ".png").collect(Collectors.toList());
            try (Stream<Path> files = Files.list(folder)) {
                for (Path file : files.filter(f -> f.getFileName().toString().matches("[0-9a-f]{32}\\.png"))
                    .filter(f -> !known.contains(f.getFileName().toString())).collect(Collectors.toList())) {
                    Skin skin = new Skin("Skin", SkinImage.isSlim(SkinImage.read(Files.readAllBytes(file))));
                    skin.id = file.getFileName().toString().replace(".png", "");
                    found.add(skin);
                }
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't look for skins in " + folder, e);
            }
        }
        return found;
    }

    /**
     * @param png is saved as it is, because some mods hide more in it than Minecraft uses
     * @param details become those of the new skin, but never replace the ones of a skin that is already there
     * @return the skin in the library, new or not
     * @throws IOException if it isn't a skin
     */
    public synchronized Skin add(byte[] png, Skin details) throws IOException {
        return add(png, details, 0);
    }

    private Skin add(byte[] png, Skin details, int index) throws IOException {
        String id = SkinImage.hash(SkinImage.read(png));
        for (Skin skin : getSkins()) {
            if (skin.id.equals(id)) {
                return skin;
            }
        }

        details.id = id;
        if (details.name == null || details.name.trim().isEmpty()) {
            details.name = "Skin";
        }
        if (details.tags == null) {
            details.tags = new ArrayList<>();
        }
        if (details.added == null) {
            details.added = LocalDate.now(ZoneId.systemDefault()).toString();
        }
        Files.createDirectories(folder);
        Files.write(getFile(details), png);
        skins.add(index, details);
        save();
        return details;
    }

    /**
     * Adds what isn't here yet. Skins that can't be used are left out.
     *
     * @return the ones that are in the library now, new or not
     */
    public synchronized List<Skin> addAll(Map<Skin, byte[]> others) {
        List<Skin> added = new ArrayList<>();
        // each new one goes to the top, so the last one has to be first
        List<Map.Entry<Skin, byte[]>> entries = new ArrayList<>(others.entrySet());
        Collections.reverse(entries);
        for (Map.Entry<Skin, byte[]> entry : entries) {
            try {
                added.add(0, add(entry.getValue(), entry.getKey()));
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't add the skin " + entry.getKey(), e, false);
            }
        }
        return added;
    }

    /**
     * Makes this library the same as another one, with its names and its order
     *
     * @throws IOException if there is no usable skin in it. Nothing changes then.
     */
    public synchronized void replaceAll(Map<Skin, byte[]> others) throws IOException {
        List<Skin> old = getSkins();
        List<Skin> fresh = new ArrayList<>();
        for (Map.Entry<Skin, byte[]> entry : others.entrySet()) {
            try {
                Skin skin = add(entry.getValue(), entry.getKey());
                Skin details = entry.getKey();
                details.id = skin.id;
                if (fresh.stream().noneMatch(other -> other.id.equals(details.id))) {
                    fresh.add(details);
                }
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't add the skin " + entry.getKey(), e, false);
            }
        }
        if (fresh.isEmpty()) {
            throw new IOException("There is no skin in this library");
        }

        skins = fresh;
        save();
        for (Skin skin : old) {
            if (fresh.stream().noneMatch(other -> other.id.equals(skin.id))) {
                Files.deleteIfExists(getFile(skin));
            }
        }
    }

    /**
     * After painting on it. It stays at its place in the list.
     */
    public synchronized Skin replace(Skin old, byte[] png) throws IOException {
        if (SkinImage.hash(SkinImage.read(png)).equals(old.id)) {
            save();
            return old;
        }

        Skin changed = Gsons.DEFAULT.fromJson(Gsons.DEFAULT.toJson(old), Skin.class);
        changed = add(png, changed, getSkins().indexOf(old));
        remove(Collections.singletonList(old));
        return changed;
    }

    public synchronized void remove(List<Skin> old) throws IOException {
        getSkins();
        skins.removeAll(old);
        save();
        for (Skin skin : old) {
            Files.deleteIfExists(getFile(skin));
        }
    }

    /**
     * Call it after changing the details of a skin
     */
    public synchronized void save() throws IOException {
        Index index = new Index();
        index.skins = getSkins();
        Files.createDirectories(folder);
        // so that a crash while writing doesn't cost all names
        Path temp = folder.resolve(INDEX + ".new");
        Files.write(temp, Gsons.DEFAULT.toJson(index).getBytes(StandardCharsets.UTF_8));
        Files.move(temp, folder.resolve(INDEX), StandardCopyOption.REPLACE_EXISTING);
    }

    public Path getFile(Skin skin) {
        return folder.resolve(skin.id + ".png");
    }

    public BufferedImage getImage(Skin skin) throws IOException {
        return SkinImage.read(Files.readAllBytes(getFile(skin)));
    }

    /**
     * What skins.json has in it
     */
    static class Index {
        int format = 1;
        List<Skin> skins;
    }
}
