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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.Gsons;
import com.google.gson.JsonObject;

/**
 * Getting skins into the library and out again, their effects, and the model.
 */
public class SkinsTest {
    @TempDir
    Path folder;

    private SkinLibrary library;

    @BeforeEach
    public void createLibrary() {
        library = new SkinLibrary(folder.resolve("library"));
    }

    private static BufferedImage image(Color colour, boolean isSlim, int height) {
        BufferedImage image = new BufferedImage(64, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(colour);
        g.fillRect(0, 0, 32, 16);
        g.fillRect(0, 16, isSlim ? 54 : 56, 16);
        if (height == 64) {
            g.fillRect(16, 48, 32, 16);
        }
        g.dispose();
        return image;
    }

    private static byte[] png(Color colour, boolean isSlim) throws IOException {
        return SkinImage.write(image(colour, isSlim, 64));
    }

    @Test
    public void keepsNamesAndDoesNotTakeTheSameSkinTwice() throws IOException {
        Skin skin = library.add(png(Color.RED, true), new Skin("Red", true));
        skin.author = "Somebody";
        library.save();
        assertEquals("Red", library.add(png(Color.RED, true), new Skin("Again", false)).name);

        List<Skin> loaded = new SkinLibrary(folder.resolve("library")).getSkins();
        assertEquals(1, loaded.size());
        assertEquals("Somebody", loaded.get(0).author);
        assertTrue(loaded.get(0).slim);
    }

    @Test
    public void savesTheWornSkinOnceButNoDefaultOne() throws IOException {
        Path worn = folder.resolve("worn.png");
        Wardrobe.keepWornSkin(worn, "Player", library);
        try (InputStream steve = SkinsTest.class.getResourceAsStream("/assets/image/skins/default.png")) {
            Files.copy(steve, worn);
        }
        Wardrobe.keepWornSkin(worn, "Player", library);
        assertEquals(0, library.getSkins().size());

        Files.write(worn, png(Color.RED, true));
        Wardrobe.keepWornSkin(worn, "Player", library);
        Wardrobe.keepWornSkin(worn, "Player", library);
        assertEquals(1, library.getSkins().size());
        assertEquals("Player", library.getSkins().get(0).name);
        assertTrue(library.getSkins().get(0).slim);
    }

    @Test
    public void aBrokenListDoesNotLoseThePictures() throws IOException {
        library.add(png(Color.RED, false), new Skin("Red", false));
        Files.write(folder.resolve("library/skins.json"), "{oops".getBytes(StandardCharsets.UTF_8));
        assertEquals(1, new SkinLibrary(folder.resolve("library")).getSkins().size());
        assertTrue(Files.exists(folder.resolve("library/skins.json.broken")));
    }

    @Test
    public void paintingKeepsTheDetailsAndThePlace() throws IOException {
        Skin old = library.add(png(Color.RED, false), new Skin("Mine", false));
        library.add(png(Color.BLUE, false), new Skin("Other", false));
        Skin changed = library.replace(old, png(Color.GREEN, false));
        assertEquals(Arrays.asList("Other", "Mine"),
            Arrays.asList(library.getSkins().get(0).name, library.getSkins().get(1).name));
        assertFalse(Files.exists(library.getFile(old)));
        assertTrue(Files.exists(library.getFile(changed)));
    }

    @Test
    public void refusesWhatIsNoSkin() {
        assertThrows(IOException.class, () -> library.add("hello".getBytes(), new Skin("x", false)));
        assertThrows(IOException.class, () -> library.add(
            SkinImage.write(new BufferedImage(65, 64, BufferedImage.TYPE_INT_ARGB)), new Skin("x", false)));
        assertTrue(library.getSkins().isEmpty());
    }

    @Test
    public void sharesOnlyTheChosenDetails() throws IOException {
        Skin red = library.add(png(Color.RED, true), new Skin("A/B: red?", true));
        red.author = "Me";
        red.notes = "secret";
        red.tags = Arrays.asList("one", "two");
        Skin blue = library.add(png(Color.BLUE, false), new Skin("a/b: RED", false));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        SkinFile.write(library, Arrays.asList(red, blue),
            EnumSet.of(SkinFile.Detail.NAME, SkinFile.Detail.AUTHOR, SkinFile.Detail.TAGS), out);
        assertFalse(new String(out.toByteArray(), StandardCharsets.ISO_8859_1).contains("secret"));

        Map<Skin, byte[]> read = SkinFile.read(new ByteArrayInputStream(out.toByteArray()));
        assertEquals(2, read.size());
        Skin first = read.keySet().iterator().next();
        assertEquals("A/B: red?", first.name);
        assertEquals("Me", first.author);
        assertEquals(red.tags, first.tags);
        assertNull(first.notes);
        assertTrue(first.slim);

        Path file = folder.resolve("two" + SkinFile.EXTENSION);
        Files.write(file, out.toByteArray());
        SkinLibrary other = new SkinLibrary(folder.resolve("other"));
        SkinImport skins = new SkinImport(other);
        skins.addPath(file);
        assertEquals(2, other.getSkins().size());
        assertTrue(skins.getProblems().isEmpty());
    }

    @Test
    public void importsFoldersAndOtherLaunchers() throws IOException {
        Path prism = Files.createDirectories(folder.resolve("in/prism"));
        Files.write(prism.resolve("Cool One.png"), png(Color.RED, false));
        Files.write(prism.resolve("index.json"),
            "{\"skins\":[{\"name\":\"Cool One\",\"model\":\"SLIM\",\"url\":\"\"}],\"version\":1}".getBytes());
        Files.write(folder.resolve("in/plain.png"), png(Color.BLUE, true));
        Files.write(folder.resolve("in/screenshot.png"),
            SkinImage.write(new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB)));
        Files.write(folder.resolve("in/launcher_custom_skins.json"),
            ("{\"customSkins\":{\"skin_1\":{\"name\":\"From Mojang\",\"slim\":true,\"skinImage\":\"data:image/png;base64,"
                + Base64.getEncoder().encodeToString(png(Color.GREEN, true)) + "\"}},\"version\":1}").getBytes());

        SkinImport skins = new SkinImport(library);
        skins.addPath(folder.resolve("in"));
        assertEquals(3, skins.getAdded().size());
        assertTrue(skins.getProblems().isEmpty());
        for (Skin skin : library.getSkins()) {
            assertTrue(Arrays.asList("Cool One", "plain", "From Mojang").contains(skin.name), skin.name);
            assertTrue(skin.slim, skin.name);
        }

        skins.addPath(folder.resolve("in/screenshot.png"));
        assertEquals(Collections.singletonList("screenshot.png isn't a skin."), skins.getProblems());
    }

