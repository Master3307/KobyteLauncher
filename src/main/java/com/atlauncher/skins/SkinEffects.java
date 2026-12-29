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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Blinking eyes and glowing pixels, as the mod Entity Texture Features reads them from unused places of a skin. Without
 * the mod nobody sees them, and the skin looks normal.
 * <p>
 * The rules are in the mod's
 * <a href="https://github.com/Traben-0/Entity_Texture_Features/blob/master/.github/README-assets/SKIN_GUIDE.md">guide</a>.
 * Its coats, noses and enchanted pixels aren't shown here.
 */
public final class SkinEffects {
    /**
     * The numbers 1 to 8 are written as pixels in these colours
     */
    private static final int[] NUMBERS = { 0xFFFF00FF, 0xFF00FFFF, 0xFFFF0000, 0xFF00FF00, 0xFF7F4000, 0xFF0000FF,
        0xFFFF7F00, 0xFFFFFF22 };

    /**
     * The mod only looks at skins with this pattern: x, y, colour
     */
    private static final int[][] MARKER = {
        { 1, 16, 0xFFFF0000 }, { 0, 16, 0xFF7F0000 }, { 0, 17, 0xFFFF0000 },
        { 2, 16, 0xFF00FF00 }, { 3, 16, 0xFF007F00 }, { 3, 17, 0xFF00FF00 },
        { 0, 18, 0xFF0000FF }, { 0, 19, 0xFF00007F }, { 1, 19, 0xFF0000FF },
        { 3, 18, 0xFFFFFFFF }, { 2, 19, 0xFFFFFFFF }, { 3, 19, 0xFFFFFFFF },
    };

    /**
     * The four pixels in the pattern. If one has the number 1, the box with its place has the glowing colours.
     */
    private static final int[][] CHOICES = { { 1, 17 }, { 1, 18 }, { 2, 17 }, { 2, 18 } };
    private static final int BOX_X = 56;
    private static final int BOX_Y = 16;
    private static final int BOX_SIZE = 8;

    /**
     * Where the closed eyes are, below the head's place
     */
    private static final int EYES_X = 12;
    private static final int EYES_Y = 16;

    private SkinEffects() {}

