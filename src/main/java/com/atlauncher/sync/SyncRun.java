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

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.Hashing;

/**
 * Compares this computer with the server and copies what is missing or changed.
 *
 * On the server an item is one or more files called "key/hash-part-parts". The hash of the content makes sure that a
 * version is only used once all its parts are there, and that parts of two versions never get mixed.
 */
public final class SyncRun {
    /**
     * Cloudflare refuses uploads over 100 MB, and our server those over 95 MB.
     */
    private static final long PART_SIZE = 90_000_000;
    /**
     * The key, the hash of the whole content, the number of this part and how many there are.
     */
    private static final Pattern PART = Pattern.compile("(.+)/([0-9a-f]{64})-(\\d{1,5})-(\\d{1,5})");

    /**
     * An item on the server.
     */
    public static final class Remote {
        public final String key;
        /**
         * Newest first. More than one means that two computers uploaded at the same time.
         */
        final List<Version> versions = new ArrayList<>();
        /**
         * Everything there is, with leftovers of uploads that were cut off.
         */
        final List<String> paths = new ArrayList<>();
        public long size;

        Remote(String key) {
            this.key = key;
        }

        Version getNewest() {
            return versions.isEmpty() ? null : versions.get(0);
        }

        /**
         * @return if a complete version with this hash is on the server
         */
        boolean has(String hash) {
            return versions.stream().anyMatch(version -> version.hash.equals(hash));
        }
    }

    /**
     * One content of an item, which can be in several parts.
     */
    static final class Version {
        final String hash;
        /**
         * The number of each part and its path on the server, in order.
         */
        final Map<Integer, String> parts = new TreeMap<>();
        /**
         * When its last part was uploaded, in milliseconds.
         */
        long changed;
        long size;

        Version(String hash) {
            this.hash = hash;
        }
    }

    private enum Action {
        NOTHING, UPLOAD, DOWNLOAD
    }

    /**
     * How many items were really sent, without those the server had already.
     */
    public int uploaded = 0;
    public int downloaded = 0;
    /**
     * Items that two computers had changed.
     */
    public final List<String> conflicts = new ArrayList<>();
    /**
     * Items that couldn't be synced. The log says why.
     */
    public final List<String> failed = new ArrayList<>();

    private final SyncStorage storage;
    private final SyncState state;
    /**
     * Where contents are kept while they are copied.
     */
    private final Path temp;
    private final SyncProgress progress;
    private final long partSize;
    /**
     * What was on this computer when the sync started.
     */
    private final Set<String> here = new HashSet<>();

    public SyncRun(SyncStorage storage, SyncState state, Path temp, SyncProgress progress) {
        this(storage, state, temp, progress, PART_SIZE);
    }

    /**
     * Only for tests, which use small parts.
     */
    SyncRun(SyncStorage storage, SyncState state, Path temp, SyncProgress progress, long partSize) {
        this.storage = storage;
        this.state = state;
        this.temp = temp;
        this.progress = progress;
        this.partSize = partSize;
    }

    /**
     * Sorts the server's files into items and versions. Names this launcher didn't make are left out.
     */
    public static Map<String, Remote> getRemotes(SyncStorage storage) throws IOException {
        Map<String, Remote> remotes = new TreeMap<>();
        Map<String, Version> versions = new HashMap<>();
        Map<String, Integer> partCounts = new HashMap<>();

        for (SyncStorage.StoredFile file : storage.list()) {
            Matcher matcher = PART.matcher(file.path);
            if (!matcher.matches() || SyncItem.decode(matcher.group(1)) == null) {
                continue;
            }

            Remote remote = remotes.computeIfAbsent(matcher.group(1), Remote::new);
            remote.paths.add(file.path);
            remote.size += file.size;

            String id = matcher.group(1) + "/" + matcher.group(2) + "/" + matcher.group(4);
            Version version = versions.computeIfAbsent(id, i -> new Version(matcher.group(2)));
            version.parts.put(Integer.parseInt(matcher.group(3)), file.path);
            version.changed = Math.max(version.changed, file.changed);
            version.size += file.size;
            partCounts.put(id, Integer.parseInt(matcher.group(4)));
            if (version.parts.size() == partCounts.get(id)) {
                remote.versions.add(version);
            }
        }

        remotes.values()
            .forEach(remote -> remote.versions.sort(Comparator.comparingLong((Version v) -> v.changed).reversed()));
        return remotes;
    }

