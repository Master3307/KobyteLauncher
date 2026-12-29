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

import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import org.mini2Dx.gettext.GetText;

/**
 * The names Minecraft has for the keys. Since 1.13 it writes them like "key.keyboard.left.shift", before that as
 * numbers.
 */
public final class Key {
    public static final String NONE = "key.keyboard.unknown";
    static final String OLD_NONE = "0";

    /**
     * The old numbers and the codes of Java by the name
     */
    private static final Map<String, int[]> KEYS = new LinkedHashMap<>();

    static {
        String[] rows = { "qwertyuiop", "asdfghjkl", "zxcvbnm" };
        int[] first = { 16, 30, 44 };
        for (int row = 0; row < rows.length; row++) {
            for (int i = 0; i < rows[row].length(); i++) {
                char letter = rows[row].charAt(i);
                add("" + letter, first[row] + i, Character.toUpperCase(letter));
            }
        }
        for (int digit = 0; digit <= 9; digit++) {
            add("" + digit, digit == 0 ? 11 : digit + 1, KeyEvent.VK_0 + digit);
        }
        for (int f = 1; f <= 12; f++) {
            add("f" + f, f <= 10 ? 58 + f : 76 + f, KeyEvent.VK_F1 + f - 1);
        }
        int[] numpad = { 82, 79, 80, 81, 75, 76, 77, 71, 72, 73 };
        for (int digit = 0; digit <= 9; digit++) {
            add("keypad." + digit, numpad[digit], KeyEvent.VK_NUMPAD0 + digit);
        }
        add("minus", 12, KeyEvent.VK_MINUS);
        add("equal", 13, KeyEvent.VK_EQUALS);
        add("backspace", 14, KeyEvent.VK_BACK_SPACE);
        add("tab", 15, KeyEvent.VK_TAB);
        add("left.bracket", 26, KeyEvent.VK_OPEN_BRACKET);
        add("right.bracket", 27, KeyEvent.VK_CLOSE_BRACKET);
        add("enter", 28, KeyEvent.VK_ENTER);
        add("left.control", 29, KeyEvent.VK_CONTROL);
        add("semicolon", 39, KeyEvent.VK_SEMICOLON);
        add("apostrophe", 40, KeyEvent.VK_QUOTE);
        add("grave.accent", 41, KeyEvent.VK_BACK_QUOTE);
        add("left.shift", 42, KeyEvent.VK_SHIFT);
        add("backslash", 43, KeyEvent.VK_BACK_SLASH);
        add("comma", 51, KeyEvent.VK_COMMA);
        add("period", 52, KeyEvent.VK_PERIOD);
        add("slash", 53, KeyEvent.VK_SLASH);
        add("right.shift", 54, 0);
        add("keypad.multiply", 55, KeyEvent.VK_MULTIPLY);
        add("left.alt", 56, KeyEvent.VK_ALT);
        add("space", 57, KeyEvent.VK_SPACE);
        add("caps.lock", 58, KeyEvent.VK_CAPS_LOCK);
        add("num.lock", 69, KeyEvent.VK_NUM_LOCK);
        add("scroll.lock", 70, KeyEvent.VK_SCROLL_LOCK);
        add("keypad.subtract", 74, KeyEvent.VK_SUBTRACT);
        add("keypad.add", 78, KeyEvent.VK_ADD);
        add("keypad.decimal", 83, KeyEvent.VK_DECIMAL);
        add("keypad.enter", 156, 0);
        add("right.control", 157, 0);
        add("keypad.divide", 181, KeyEvent.VK_DIVIDE);
        add("right.alt", 184, KeyEvent.VK_ALT_GRAPH);
        add("pause", 197, KeyEvent.VK_PAUSE);
        add("home", 199, KeyEvent.VK_HOME);
        add("up", 200, KeyEvent.VK_UP);
        add("page.up", 201, KeyEvent.VK_PAGE_UP);
        add("left", 203, KeyEvent.VK_LEFT);
        add("right", 205, KeyEvent.VK_RIGHT);
        add("end", 207, KeyEvent.VK_END);
        add("down", 208, KeyEvent.VK_DOWN);
        add("page.down", 209, KeyEvent.VK_PAGE_DOWN);
        add("insert", 210, KeyEvent.VK_INSERT);
        add("delete", 211, KeyEvent.VK_DELETE);
    }

