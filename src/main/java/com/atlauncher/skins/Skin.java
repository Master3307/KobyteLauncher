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

import java.util.ArrayList;
import java.util.List;

/**
 * What the library knows about a skin besides its picture. Saved in skins.json, and in the files made for sharing.
 */
public class Skin {
    /**
     * The hash of its pixels, which is also the name of its file. So the same skin can't be there twice.
     */
    public String id;
    public String name;

    /**
     * Arms that are three instead of four pixels wide. Minecraft has to be told when uploading.
     */
    public boolean slim;
    public String author;
    public String notes;
    public List<String> tags = new ArrayList<>();

    /**
     * The link it came from
     */
    public String source;

    /**
     * The day it came into the library, like 2026-12-25
     */
    public String added;

    public Skin() {}

    public Skin(String name, boolean slim) {
        this.name = name;
        this.slim = slim;
    }

    /**
     * For the list, which jumps to the skin whose name is typed
     */
    @Override
    public String toString() {
        return name;
    }
}
