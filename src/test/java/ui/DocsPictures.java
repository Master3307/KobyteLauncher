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
package ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Random;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.imageio.ImageIO;
import javax.swing.JDialog;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.atlauncher.App;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.Instance;
import com.atlauncher.evnt.manager.ThemeManager;
import com.atlauncher.gui.LauncherFrame;
import com.atlauncher.gui.dialogs.EditModsDialog;
import com.atlauncher.gui.dialogs.InstanceExportDialog;
import com.atlauncher.gui.dialogs.InstanceSettingsDialog;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.skins.Skin;
import com.atlauncher.skins.SkinImage;
import com.atlauncher.skins.SkinLibrary;
import com.formdev.flatlaf.FlatLaf;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Takes the pictures for the website's documentation, each in Dark and Light. Everything in them is made up: the packs, mods
 * and skins are written into an empty folder first. Needs a display, and the internet for the list of Minecraft versions.
 * `pnpm pictures` in website/ starts it and saves the pictures there: they have to show the launcher as it is now.
 */
public class DocsPictures {
    private static final Path LAUNCHER = Paths.get(System.getProperty("docs.launcher", "build/docsLauncher"));
    private static final Path PICTURES = Paths.get(System.getProperty("docs.pictures", "build/docsPictures"));
    /** Twice as many pixels as the window has, so they are sharp on every screen. */
    private static final int SCALE = 2;

    private LauncherFrame frame;

    @Test
    @Tag("pictures")
    public void takeAll() throws Exception {
        // before anything of the launcher is used, which would settle on another folder
        App.workingDir = LAUNCHER;
        Files.createDirectories(PICTURES);
        writeInstance("Vanilla Friends", "1.16.4", "Our world with a few helpers", 34);
        writeInstance("Tiny Tech", "1.16.4", "Machines, trains and a lot of cogs", 12);
        writeInstance("Sky Gardens", "1.16.4", "Start on one small island", 3);
        writeOtherLauncher("PrismLauncher", "Autumn Valley", "1.20.1", "net.fabricmc.fabric-loader", "0.17.2");
        writeOtherLauncher("PrismLauncher", "Old Castle", "1.12.2", "net.minecraftforge", "14.23.5.2860");
        writeOtherLauncher("multimc", "Islands", "1.21.1", "net.neoforged", "21.1.200");
        writeServer();
        writeSettings();
        writeSkins();

        App.main(new String[] { "--skip-setup-dialog", "--disable-analytics", "--disable-error-reporting",
            "--skip-tray-integration", "--no-launcher-update", "--no-console", "--working-dir=" + LAUNCHER });
        for (int i = 0; i < 100 && frame == null; i++) {
            Thread.sleep(200);
            for (Window window : Window.getWindows()) {
                if (window instanceof LauncherFrame && window.isShowing()) {
                    frame = (LauncherFrame) window;
                }
            }
        }
        Thread.sleep(3000);

        for (String theme : new String[] { "Dark", "Light" }) {
            SwingUtilities.invokeAndWait(() -> {
                App.settings.theme = "com.atlauncher.themes." + theme;
                App.loadTheme(App.settings.theme);
                FlatLaf.updateUI();
                ThemeManager.post();
                frame.setSize(1200, 700);
            });
            takePages(theme.toLowerCase());
            takeWindows(theme.toLowerCase());
        }
    }

    private void takePages(String theme) throws Exception {
        takePage("instances", theme, UIConstants.LAUNCHER_INSTANCES_TAB);
        takePage("servers", theme, UIConstants.LAUNCHER_SERVERS_TAB);
        takePage("skins", theme, UIConstants.LAUNCHER_SKINS_TAB);
        takePage("tools", theme, UIConstants.LAUNCHER_TOOLS_TAB);
        takePage("create", theme, UIConstants.LAUNCHER_CREATE_PACK_TAB, "Create Or Import");
        takePage("other-launchers", theme, UIConstants.LAUNCHER_CREATE_PACK_TAB, "Other Launchers");
        takePage("settings-general", theme, UIConstants.LAUNCHER_SETTINGS_TAB, "General");
        takePage("settings-java", theme, UIConstants.LAUNCHER_SETTINGS_TAB, "Java/Minecraft");
        takePage("settings-backups", theme, UIConstants.LAUNCHER_SETTINGS_TAB, "Backups");
        takePage("settings-sync", theme, UIConstants.LAUNCHER_SETTINGS_TAB, "Sync");
    }

    private void takeWindows(String theme) throws Exception {
        Instance instance = InstanceManager.getInstances().stream().filter(i -> i.launcher.name.equals("Vanilla Friends"))
            .findFirst().get();
        takeWindow("edit-mods", theme, () -> new EditModsDialog(instance));
        takeWindow("export", theme, () -> new InstanceExportDialog(instance));
        takeWindow("commands", theme, () -> new InstanceSettingsDialog(instance), "Commands");
    }