    public static boolean hasEffects(BufferedImage skin) {
        if (skin.getHeight() != 64) {
            return false;
        }
        for (int[] pixel : MARKER) {
            // the last one is only looked at by nobody
            if (!(pixel[0] == 3 && pixel[1] == 19) && skin.getRGB(pixel[0], pixel[1]) != pixel[2]) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return the skin with closing and with closed eyes, or an empty list if it doesn't blink
     */
    public static List<BufferedImage> getBlinking(BufferedImage skin) {
        List<BufferedImage> frames = new ArrayList<>();
        if (!hasEffects(skin)) {
            return frames;
        }

        int kind = getNumber(skin.getRGB(52, 16));
        int row = Math.max(1, getNumber(skin.getRGB(52, 19)));
        switch (kind) {
            case 1:
                frames.add(withEyes(skin, 0, 0, 8, 1, 32));
                break;
            case 2:
                frames.add(withEyes(skin, 24, 0, 8, 1, 56));
                frames.add(withEyes(skin, 0, 0, 8, 1, 32));
                break;
            case 3:
                frames.add(withEyes(skin, EYES_X, EYES_Y, 1, row, -1));
                break;
            case 4:
                frames.add(withEyes(skin, EYES_X, EYES_Y + 2, 2, row, -1));
                frames.add(withEyes(skin, EYES_X, EYES_Y, 2, row, -1));
                break;
            case 5:
                frames.add(withEyes(skin, 36, EYES_Y, 4, row, -1));
                frames.add(withEyes(skin, EYES_X, EYES_Y, 4, row, -1));
                break;
            default:
        }
        return frames;
    }

    /**
     * @param row the line of the face where the eyes start, from 1
     * @param hatX where the outer layer for it is, or -1
     */
    private static BufferedImage withEyes(BufferedImage skin, int x, int y, int height, int row, int hatX) {
        BufferedImage frame = SkinImage.copy(skin);
        for (int dy = 0; dy < height && row - 1 + dy < 8; dy++) {
            for (int dx = 0; dx < 8; dx++) {
                frame.setRGB(8 + dx, 8 + row - 1 + dy, skin.getRGB(x + dx, y + dy));
                if (hatX != -1) {
                    frame.setRGB(40 + dx, 8 + row - 1 + dy, skin.getRGB(hatX + dx, y + dy));
                }
            }
        }
        return frame;
    }

    /**
     * @return every pixel in one of these colours glows
     */
    public static Set<Integer> getGlowing(BufferedImage skin) {
        Set<Integer> colours = new HashSet<>();
        if (!hasEffects(skin)) {
            return colours;
        }
        for (int i = 0; i < CHOICES.length; i++) {
            if (getNumber(skin.getRGB(CHOICES[i][0], CHOICES[i][1])) == 1) {
                for (int n = 0; n < BOX_SIZE * BOX_SIZE; n++) {
                    int colour = skin.getRGB(BOX_X + n % BOX_SIZE, BOX_Y + i * BOX_SIZE + n / BOX_SIZE);
                    if (colour >>> 24 != 0) {
                        colours.add(colour);
                    }
                }
                break;
            }
        }
        return colours;
    }

    /**
     * Makes all pixels of this colour glow, or stop glowing. The skin has to be 64x64.
     */
    public static void toggleGlow(BufferedImage skin, int colour) {
        if (colour >>> 24 == 0) {
            return;
        }
        Set<Integer> colours = getGlowing(skin);
        if (!colours.remove(colour)) {
            colours.add(colour);
        }
        addMarker(skin);

        int box = 0;
        for (int i = 0; i < CHOICES.length; i++) {
            if (getNumber(skin.getRGB(CHOICES[i][0], CHOICES[i][1])) == 1) {
                box = i;
                break;
            }
        }
        skin.setRGB(CHOICES[box][0], CHOICES[box][1], colours.isEmpty() ? 0 : NUMBERS[0]);
        Integer[] all = colours.toArray(new Integer[0]);
        for (int n = 0; n < BOX_SIZE * BOX_SIZE; n++) {
            skin.setRGB(BOX_X + n % BOX_SIZE, BOX_Y + box * BOX_SIZE + n / BOX_SIZE, n < all.length ? all[n] : 0);
        }
    }

    /**
     * Makes the skin blink. The closed eyes get the colours of the line above them, like a lid.
     *
     * @param row    the line of the face where the eyes start, from 2 to 8
     * @param height of the eyes, 1 or 2. The skin has to be 64x64.
     */
    public static void addBlinking(BufferedImage skin, int row, int height) {
        addMarker(skin);
        skin.setRGB(52, 16, NUMBERS[height == 1 ? 2 : 3]);
        skin.setRGB(52, 19, NUMBERS[row - 1]);
        for (int x = 0; x < 8; x++) {
            int lid = skin.getRGB(8 + x, 8 + row - 2);
            for (int y = 0; y < height; y++) {
                skin.setRGB(EYES_X + x, EYES_Y + y, lid);
            }
            if (height == 2) {
                // half closed: the lid above, the lower half of the eyes below
                skin.setRGB(EYES_X + x, EYES_Y + 2, lid);
                skin.setRGB(EYES_X + x, EYES_Y + 3, skin.getRGB(8 + x, 8 + row));
            }
        }
    }

    public static void removeBlinking(BufferedImage skin) {
        skin.setRGB(52, 16, 0);
        skin.setRGB(52, 19, 0);
    }

    private static void addMarker(BufferedImage skin) {
        if (!hasEffects(skin)) {
            // what is at the places of the choices could otherwise be taken for some
            for (int y = 16; y < 20; y++) {
                for (int x = 52; x < 56; x++) {
                    skin.setRGB(x, y, 0);
                }
            }
            for (int[] choice : CHOICES) {
                skin.setRGB(choice[0], choice[1], 0);
            }
        }
        for (int[] pixel : MARKER) {
            skin.setRGB(pixel[0], pixel[1], pixel[2]);
        }
    }

    private static int getNumber(int colour) {
        for (int i = 0; i < NUMBERS.length; i++) {
            if (NUMBERS[i] == colour) {
                return i + 1;
            }
        }
        return 0;
    }
}
