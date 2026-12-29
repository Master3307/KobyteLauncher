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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import com.atlauncher.Gsons;
import com.google.gson.JsonParseException;

/**
 * The file for sharing skins, one or many. It is a normal zip: the pictures are in "skins" and have the names of the
 * skins, so they can be used without Kobyte Launcher too. What else is known about them is in skins.json.
 */
public final class SkinFile {
    public static final String EXTENSION = ".kobyteskins";

    private static final String INDEX = "skins.json";

    /**
     * More than anyone shares, but few enough to not fill the memory
     */
    static final int MAX_SKINS = 2000;

    /**
     * What the user can leave out when sharing
     */
    public enum Detail {
        NAME, AUTHOR, NOTES, TAGS, SOURCE, ADDED
    }

    private SkinFile() {}

    public static void write(SkinLibrary library, List<Skin> skins, Set<Detail> details, OutputStream to)
        throws IOException {
        Index index = new Index();
        Set<String> names = new HashSet<>();
        try (ZipOutputStream zip = new ZipOutputStream(to)) {
            for (Skin skin : skins) {
                Entry entry = new Entry();
                entry.name = details.contains(Detail.NAME) ? skin.name : null;
                entry.author = details.contains(Detail.AUTHOR) ? skin.author : null;
                entry.notes = details.contains(Detail.NOTES) ? skin.notes : null;
                entry.tags = details.contains(Detail.TAGS) ? skin.tags : null;
                entry.source = details.contains(Detail.SOURCE) ? skin.source : null;
                entry.added = details.contains(Detail.ADDED) ? skin.added : null;
                // without it the arms would look wrong, so it always comes along
                entry.slim = skin.slim;

                String name = toFileName(entry.name);
                String unique = name;
                for (int i = 2; !names.add(unique.toLowerCase(Locale.ROOT)); i++) {
                    unique = name + " " + i;
                }
                entry.file = "skins/" + unique + ".png";
                zip.putNextEntry(createEntry(entry.file));
                zip.write(java.nio.file.Files.readAllBytes(library.getFile(skin)));
                zip.closeEntry();
                index.skins.add(entry);
            }
            zip.putNextEntry(createEntry(INDEX));
            zip.write(Gsons.DEFAULT.toJson(index).getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
    }

    /**
     * Also reads any other zip with skins in it. Nothing is unpacked to the disk.
     *
     * @return the pictures and what is known about them. They are not checked yet.
     */
    public static Map<Skin, byte[]> read(InputStream from) throws IOException {
        Map<String, byte[]> pictures = new LinkedHashMap<>();
        Map<String, Entry> entries = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(from)) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.getName().equals(INDEX)) {
                    Index index = Gsons.DEFAULT.fromJson(
                        new String(readLimited(zip, 8 * SkinImage.MAX_BYTES), StandardCharsets.UTF_8), Index.class);
                    if (index != null && index.skins != null) {
                        index.skins.stream().filter(s -> s != null && s.file != null)
                            .forEach(s -> entries.put(s.file, s));
                    }
                } else if (entry.getName().toLowerCase(Locale.ROOT).endsWith(".png") && pictures.size() < MAX_SKINS) {
                    byte[] picture = readLimited(zip, SkinImage.MAX_BYTES);
                    if (picture != null) {
                        pictures.put(entry.getName(), picture);
                    }
                }
            }
        } catch (JsonParseException | IllegalArgumentException e) {
            throw new IOException("The file with the skins is broken", e);
        }

        Map<Skin, byte[]> skins = new LinkedHashMap<>();
        pictures.forEach((file, picture) -> {
            Entry entry = entries.get(file);
            Skin skin = new Skin();
            if (entry == null) {
                skin = null;
            } else {
                skin.name = entry.name;
                skin.slim = entry.slim;
                skin.author = entry.author;
                skin.notes = entry.notes;
                skin.tags = entry.tags == null ? new ArrayList<>() : entry.tags;
                skin.source = entry.source;
                skin.added = entry.added;
            }
            skins.put(skin == null ? withoutDetails(file, picture) : skin, picture);
        });
        return skins;
    }

    /**
     * Always with the same time, so that the same skins make the same file and sync has nothing to do
     */
    private static ZipEntry createEntry(String name) {
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(1_000_000_000_000L);
        return entry;
    }

    static Skin withoutDetails(String file, byte[] picture) {
        String name = file.substring(Math.max(file.lastIndexOf('/'), file.lastIndexOf('\\')) + 1);
        boolean slim = false;
        try {
            slim = SkinImage.isSlim(SkinImage.read(picture));
        } catch (IOException ignored) {
            // adding it says why it can't be used
        }
        return new Skin(name.replaceAll("(?i)\\.png$", ""), slim);
    }

    /**
     * @return null if there is more than that
     */
    public static byte[] readLimited(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        boolean tooMuch = false;
        for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
            tooMuch |= out.size() + read > max;
            if (tooMuch) {
                return null;
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /**
     * Without what Windows doesn't allow in names
     */
    public static String toFileName(String name) {
        String safe = name == null ? "" : name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "").replaceAll("[. ]+$", "").trim();
        return safe.isEmpty() ? "Skin" : safe.substring(0, Math.min(80, safe.length()));
    }

    /**
     * What skins.json in the file has in it
     */
    private static class Index {
        @SuppressWarnings("UnusedVariable") // for later launchers, written into the file
        int format = 1;
        List<Entry> skins = new ArrayList<>();
    }

    private static class Entry {
        String file;
        String name;
        boolean slim;
        String author;
        String notes;
        List<String> tags;
        String source;
        String added;
    }
}