    /** @param inner titles of the tabs to open within the page */
    private void takePage(String name, String theme, int tab, String... inner) throws Exception {
        SwingUtilities.invokeAndWait(() -> frame.tabbedPane.setSelectedIndex(tab));
        Thread.sleep(700);
        for (String title : inner) {
            SwingUtilities.invokeAndWait(() -> openTab(frame.tabbedPane.getSelectedComponent(), title));
            Thread.sleep(700);
        }
        SwingUtilities.invokeAndWait(() -> save(frame.getRootPane(), name + "-" + theme));
    }

    private void takeWindow(String name, String theme, Supplier<JDialog> create, String... inner) throws Exception {
        JDialog[] window = new JDialog[1];
        // it may block until it is closed
        SwingUtilities.invokeLater(() -> {
            window[0] = create.get();
            if (!window[0].isVisible()) {
                window[0].setVisible(true);
            }
        });
        // some show themselves while they are being made
        for (int i = 0; i < 30 && findDialog() == null; i++) {
            Thread.sleep(200);
        }
        Thread.sleep(900);
        JDialog open = findDialog();
        for (String title : inner) {
            SwingUtilities.invokeAndWait(() -> openTab(open.getContentPane(), title));
            Thread.sleep(500);
        }
        SwingUtilities.invokeAndWait(() -> {
            save(open.getRootPane(), name + "-" + theme);
            open.dispose();
        });
        Thread.sleep(300);
    }

    private static JDialog findDialog() {
        for (Window window : Window.getWindows()) {
            if (window instanceof JDialog && window.isShowing()) {
                return (JDialog) window;
            }
        }
        return null;
    }

