/*
 * ATLauncher - https://github.com/ATLauncher/ATLauncher
 * Copyright (C) 2013-2022 ATLauncher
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
package com.atlauncher.managers;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.atlauncher.FileSystem;
import com.atlauncher.data.Instance;
import com.atlauncher.sync.FileItem;
import com.atlauncher.sync.PackItem;
import com.atlauncher.sync.SettingsItem;
import com.atlauncher.sync.SyncApi;
import com.atlauncher.sync.SyncItem;
import com.atlauncher.sync.SyncRun;
import com.atlauncher.sync.SyncState;

import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.subjects.BehaviorSubject;

/**
 * Optional sync with our server. While it is off, this never connects to it.
 */
public final class SyncManager {
    public static final class Profile {
        public final String name;
        /**
         * Null if the user has none.
         */
        public final BufferedImage picture;

        Profile(String name, BufferedImage picture) {
            this.name = name;
            this.picture = picture;
        }
    }

    private static final BehaviorSubject<Optional<Profile>> PROFILE = BehaviorSubject.createDefault(Optional.empty());

    private static SyncState state;

    private SyncManager() {
    }

    public static synchronized SyncState getState() {
        if (state == null) {
            state = SyncState.load(FileSystem.SYNC);
        }
        return state;
    }

    public static boolean isConnected() {
        return getState().token != null;
    }

    /**
     * Who is signed in. Empty while sync is off or the server hasn't answered yet.
     */
    public static Observable<Optional<Profile>> getProfile() {
        return PROFILE;
    }

    public static SyncApi.Account loadAccount() throws IOException {
        SyncApi.Account account = getApi().getAccount();
        PROFILE.onNext(Optional.of(new Profile(account.name == null ? account.id : account.name,
            account.picture == null ? null : getApi().getPicture())));
        return account;
    }

    public static SyncApi getApi() {
        return new SyncApi(getState().token);
    }

    public static void connect(SyncApi.Connection connection) throws IOException {
        getState().disconnect();
        getState().token = connection.token;
        getState().save();
    }

    /**
     * Forgets the key on this computer. Everything on the server stays there.
     */
    public static void disconnect() throws IOException {
        getState().disconnect();
        PROFILE.onNext(Optional.empty());
        getState().save();
    }

    public static synchronized SyncRun sync() throws IOException {
        SyncRun run = new SyncRun(getApi(), getState(), FileSystem.TEMP);
        run.run(getItems(), SyncManager::createItem);
        getState().lastSync = System.currentTimeMillis();
        getState().save();
        return run;
    }

    public static Map<String, SyncRun.Remote> getRemotes() throws IOException {
        return SyncRun.getRemotes(getApi());
    }

    /**
     * @return if this is on this computer already, or gets there with the next sync
     */
    public static boolean isHere(String key) {
        return getItems().stream().anyMatch(item -> item.key.equals(key));
    }

    /**
     * @return if a file that is only on the server has a place on this computer
     */
    public static boolean canGet(String key) {
        try {
            return createItem(key) != null;
        } catch (InvalidPathException e) {
            // the sync tells the user that this name doesn't work here
            return true;
        }
    }

    /**
     * Makes the next sync download something that was deleted on this computer.
     */
    public static void wantAgain(String key) {
        getState().forget(key);
    }

    public static void download(SyncRun.Remote remote, Path target) throws IOException {
        new SyncRun(getApi(), getState(), FileSystem.TEMP).fetch(remote, target);
    }

    private static List<SyncItem> getItems() {
        List<SyncItem> items = new ArrayList<>();

        if (getState().kinds.contains("settings")) {
            items.add(new SettingsItem());
        }

        for (Instance instance : InstanceManager.getInstances()) {
            Path root = instance.getRoot();
            String folder = root.getFileName().toString();

            if (getState().kinds.contains("packs")) {
                items.add(new PackItem(instance));
            }
            if (getState().kinds.contains("worlds")) {
                getNames(root.resolve("saves"), true).forEach(name -> items.add(createFileItem(root, "worlds", folder, name)));
            }
            if (getState().kinds.contains("configs")) {
                items.add(createFileItem(root, "configs", folder, "config"));
                items.add(createFileItem(root, "configs", folder, "options.txt"));
            }
            if (getState().kinds.contains("screenshots")) {
                getNames(root.resolve("screenshots"), false)
                    .forEach(name -> items.add(createFileItem(root, "screenshots", folder, name)));
            }
        }

        items.removeIf(item -> !item.exists());
        return items;
    }

    /**
     * For something that is only on the server: files only have a place here if their instance is installed.
     */
    private static SyncItem createItem(String key) {
        List<String> names = SyncItem.decode(key);

        if (names == null || names.size() != 3 || !getState().kinds.contains(names.get(0))) {
            return null;
        }

        Optional<Instance> instance = InstanceManager.getInstances().stream()
            .filter(i -> i.getRoot().getFileName().toString().equals(names.get(1))).findFirst();
        return instance.map(i -> createFileItem(i.getRoot(), names.get(0), names.get(1), names.get(2))).orElse(null);
    }

    private static SyncItem createFileItem(Path root, String kind, String folder, String name) {
        switch (kind) {
            case "worlds":
                return new FileItem(root.resolve("saves").resolve(name), true, kind, folder, name);
            case "screenshots":
                return new FileItem(root.resolve("screenshots").resolve(name), false, kind, folder, name);
            case "configs":
                if (name.equals("config") || name.equals("options.txt")) {
                    return new FileItem(root.resolve(name), name.equals("config"), kind, folder, name);
                }
                return null;
            default:
                return null;
        }
    }

    private static List<String> getNames(Path folder, boolean folders) {
        List<String> names = new ArrayList<>();
        if (Files.isDirectory(folder)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder,
                path -> folders == Files.isDirectory(path) && !path.getFileName().toString().startsWith("."))) {
                stream.forEach(path -> names.add(path.getFileName().toString()));
            } catch (IOException e) {
                LogManager.logStackTrace("Failed to read " + folder, e, false);
            }
        }
        return names;
    }
}
