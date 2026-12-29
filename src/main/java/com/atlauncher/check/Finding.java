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

import java.awt.Window;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import com.atlauncher.gui.dialogs.ProgressDialog;

/**
 * Something that isn't right with a pack, and what can be done about it
 */
public final class Finding {
    /**
     * How bad it is, the worst first
     */
    public enum Kind {
        /**
         * The game doesn't start, crashes or loses something
         */
        PROBLEM,
        /**
         * It works, but could be better
         */
        HINT
    }

    /**
     * Runs beside Swing's thread
     */
    public interface Fix {
        /**
         * @throws IOException with a message for the user if it didn't work
         */
        void run(ProgressDialog<Void> progress) throws IOException;
    }

    /**
     * A button beside the finding
     */
    public static final class Action {
        public final String name;
        /**
         * Null if the button opens a window
         */
        @Nullable
        public final Fix fix;
        @Nullable
        public final Consumer<Window> window;
        /**
         * If "Fix All" does it too. Not for guesses.
         */
        public final boolean isSure;

        private Action(String name, @Nullable Fix fix, @Nullable Consumer<Window> window, boolean isSure) {
            this.name = name;
            this.fix = fix;
            this.window = window;
            this.isSure = isSure;
        }
    }

    public final Kind kind;
    public final String title;
    public final String text;
    public final List<Action> actions = new ArrayList<>();

    Finding(Kind kind, String title, String text) {
        this.kind = kind;
        this.title = title;
        this.text = text;
    }

    Finding fix(String name, Fix fix) {
        actions.add(new Action(name, fix, null, true));
        return this;
    }

    /**
     * Something that may help, but that the user should decide
     */
    Finding offer(String name, Fix fix) {
        actions.add(new Action(name, fix, null, false));
        return this;
    }

    Finding open(String name, Consumer<Window> window) {
        actions.add(new Action(name, null, window, false));
        return this;
    }

    /**
     * What "Fix All" does, null if the user has to decide
     */
    @Nullable
    public Action getSureAction() {
        return actions.stream().filter(action -> action.isSure).findFirst().orElse(null);
    }

    /**
     * For the log
     */
    @Override
    public String toString() {
        return title + ": " + text.replace('\n', ' ');
    }
}