    private static boolean openTab(Component component, String title) {
        if (component instanceof JTabbedPane) {
            JTabbedPane tabs = (JTabbedPane) component;
            for (int i = 0; i < tabs.getTabCount(); i++) {
                if (title.equals(tabs.getTitleAt(i))) {
                    tabs.setSelectedIndex(i);
                    return true;
                }
            }
        }
        if (component instanceof Container) {
            for (Component part : ((Container) component).getComponents()) {
                if (openTab(part, title)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void save(Component component, String name) {
        Dimension size = component.getSize();
        BufferedImage picture = new BufferedImage(size.width * SCALE, size.height * SCALE, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = picture.createGraphics();
        graphics.scale(SCALE, SCALE);
        component.paint(graphics);
        graphics.dispose();
        try {
            ImageIO.write(picture, "png", PICTURES.resolve(name + ".png").toFile());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    private static void writeInstance(String name, String minecraft, String description, int plays) throws IOException {
        Path folder = LAUNCHER.resolve("instances").resolve(name.replace(" ", ""));
        JsonObject instance = JsonParser.parseString(new String(Files.readAllBytes(Paths.get(
            "src/test/resources/mocks/launchermeta-mojang-com/" + minecraft + ".json")), StandardCharsets.UTF_8))
            .getAsJsonObject();
        JsonObject loader = new JsonObject();
        loader.addProperty("version", "0.17.2");
        loader.addProperty("rawVersion", "0.17.2");
        loader.addProperty("type", "Fabric");
        JsonObject launcher = new JsonObject();
        launcher.addProperty("name", name);
        launcher.addProperty("pack", "Minecraft");
        launcher.addProperty("description", description);
        launcher.addProperty("version", minecraft);
        launcher.addProperty("isPlayable", true);
        launcher.addProperty("enableEditingMods", true);
        launcher.addProperty("vanillaInstance", true);
        launcher.addProperty("numPlays", plays);
        launcher.add("loaderVersion", loader);
        JsonArray mods = new JsonArray();
        String[][] all = { { "Better Bridges", "2.4.0" }, { "Cosy Campfires", "1.1.3" }, { "Fast Leaves", "0.9.1" },
            { "Friendly Foxes", "3.0.2" }, { "Quiet Rain", "1.6.0" }, { "Tidy Chests", "5.2.1" } };
        for (String[] mod : all) {
            String id = mod[0].toLowerCase().replace(" ", "-");
            String file = id + "-" + mod[1] + ".jar";
            boolean isOff = id.equals("quiet-rain");
            Path jar = folder.resolve(isOff ? "disabledmods" : "mods").resolve(file);
            Files.createDirectories(jar.getParent());
            try (OutputStream out = Files.newOutputStream(jar); ZipOutputStream zip = new ZipOutputStream(out)) {
                zip.putNextEntry(new ZipEntry("fabric.mod.json"));
                zip.write(("{\"schemaVersion\":1,\"id\":\"" + id + "\",\"version\":\"" + mod[1] + "\",\"name\":\"" + mod[0]
                    + "\"}").getBytes(StandardCharsets.UTF_8));
            }
            JsonObject entry = new JsonObject();
            entry.addProperty("name", mod[0]);
            entry.addProperty("version", mod[1]);
            entry.addProperty("file", file);
            entry.addProperty("type", "mods");
            entry.addProperty("disabled", isOff);
            entry.addProperty("userAdded", true);
            mods.add(entry);
        }
        launcher.add("mods", mods);
        instance.add("launcher", launcher);
        write(folder.resolve("instance.json"), instance.toString());
        for (String part : new String[] { "config", "saves/Our World", "resourcepacks", "screenshots" }) {
            Files.createDirectories(folder.resolve(part));
        }
        write(folder.resolve("options.txt"), "lang:en_gb\n");
    }

    /** Prism Launcher and MultiMC save their instances in the same way. */
    private static void writeOtherLauncher(String launcher, String name, String minecraft, String loader, String version)
        throws IOException {
        Path folder = Paths.get(System.getProperty("user.home"), ".local/share", launcher, "instances", name);
        write(folder.resolve("instance.cfg"), "InstanceType=OneSix\nname=" + name + "\n");
        write(folder.resolve("mmc-pack.json"), "{\"formatVersion\":1,\"components\":[{\"uid\":\"net.minecraft\",\"version\":\""
            + minecraft + "\"},{\"uid\":\"" + loader + "\",\"version\":\"" + version + "\"}]}");
        Files.createDirectories(folder.resolve("minecraft/mods"));
    }

    private static void writeServer() throws IOException {
        JsonObject server = new JsonObject();
        server.addProperty("name", "Friday Server");
        server.addProperty("description", "Where we meet every week");
        server.addProperty("pack", "Minecraft");
        server.addProperty("vanillaInstance", true);
        server.addProperty("version", "1.16.4");
        server.addProperty("minecraftVersion", "1.16.4");
        write(LAUNCHER.resolve("servers/FridayServer/server.json"), server.toString());
    }

    private static void writeSettings() throws IOException {
        JsonObject settings = new JsonObject();
        settings.addProperty("firstTimeRun", false);
        settings.addProperty("maximumMemory", 4096);
        settings.addProperty("ignoreJavaOptionsWarning", true);
        settings.addProperty("rememberWindowSizePosition", false);
        write(LAUNCHER.resolve("configs/KobyteLauncher.json"), settings.toString());
    }

    /** A few plain skins: hair, face, shirt and trousers in one colour each, with a little noise. */
    private static void writeSkins() throws IOException {
        SkinLibrary library = new SkinLibrary(LAUNCHER.resolve("skins"));
        int[][] looks = { { 0x3B2A1E, 0xD9A066, 0xF57900, 0x3A3A3A }, { 0xB5651D, 0xF1C9A5, 0x2E7D6B, 0x23395B },
            { 0x22222A, 0x8D5A3B, 0x7A4FA3, 0x2B2B2B }, { 0xD8D8D8, 0xC98E68, 0x4A6FA5, 0x5B4636 },
            { 0x7A2E1F, 0xF3D0B5, 0x8FAE3C, 0x46505C } };
        String[] names = { "Orange Jumper", "Forest Walk", "Night Shift", "Grandpa", "Spring" };
        for (int i = 0; i < looks.length; i++) {
            library.add(SkinImage.write(paint(looks[i], i)), new Skin(names[i], false));
        }
    }

    private static BufferedImage paint(int[] look, int seed) {
        BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(seed);
        // head, body, right and left leg, right and left arm: where their unfolded sides are
        int[][] boxes = { { 0, 0, 32, 16, 1 }, { 16, 16, 24, 16, 2 }, { 0, 16, 16, 16, 3 }, { 16, 48, 16, 16, 3 },
            { 40, 16, 16, 16, 2 }, { 32, 48, 16, 16, 2 } };
        for (int[] box : boxes) {
            for (int x = box[0]; x < box[0] + box[2]; x++) {
                for (int y = box[1]; y < box[1] + box[3]; y++) {
                    int colour = look[box[4]];
                    boolean isHead = box[4] == 1;
                    boolean isFront = x >= 8 && x < 16;
                    if (isHead && (y < 10 || (!isFront && y < 14))) {
                        colour = look[0];
                    } else if (box[0] >= 32 && y % 32 >= 26) {
                        colour = look[1]; // hands
                    } else if (box[4] == 3 && y % 32 >= 28) {
                        colour = 0x202020; // shoes
                    }
                    Color base = new Color(colour);
                    int light = random.nextInt(15) - 7;
                    skin.setRGB(x, y, new Color(limit(base.getRed() + light), limit(base.getGreen() + light),
                        limit(base.getBlue() + light)).getRGB());
                }
            }
        }
        for (int x : new int[] { 9, 14 }) {
            skin.setRGB(x, 12, 0xFFFFFFFF);
            skin.setRGB(x == 9 ? 10 : 13, 12, 0xFF2B3A55);
        }
        skin.setRGB(11, 14, 0xFF8A4B3A);
        skin.setRGB(12, 14, 0xFF8A4B3A);
        return skin;
    }

    private static int limit(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
