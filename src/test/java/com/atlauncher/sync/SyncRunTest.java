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
package com.atlauncher.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;

import com.atlauncher.skins.Skin;
import com.atlauncher.skins.SkinLibrary;
import com.atlauncher.utils.FileUtils;

/**
 * Syncs two made-up computers through a folder that stands in for the server.
 */
public class SyncRunTest {
    private interface Hook {
        void run(String path) throws IOException;
    }

    private static final class Server implements SyncStorage {
        final Map<String, byte[]> files = new TreeMap<>();
        final Map<String, Long> changed = new TreeMap<>();
        long time = 0;
        /**
         * Looks at the progress during an upload.
         */
        Runnable during = () -> {
        };
        Hook beforeGet = path -> {
        };

        @Override
        public List<StoredFile> list() {
            List<StoredFile> list = new ArrayList<>();
            files.forEach((path, content) -> {
                StoredFile file = new StoredFile();
                file.path = path;
                file.size = content.length;
                file.changed = changed.get(path);
                list.add(file);
            });
            return list;
        }

        @Override
        public void put(String path, Path file, long offset, long size, Sent sent) throws IOException {
            sent.accept(size / 2);
            during.run();
            sent.accept(size);
            files.put(path, Arrays.copyOfRange(Files.readAllBytes(file), (int) offset, (int) (offset + size)));
            changed.put(path, ++time);
        }

        @Override
        public void get(String path, OutputStream out) throws IOException {
            beforeGet.run(path);
            out.write(files.get(path));
        }

        @Override
        public void delete(String path) {
            files.remove(path);
        }
    }

    private final class Computer {
        final Path saves;
        final Path stateFile;

        Computer(String name) throws IOException {
            saves = Files.createDirectories(folder.resolve(name).resolve("saves"));
            stateFile = folder.resolve(name).resolve("sync.json");
        }

        SyncRun sync() throws IOException {
            return sync(new SyncProgress());
        }

        SyncRun sync(SyncProgress progress) throws IOException {
            List<SyncItem> items = new ArrayList<>();
            for (String world : saves.toFile().list()) {
                items.add(world(world));
            }

            // loaded again each time, like after a restart
            SyncRun run = new SyncRun(server, SyncState.load(stateFile), folder.resolve("temp"), progress, 100);
            run.run(items, key -> world(SyncItem.decode(key).get(1)));
            assertTrue(run.failed.isEmpty());
            return run;
        }

        FileItem world(String name) {
            return new FileItem(saves.resolve(name), true, "worlds", name);
        }

        void write(String world, String content) throws IOException {
            Files.createDirectories(saves.resolve(world).resolve("region"));
            Files.write(saves.resolve(world).resolve("region/r.mca"), content.getBytes(StandardCharsets.UTF_8));
        }

        String read(String world) throws IOException {
            return new String(Files.readAllBytes(saves.resolve(world).resolve("region/r.mca")),
                StandardCharsets.UTF_8);
        }
    }

    @TempDir
    Path folder;

    private final Server server = new Server();
    private Computer one;
    private Computer two;

    @BeforeEach
    public void setUp() throws IOException {
        one = new Computer("one");
        two = new Computer("two");
    }

    @Test
    public void testChangesReachTheOtherComputer() throws IOException {
        one.write("Größe 100% +a", "first");
        assertEquals(1, one.sync().uploaded);
        assertTrue(server.files.size() > 1, "should be split into parts");
        assertEquals(1, two.sync().downloaded);
        assertEquals("first", two.read("Größe 100% +a"));

        two.write("Größe 100% +a", "changed by two");
        assertEquals(1, two.sync().uploaded);
        assertEquals(1, one.sync().downloaded);
        assertEquals("changed by two", one.read("Größe 100% +a"));

        SyncRun nothing = one.sync();
        assertEquals(0, nothing.uploaded + nothing.downloaded + nothing.conflicts.size());
        assertEquals(1, SyncRun.getRemotes(server).values().iterator().next().versions.size());
    }