    /**
     * Copies until everything is the same or the user stops it, see {@link SyncProgress#cancel()}.
     *
     * @param items what is on this computer, of the kinds the user chose
     * @param create makes the item for something that is only on the server, or null if it has no place here
     */
    public void run(Collection<? extends SyncItem> items, Function<String, SyncItem> create) throws IOException {
        Map<String, Remote> remotes = getRemotes(storage);
        Map<String, SyncItem> all = new TreeMap<>();
        items.forEach(item -> {
            all.put(item.key, item);
            here.add(item.key);
        });

        for (String key : remotes.keySet()) {
            // what this computer once had was deleted here on purpose
            if (!all.containsKey(key) && !state.known.containsKey(key)) {
                try {
                    SyncItem item = create.apply(key);
                    if (item != null) {
                        all.put(key, item);
                    }
                } catch (InvalidPathException e) {
                    // a name from Linux or macOS that Windows can't have, like "What?"
                    LogManager.warn("Can't sync " + key + " to this computer: " + e.getReason());
                    failed.add(key);
                }
            }
        }

        // looks at everything first, so that the user sees how much there is to do
        Map<SyncItem, Long> sizes = new LinkedHashMap<>();
        for (SyncItem item : all.values()) {
            Remote remote = remotes.getOrDefault(item.key, new Remote(item.key));
            try {
                Action action = decide(item, remote, getFingerprint(item));
                if (action != Action.NOTHING) {
                    sizes.put(item, action == Action.DOWNLOAD ? remote.getNewest().size : item.getSize());
                }
            } catch (IOException | RuntimeException e) {
                // fails again below, which tells the user
                sizes.put(item, 0L);
            }
        }
        progress.plan(sizes.size(), sizes.values().stream().mapToLong(size -> size).sum());

        Files.createDirectories(temp);
        for (SyncItem item : sizes.keySet()) {
            if (progress.isCancelled()) {
                return;
            }
            progress.next(item.key, sizes.get(item));
            try {
                sync(item, remotes.getOrDefault(item.key, new Remote(item.key)));
            } catch (IOException | RuntimeException e) {
                if (progress.isCancelled()) {
                    return;
                }
                if (e instanceof SyncApi.SyncException && !((SyncApi.SyncException) e).isAboutOneFile()) {
                    throw e;
                }
                LogManager.logStackTrace("Failed to sync " + item.key, e, false);
                failed.add(item.key);
            } finally {
                state.save();
            }
        }
    }

    /**
     * Decides what happens to one item. Whether a side changed is told by what both had in common last time, so clocks
     * that are wrong don't matter.
     *
     * @param fingerprint of the item on this computer, or null if it isn't here
     */
    private Action decide(SyncItem item, Remote remote, String fingerprint) {
        Version newest = remote.getNewest();
        if (fingerprint == null) {
            return newest == null ? Action.NOTHING : Action.DOWNLOAD;
        }

        SyncState.Known known = state.known.get(item.key);
        boolean changedHere = known == null || !known.fingerprint.equals(fingerprint);
        boolean changedThere = isChangedThere(item, newest);

        if (!changedHere && newest != null && !changedThere) {
            return Action.NOTHING;
        }

        // its own version is still there next to a newer one, so the other computer didn't know about it
        boolean uploadedAtOnce = changedThere && known != null && remote.has(known.version);
        return changedThere && !changedHere && !uploadedAtOnce ? Action.DOWNLOAD : Action.UPLOAD;
    }

    /**
     * @return null if the item isn't on this computer
     */
    private static String getFingerprint(SyncItem item) throws IOException {
        return item.exists() ? item.getFingerprint() : null;
    }

    private boolean isChangedThere(SyncItem item, Version newest) {
        SyncState.Known known = state.known.get(item.key);
        return newest != null && (known == null || !known.version.equals(newest.hash));
    }