    @Test
    public void takesOnlyNewDownloads() throws IOException {
        Path old = folder.resolve("old.png");
        Files.write(old, png(Color.RED, false));
        Files.setLastModifiedTime(old, java.nio.file.attribute.FileTime.from(Instant.now().minusSeconds(600)));
        Files.write(folder.resolve("new.png"), png(Color.BLUE, false));
        SkinImport skins = new SkinImport(library);
        skins.addDownloads(folder, Instant.now().minusSeconds(60));
        assertEquals("new", skins.getAdded().get(0).name);
        assertEquals(1, skins.getAdded().size());
    }

    @Test
    public void leavesPagesForBrowsersToTheBrowser() {
        SkinImport skins = new SkinImport(library);
        skins.addLinks("https://namemc.com/skin/0123456789abcdef");
        assertEquals(1, skins.getBrowserLinks().size());
    }

    @Test
    public void readsWhatMinecraftsServerSays() throws IOException {
        String textures = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/ab\","
            + "\"metadata\":{\"model\":\"slim\"}},\"CAPE\":{\"url\":\"http://textures.minecraft.net/texture/cd\"}}}";
        PlayerTextures player = PlayerTextures.parse(Gsons.DEFAULT.fromJson(
            "{\"id\":\"00\",\"name\":\"X\",\"properties\":[{\"name\":\"textures\",\"value\":\""
                + Base64.getEncoder().encodeToString(textures.getBytes()) + "\"}]}", JsonObject.class));
        assertTrue(player.isSlim);
        assertTrue(player.capeUrl.endsWith("cd"));
    }

    @Test
    public void oldSkinsGetALeftSide() {
        BufferedImage old = image(Color.RED, false, 32);
        old.setRGB(4, 20, Color.BLUE.getRGB());
        BufferedImage modern = SkinImage.toModern(old);
        assertEquals(64, modern.getHeight());
        // the outer edge of the right leg's front becomes the outer edge of the left one's
        assertEquals(Color.BLUE.getRGB(), modern.getRGB(23, 52));
        assertFalse(SkinImage.isSlim(old));
    }