    @Test
    public void testBothAreKeptWhenBothChanged() throws IOException {
        one.write("World", "start");
        one.sync();
        two.sync();

        one.write("World", "changed by one");
        two.write("World", "changed by two!");
        one.sync();
        assertEquals(1, two.sync().conflicts.size());

        assertEquals("changed by two!", two.read("World"));
        assertEquals("changed by one", two.read("World (2)"));

        two.sync();
        one.sync();
        assertEquals("changed by two!", one.read("World"));
        assertEquals("changed by one", one.read("World (2)"));
    }

    @Test
    public void testBothAreKeptWhenUploadedAtTheSameTime() throws IOException {
        one.write("World", "from one");
        one.sync();
        Map<String, byte[]> fromOne = new TreeMap<>(server.files);

        // the second computer didn't see the first one's upload
        server.files.clear();
        two.write("World", "from the other");
        two.sync();
        server.files.putAll(fromOne);

        one.sync();
        assertEquals("from one", one.read("World"));
        assertEquals("from the other", one.read("World (2)"));
    }

    @Test
    public void testDeletedHereStaysOnTheServer() throws IOException {
        one.write("World", "start");
        one.sync();
        Files.delete(one.saves.resolve("World/region/r.mca"));
        Files.delete(one.saves.resolve("World/region"));
        Files.delete(one.saves.resolve("World"));

        one.sync();
        assertFalse(Files.exists(one.saves.resolve("World")));
        two.sync();
        assertEquals("start", two.read("World"));
    }

    @Test
    public void testUnfinishedUploadIsIgnored() throws IOException {
        one.write("World", "start");
        one.sync();
        String part = server.files.keySet().iterator().next();
        server.files.remove(part);

        assertEquals(0, two.sync().downloaded);
        one.sync();
        two.sync();
        assertEquals("start", two.read("World"));
    }

    @Test
    public void testProgressOnlyGoesForwardAndReachesTheEnd() throws IOException {
        one.write("A", "start");
        one.write("B", "start");
        SyncProgress up = new SyncProgress();
        List<Long> done = new ArrayList<>();
        server.during = () -> {
            assertEquals(SyncProgress.Step.UPLOADING, up.getStep());
            assertEquals(2, up.getCount());
            done.add(up.getDone());
        };
        one.sync(up);
        assertTrue(done.size() > 2);
        assertEquals(done.stream().sorted().collect(Collectors.toList()), done);
        assertEquals("worlds/B", up.getKey());
        assertEquals(2, up.getNumber());
        long stored = server.files.values().stream().mapToLong(file -> file.length).sum();
        assertEquals(stored, up.getTotal());
        assertEquals(stored, up.getDone());

        SyncProgress down = new SyncProgress();
        two.sync(down);
        assertEquals(SyncProgress.Step.DOWNLOADING, down.getStep());
        assertEquals(stored, down.getTotal());
        assertEquals(stored, down.getDone());

        SyncProgress nothing = new SyncProgress();
        one.sync(nothing);
        assertEquals(0, nothing.getCount());

        // the other version is downloaded first, then ours is uploaded
        one.write("A", "changed by one");
        two.write("A", "changed by two!");
        server.during = () -> {
        };
        one.sync();
        SyncProgress both = new SyncProgress();
        two.sync(both);
        assertEquals(both.getTotal(), both.getDone());
    }

    @Test
    public void testStoppedSyncGoesOnNextTime() throws IOException {
        one.write("A", "start");
        one.write("B", "start");
        SyncProgress progress = new SyncProgress();
        server.during = () -> {
            if ("worlds/B".equals(progress.getKey())) {
                progress.cancel();
            }
        };
        assertEquals(1, one.sync(progress).uploaded);
        assertTrue(server.files.keySet().stream().allMatch(path -> path.startsWith("worlds/A/")));

        server.during = () -> {
        };
        assertEquals(1, one.sync().uploaded);
        assertEquals(2, two.sync().downloaded);
        assertEquals("start", two.read("B"));
    }