    private Key() {
    }

    private static void add(String name, int old, int java) {
        KEYS.put("key.keyboard." + name, new int[] { old, java });
    }

    /**
     * @param value from the options, as a name or an old number
     * @return the new name, or the value itself if it isn't known
     */
    static String toName(String value) {
        if (!value.matches("-?\\d{1,9}")) {
            return value;
        }
        int number = Integer.parseInt(value);
        if (number == 0) {
            return NONE;
        }
        if (number < 0) {
            return "key.mouse." + (number == -100 ? "left" : number == -99 ? "right" : number == -98 ? "middle"
                : "" + (number + 101));
        }
        return KEYS.entrySet().stream().filter(key -> key.getValue()[0] == number).map(Map.Entry::getKey).findFirst()
            .orElse(value);
    }

    /**
     * The other way round, for Minecraft before 1.13
     */
    static String toOldNumber(String name) {
        if (name.startsWith("key.mouse.")) {
            String button = name.substring("key.mouse.".length());
            return button.equals("left") ? "-100" : button.equals("right") ? "-99" : button.equals("middle") ? "-98"
                : "" + (Integer.parseInt(button) - 101);
        }
        int[] key = KEYS.get(name);
        return key == null ? OLD_NONE : "" + key[0];
    }

    /**
     * @return null if Minecraft has no name for this key
     */
    @Nullable
    public static String fromEvent(KeyEvent e) {
        boolean isRight = e.getKeyLocation() == KeyEvent.KEY_LOCATION_RIGHT;
        int code = e.getKeyCode();
        if (isRight && (code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_CONTROL)) {
            return code == KeyEvent.VK_SHIFT ? "key.keyboard.right.shift" : "key.keyboard.right.control";
        }
        if (e.getKeyLocation() == KeyEvent.KEY_LOCATION_NUMPAD && code == KeyEvent.VK_ENTER) {
            return "key.keyboard.keypad.enter";
        }
        return KEYS.entrySet().stream().filter(key -> code != 0 && key.getValue()[1] == code).map(Map.Entry::getKey)
            .findFirst().map(Key::swapForLayout).orElse(null);
    }

    public static String fromEvent(MouseEvent e) {
        // Java counts the middle button before the right one
        return "key.mouse." + (e.getButton() == 1 ? "left" : e.getButton() == 2 ? "middle"
            : e.getButton() == 3 ? "right" : "" + e.getButton());
    }

    /**
     * What to show for a key, like "Left Shift"
     */
    static String describe(String name) {
        if (name.equals(NONE)) {
            return GetText.tr("None");
        }
        if (name.startsWith("key.mouse.")) {
            String button = name.substring("key.mouse.".length());
            return button.equals("left") ? GetText.tr("Left Mouse Button")
                : button.equals("right") ? GetText.tr("Right Mouse Button")
                    : button.equals("middle") ? GetText.tr("Middle Mouse Button")
                        // #. {0} is the number of a button on a mouse
                        : GetText.tr("Mouse Button {0}", button);
        }
        StringBuilder text = new StringBuilder();
        for (String word : swapForLayout(name).replace("key.keyboard.", "").split("\\.")) {
            text.append(text.length() == 0 ? "" : " ").append(word.substring(0, word.isEmpty() ? 0 : 1)
                .toUpperCase(Locale.ROOT)).append(word.substring(word.isEmpty() ? 0 : 1));
        }
        return text.toString();
    }

    /**
     * Minecraft means the place of a key on an American keyboard. On a German one, the key it calls "y" says Z.
     *
     * shortcut: knows only the letters that change places in these languages, and takes the computer's language for
     * the keyboard's. Java doesn't tell more.
     */
    private static String swapForLayout(String name) {
        Set<String> german = new HashSet<>(Arrays.asList("de", "cs", "sk", "hu", "hr", "sl"));
        String language = Locale.getDefault().getLanguage();
        String pairs = german.contains(language) ? "yz" : language.equals("fr") ? "aqzw" : "";
        for (int i = 0; i < pairs.length(); i += 2) {
            String left = "key.keyboard." + pairs.charAt(i);
            String right = "key.keyboard." + pairs.charAt(i + 1);
            if (name.equals(left) || name.equals(right)) {
                return name.equals(left) ? right : left;
            }
        }
        return name;
    }
}