    @Test
    public void blinksAndGlows() {
        BufferedImage skin = image(Color.RED, false, 64);
        assertTrue(SkinEffects.getBlinking(skin).isEmpty());
        skin.setRGB(9, 12, Color.WHITE.getRGB());

        SkinEffects.addBlinking(skin, 5, 1);
        List<BufferedImage> frames = SkinEffects.getBlinking(skin);
        assertEquals(1, frames.size());
        assertEquals(Color.RED.getRGB(), frames.get(0).getRGB(9, 12));

        SkinEffects.toggleGlow(skin, Color.WHITE.getRGB());
        SkinEffects.toggleGlow(skin, Color.PINK.getRGB());
        SkinEffects.toggleGlow(skin, Color.PINK.getRGB());
        assertEquals(Collections.singleton(Color.WHITE.getRGB()), SkinEffects.getGlowing(skin));
        assertEquals(1, SkinEffects.getBlinking(skin).size());
        SkinEffects.removeBlinking(skin);
        assertTrue(SkinEffects.getBlinking(skin).isEmpty());
    }

    @Test
    public void theModelKnowsWhereTheFaceIs() {
        SkinModel model = new SkinModel();
        BufferedImage skin = image(Color.RED, false, 64);
        model.setSkin(skin, Collections.emptySet());
        model.yaw = 0;
        model.pitch = 0;
        model.draw(240, 380);
        // in the middle of the head
        int place = model.getPlace(121, 190 - 113);
        assertEquals(12, place % 64);
        assertEquals(12, place / 64);
        assertEquals(-1, model.getPlace(1, 1));

        model.yaw = Math.PI;
        model.draw(240, 380);
        assertEquals(28, model.getPlace(119, 190 - 113) % 64, 1);
    }

    @Test
    public void everyAnimationStaysInThePicture() {
        for (SkinModel.Animation animation : SkinModel.Animation.values()) {
            SkinModel model = new SkinModel();
            model.setSkin(image(Color.RED, false, 64), Collections.emptySet());
            model.animation = animation;
            for (double time = 0; time < 2; time += 0.1) {
                model.time = time;
                BufferedImage image = model.draw(240, 380);
                for (int x = 0; x < 240; x++) {
                    assertEquals(0, image.getRGB(x, 0) >>> 24, animation + " is cut off at the top");
                    assertEquals(0, image.getRGB(x, 379) >>> 24, animation + " is cut off at the bottom");
                }
            }
        }
    }

    @Test
    public void paintsOnlyWhereTheSkinIs() {
        SkinPainting painting = new SkinPainting(image(Color.RED, false, 64), false);
        assertFalse(painting.isUsed(0, 0));
        assertTrue(painting.isUsed(8, 0));
        assertTrue(painting.isUsed(54, 20));
        painting.setSlim(true);
        assertFalse(painting.isUsed(54, 20));

        painting.begin();
        painting.setPixel(0, 0, Color.BLUE.getRGB());
        painting.fill(8, 8, Color.BLUE.getRGB());
        assertEquals(Color.RED.getRGB(), painting.getImage().getRGB(0, 0));
        assertEquals(Color.BLUE.getRGB(), painting.getImage().getRGB(15, 15));
        // not over to the outer layer
        assertEquals(0, painting.getImage().getRGB(40, 8));
        painting.undo();
        assertEquals(Color.RED.getRGB(), painting.getImage().getRGB(15, 15));
        painting.redo();
        assertEquals(Color.BLUE.getRGB(), painting.getImage().getRGB(15, 15));
    }

    @Test
    public void findsSeenSkinsWithoutCapes(@TempDir Path seen) throws IOException {
        Files.createDirectories(seen.resolve("ab"));
        Files.write(seen.resolve("ab/skin"), SkinImage.write(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB)));
        Files.write(seen.resolve("ab/cape"), SkinImage.write(new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB)));
        Files.write(seen.resolve("ab/other"), new byte[] { 1, 2, 3 });
        List<SeenSkins.Seen> found = SeenSkins.find(Arrays.asList(seen, seen.resolve("missing")));
        assertEquals(1, found.size());
        assertEquals("skin", found.get(0).file.getFileName().toString());
    }
}