    /**
     * The launcher stays usable while it syncs, so the files can change at any time.
     */
    @Test
    public void testChangesDuringTheSyncAreNotLost() throws IOException {
        for (String name : new String[] { "A", "B" }) {
            one.write(name, "start");
        }
        one.sync();
        two.sync();
        one.write("A", "changed by one");
        one.write("B", "changed by one");
        one.sync();

        server.beforeGet = path -> {
            server.beforeGet = other -> {
            };
            // while A is downloaded, the user plays it and deletes B
            two.write("A", "played meanwhile");
            FileUtils.deleteDirectory(two.saves.resolve("B"));
        };
        SyncRun run = new SyncRun(server, SyncState.load(two.stateFile), folder.resolve("temp"), new SyncProgress(),
            100);
        run.run(Arrays.asList(two.world("A"), two.world("B")), key -> null);
        assertEquals(Arrays.asList("worlds/A"), run.failed);
        assertEquals("played meanwhile", two.read("A"));
        assertFalse(Files.exists(two.saves.resolve("B")));

        // the next one keeps both
        assertEquals(1, two.sync().conflicts.size());
        assertEquals("played meanwhile", two.read("A"));
        assertEquals("changed by one", two.read("A (2)"));
    }

    @Test
    public void testImpossibleNameDoesNotStopTheOthers() throws IOException {
        one.write("A", "start");
        one.write("What", "start");
        one.sync();

        SyncRun run = new SyncRun(server, SyncState.load(two.stateFile), folder.resolve("temp"), new SyncProgress(),
            100);
        run.run(new ArrayList<>(), key -> {
            if (key.equals("worlds/A")) {
                throw new InvalidPathException("A?", "Illegal char");
            }
            return two.world(SyncItem.decode(key).get(1));
        });
        assertEquals(Arrays.asList("worlds/A"), run.failed);
        assertEquals("start", two.read("What"));
    }

    /**
     * Skins are one item. After a change on both sides they have all skins, and a deleted one is gone on both.
     */
    @Test
    public void testSkinsAreMergedAndDeletedEverywhere(@TempDir Path folder) throws IOException {
        SkinLibrary first = new SkinLibrary(folder.resolve("first"));
        SkinLibrary second = new SkinLibrary(folder.resolve("second"));
        first.add(createSkin(1), new Skin("One", true));
        second.add(createSkin(2), new Skin("Two", false));
        Path file = folder.resolve("file");

        new SkinsItem(first).write(file, new SyncProgress());
        assertTrue(new SkinsItem(second).keepBoth(file));
        assertEquals(Arrays.asList("One", "Two"),
            second.getSkins().stream().map(skin -> skin.name).collect(Collectors.toList()));
        assertTrue(second.getSkins().get(0).slim);

        second.remove(second.getSkins().subList(0, 1));
        new SkinsItem(second).write(file, new SyncProgress());
        new SkinsItem(first).read(file);
        assertEquals(new SkinsItem(second).getFingerprint(), new SkinsItem(first).getFingerprint());
        assertEquals("Two", first.getSkins().get(0).name);
        assertEquals(1, first.getSkins().size());

        // what comes from the server is never trusted to be a library
        Files.write(file, new byte[] { 1, 2, 3 });
        assertThrows(IOException.class, () -> new SkinsItem(first).read(file));
        assertEquals(1, first.getSkins().size());
    }

    private static byte[] createSkin(int colour) throws IOException {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(8, 8, 0xFF000000 | colour);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    public void testNamesFromTheServerCantLeaveTheirFolder() {
        for (String key : new String[] { "worlds/..", "worlds/%2E%2E", "worlds/a%2Fb", "worlds/a%5Cb", "worlds/",
            "worlds/C%3Afile", "worlds/%zz" }) {
            assertNull(SyncItem.decode(key), key);
        }
        assertEquals(Arrays.asList("worlds", "a b."), SyncItem.decode("worlds/" + SyncItem.encode("a b.")));
    }
}
