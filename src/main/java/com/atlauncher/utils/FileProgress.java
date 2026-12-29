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
package com.atlauncher.utils;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

import org.mini2Dx.gettext.GetText;

/**
 * Tells a window how far copying, packing, unpacking, deleting or downloading is.
 *
 * <p>The window follows a thread, and what works with files on this thread reports here. So nobody has to hand the
 * window through all methods in between, most of which are ATLauncher's. Without a window, nothing is counted.
 *
 * <p>If one step contains others, like copying a pack folder by folder, only the outer one is shown.
 */
public final class FileProgress implements AutoCloseable {
    /**
     * What is done with the files. Deleting counts files, all others bytes.
     */
    public enum Action {
        COPYING, PACKING, UNPACKING, DOWNLOADING, DELETING
    }

    /**
     * Shows the progress. Called on the thread that does the work.
     */
    public interface Listener {
        /**
         * @param percent below zero when the step is over
         */
        void show(double percent, String text);
    }

    /**
     * Shorter steps are not shown, because a bar that only flashes says nothing
     */
    static long showAfter = 500_000_000;
    static long interval = 100_000_000;
    private static final int BUFFER = 1 << 16;

    private static final Map<Thread, Listener> LISTENERS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<FileProgress> CURRENT = new ThreadLocal<>();

    /**
     * Null if nobody looks, or if this is part of another step
     */
    private final Listener listener;
    private final Action action;
    private final long total;
    private final long started = System.nanoTime();
    private long done;
    private long shown;

    private FileProgress(Listener listener, Action action, long total) {
        this.listener = listener;
        this.action = action;
        this.total = total;
    }

    /**
     * From now on, the listener hears what this thread does with files.
     */
    public static void follow(Thread thread, Listener listener) {
        LISTENERS.put(thread, listener);
    }

    public static void unfollow(Thread thread) {
        LISTENERS.remove(thread);
    }

    /**
     * Starts a step. Close it when it is over.
     *
     * @param total how many bytes or files it has, only asked for if somebody looks. Zero if that isn't known.
     */
    public static FileProgress start(Action action, LongSupplier total) {
        Listener listener = LISTENERS.get(Thread.currentThread());
        if (listener == null || CURRENT.get() != null) {
            return new FileProgress(null, action, 0);
        }
        FileProgress progress = new FileProgress(listener, action, total.getAsLong());
        CURRENT.set(progress);
        return progress;
    }

    /**
     * So much more is done of the step that runs on this thread. Ignored if that does something else.
     */
    public static void add(Action action, long amount) {
        FileProgress progress = CURRENT.get();
        if (progress == null || progress.action != action || progress.total <= 0) {
            return;
        }
        progress.done = Math.min(progress.total, progress.done + amount);
        long now = System.nanoTime();
        if (now - progress.started >= showAfter && now - progress.shown >= interval) {
            progress.shown = now;
            progress.listener.show(100.0 * progress.done / progress.total, progress.getText());
        }
    }

    /**
     * Counts what is read from the stream.
     */
    public static InputStream count(Action action, InputStream in) {
        return new FilterInputStream(in) {
            @Override
            public int read() throws IOException {
                int value = super.read();
                add(action, value < 0 ? 0 : 1);
                return value;
            }

            @Override
            public int read(byte[] buffer, int offset, int length) throws IOException {
                int read = super.read(buffer, offset, length);
                add(action, Math.max(0, read));
                return read;
            }
        };
    }

    /**
     * Copies a file into another, which is replaced.
     */
    public static void copy(Path from, Path to) throws IOException {
        try (InputStream in = count(Action.COPYING, Files.newInputStream(from));
            OutputStream out = Files.newOutputStream(to)) {
            byte[] buffer = new byte[BUFFER];
            int length;
            while ((length = in.read(buffer)) > 0) {
                out.write(buffer, 0, length);
            }
        }
    }

    /**
     * The size of a file, or of all files in a folder. What can't be read counts as empty.
     */
    public static long getSize(Path path) {
        return walk(path, file -> true)[0];
    }

    /**
     * @return the size and the number of all files that should be counted
     */
    static long[] walk(Path path, Predicate<Path> filter) {
        long[] result = new long[2];
        try {
            Files.walkFileTree(path, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                    if (filter.test(file)) {
                        result[0] += attributes.size();
                        result[1]++;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException e) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            // only for the bar, whoever works with the files reports the problem
        }
        return result;
    }

    private String getText() {
        if (action == Action.DELETING) {
            // #. {0} and {1} are numbers of files
            return GetText.tr("Deleted {0} of {1} files", done, total);
        }
        String size = formatSize(done);
        String all = formatSize(total);
        switch (action) {
            case PACKING:
                // #. {0} and {1} are sizes, like "97.2 MB of 236.8 MB"
                return GetText.tr("Packed {0} of {1}", size, all);
            case UNPACKING:
                // #. {0} and {1} are sizes, like "97.2 MB of 236.8 MB"
                return GetText.tr("Unpacked {0} of {1}", size, all);
            case DOWNLOADING:
                // #. {0} and {1} are sizes, like "97.2 MB of 236.8 MB"
                return GetText.tr("Downloaded {0} of {1}", size, all);
            default:
                // #. {0} and {1} are sizes, like "97.2 MB of 236.8 MB"
                return GetText.tr("Copied {0} of {1}", size, all);
        }
    }

    /**
     * Counted like disks are sold, not in steps of 1024.
     */
    public static String formatSize(long bytes) {
        if (bytes >= 1_000_000_000) {
            return String.format("%.1f GB", bytes / 1_000_000_000.0);
        }
        return bytes >= 100_000 ? String.format("%.1f MB", bytes / 1_000_000.0)
            : String.format("%d KB", (bytes + 999) / 1000);
    }

    @Override
    public void close() {
        if (listener == null) {
            return;
        }
        CURRENT.remove();
        if (shown != 0) {
            listener.show(-1, "");
        }
    }
}