    /**
     * Copies one item. It decides again, because the item can have changed since the sync started.
     */
    private void sync(SyncItem item, Remote remote) throws IOException {
        Version newest = remote.getNewest();
        String fingerprint = getFingerprint(item);
        if (fingerprint == null && here.contains(item.key)) {
            // the user deleted it since the sync started, and doesn't want it back
            return;
        }
        Action action = decide(item, remote, fingerprint);

        if (action == Action.DOWNLOAD) {
            download(item, newest, fingerprint);
        }
        if (action != Action.UPLOAD) {
            return;
        }

        Path content = temp.resolve("sync-upload");
        Path other = temp.resolve("sync-download");
        try {
            item.write(content, progress);
            String hash = Hashing.sha256(content).toString();
            long size = Files.size(content);
            long fetched = 0;
            progress.setSize(size);

            if (isChangedThere(item, newest) && !hash.equals(newest.hash)) {
                fetched = newest.size;
                progress.setSize(fetched + size);
                fetch(newest, other);
                boolean keepsOurs = item.keepBoth(other);
                conflicts.add(item.key);
                if (!keepsOurs) {
                    state.known.put(item.key, new SyncState.Known(newest.hash, item.getFingerprint()));
                    return;
                }
            }

            upload(item.key, content, hash, remote, fetched);
            state.known.put(item.key, new SyncState.Known(hash, fingerprint));
        } finally {
            Files.deleteIfExists(content);
            Files.deleteIfExists(other);
        }
    }

    /**
     * Sends the parts the server doesn't have yet, then deletes everything older. In this order, there is always a
     * complete version.
     *
     * @param fetched how much was downloaded for this item before, for the progress
     */
    private void upload(String key, Path content, String hash, Remote remote, long fetched) throws IOException {
        progress.setStep(SyncProgress.Step.UPLOADING);
        long size = Files.size(content);
        long parts = Math.max(1, (size + partSize - 1) / partSize);
        List<String> names = new ArrayList<>();
        boolean isNew = false;

        for (long part = 1; part <= parts; part++) {
            String name = key + "/" + hash + "-" + part + "-" + parts;
            names.add(name);
            long offset = (part - 1) * partSize;
            progress.setMoved(fetched + offset);
            if (!remote.paths.contains(name)) {
                storage.put(name, content, offset, Math.min(partSize, size - offset),
                    sent -> progress.setMoved(fetched + offset + sent));
                isNew = true;
            }
        }
        uploaded += isNew ? 1 : 0;

        for (String old : remote.paths) {
            if (!names.contains(old)) {
                storage.delete(old);
            }
        }
    }

    /**
     * Replaces the item on this computer with a version from the server.
     *
     * @param fingerprint of what will be replaced, or null if there is nothing yet
     */
    private void download(SyncItem item, Version version, String fingerprint) throws IOException {
        Path content = temp.resolve("sync-download");
        try {
            fetch(version, content);
            if (!Objects.equals(fingerprint, getFingerprint(item))) {
                // the next sync sees that both sides changed, and keeps both
                throw new IOException(item.key + " was changed while the other version was downloaded");
            }
            item.read(content);
            state.known.put(item.key, new SyncState.Known(version.hash, item.getFingerprint()));
            downloaded++;
        } finally {
            Files.deleteIfExists(content);
        }
    }

    /**
     * Copies the newest version into a file, without changing anything on this computer.
     */
    public void fetch(Remote remote, Path target) throws IOException {
        if (remote.getNewest() == null) {
            throw new IOException("The upload of " + remote.key + " isn't complete");
        }
        fetch(remote.getNewest(), target);
    }

    /**
     * Puts the parts together and checks that the result is what was uploaded.
     */
    private void fetch(Version version, Path target) throws IOException {
        progress.setStep(SyncProgress.Step.DOWNLOADING);
        try (OutputStream out = new FilterOutputStream(Files.newOutputStream(target)) {
            private long received = 0;

            @Override
            public void write(byte[] bytes, int offset, int length) throws IOException {
                out.write(bytes, offset, length);
                received += length;
                progress.setMoved(received);
            }
        }) {
            for (String part : version.parts.values()) {
                storage.get(part, out);
            }
        }

        if (!Hashing.sha256(target).toString().equals(version.hash)) {
            throw new IOException("The download is broken");
        }
    }

    /**
     * Deletes an item from the server, with all its versions. Copies on computers stay.
     */
    public static void delete(SyncStorage storage, Remote remote) throws IOException {
        for (String path : remote.paths) {
            storage.delete(path);
        }
    }
}
