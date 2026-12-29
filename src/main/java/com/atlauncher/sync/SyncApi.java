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

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import javax.imageio.ImageIO;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.Gsons;
import com.atlauncher.Network;
import com.atlauncher.constants.Constants;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.BufferedSink;

/**
 * Talks to server/sync.mjs.
 */
public final class SyncApi implements SyncStorage {
    public static final class Account {
        public String id;
        public String name;
        /**
         * Null without a picture, otherwise it changes with it.
         */
        public String picture;
        /**
         * 0 if there is no limit.
         */
        public long quota;
        public long used;
        public List<Device> devices;
    }

    public static final class Device {
        public String id;
        public String name;
        public long seen;
        public boolean current;
    }

    /**
     * What the server answers when this computer gets connected.
     */
    public static final class Connection {
        public String token;
        public String recoveryKey;
    }

    private static final class Files {
        List<StoredFile> files;
    }

    /**
     * The message is made for the user.
     */
    public static final class SyncException extends IOException {
        public final String error;

        SyncException(String error, String message) {
            super(message);
            this.error = error;
        }

        /**
         * @return if this computer was removed on another one, or everything was deleted
         */
        public boolean isSignedOut() {
            return "signed-out".equals(error);
        }

        /**
         * @return if other files can still be synced
         */
        boolean isAboutOneFile() {
            return Arrays.asList("bad-path", "secret", "program", "too-large", "not-found").contains(error);
        }
    }

    /**
     * The key to the account, or null for the calls that sign in.
     */
    private final String token;

    /**
     * @param token the key from an earlier {@link Connection}, or null to sign in first
     */
    public SyncApi(String token) {
        this.token = token;
    }

    /**
     * Makes a new account. Only this answer and that of {@link #recover} have a recovery key.
     *
     * @param device the name other computers see in the list of connected ones
     */
    public static Connection createAccount(String name, String password, String device) throws IOException {
        return new SyncApi(null).post("account", Connection.class, "name", name, "password", password, "device",
            device);
    }

    /**
     * Connects this computer to an account that is there already.
     */
    public static Connection signIn(String name, String password, String device) throws IOException {
        return new SyncApi(null).post("sign-in", Connection.class, "name", name, "password", password, "device",
            device);
    }

    /**
     * Sets a new password and signs out all other computers. The answer has a new recovery key.
     */
    public static Connection recover(String recoveryKey, String password, String device) throws IOException {
        return new SyncApi(null).post("recover", Connection.class, "recoveryKey", recoveryKey, "password", password,
            "device", device);
    }

    /**
     * Connects this computer with the short code that another connected computer shows, which works once.
     */
    public static Connection useLinkCode(String code, String device) throws IOException {
        return new SyncApi(null).post("link/use", Connection.class, "code", code, "device", device);
    }

    /**
     * Connects this computer with a code from the website. See {@link BrowserSignIn} for how it gets here.
     *
     * @param secret what only this launcher knows; the server refuses the code without it
     */
    static Connection useBrowserCode(String code, String secret, String device) throws IOException {
        return new SyncApi(null).post("link/use", Connection.class, "code", code, "secret", secret, "device", device);
    }

    /**
     * The name, the used space and the connected computers.
     */
    public Account getAccount() throws IOException {
        return read(request("account").build(), Account.class);
    }

    /**
     * The profile picture. Only ask for it if {@link Account#picture} says that there is one.
     */
    public BufferedImage getPicture() throws IOException {
        try (Response response = send(request("picture").build())) {
            return ImageIO.read(response.body().byteStream());
        }
    }

    /**
     * A short code that connects one more computer, see {@link #useLinkCode}.
     */
    public String createLinkCode() throws IOException {
        return post("link", JsonObject.class).get("code").getAsString();
    }

    /**
     * Changes what a computer is called in the list, so that two of the same kind can be told apart.
     *
     * @param id from {@link Device#id}
     */
    public void renameDevice(String id, String name) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("name", name);
        read(request("devices/" + id).put(RequestBody.create(body.toString(), MediaType.get("application/json")))
            .build(), JsonObject.class);
    }

    /**
     * Signs a computer out, which can be this one.
     *
     * @param id from {@link Device#id}
     */
    public void removeDevice(String id) throws IOException {
        read(request("devices/" + id).delete().build(), JsonObject.class);
    }

    /**
     * Deletes the account with all its files at once. There is no backup.
     */
    public void deleteEverything() throws IOException {
        post("delete", JsonObject.class, "confirm", "DELETE");
    }

    @Override
    public List<StoredFile> list() throws IOException {
        return read(request("files").build(), Files.class).files;
    }

    @Override
    public void put(String path, Path file, long offset, long size, Sent sent) throws IOException {
        RequestBody body = new RequestBody() {
            @Override
            public MediaType contentType() {
                return MediaType.get("application/octet-stream");
            }

            @Override
            public long contentLength() {
                return size;
            }

            @Override
            public void writeTo(BufferedSink sink) throws IOException {
                try (FileChannel channel = FileChannel.open(file)) {
                    long done = 0;
                    while (done < size) {
                        long now = channel.transferTo(offset + done, Math.min(size - done, 1 << 18), sink);
                        if (now <= 0) {
                            throw new IOException(file + " got smaller while it was uploaded");
                        }
                        done += now;
                        sent.accept(done);
                    }
                }
            }
        };

        read(request("files/" + path).put(body).build(), JsonObject.class);
    }

    @Override
    public void get(String path, OutputStream out) throws IOException {
        try (Response response = send(request("files/" + path).build()); ResponseBody body = response.body()) {
            byte[] buffer = new byte[1 << 16];
            int length;
            while ((length = body.byteStream().read(buffer)) != -1) {
                out.write(buffer, 0, length);
            }
        }
    }

    @Override
    public void delete(String path) throws IOException {
        read(request("files/" + path).delete().build(), JsonObject.class);
    }

    /**
     * Starts a request with the key in it, if there is one.
     *
     * @param path what comes after the address of the sync server
     */
    private Request.Builder request(String path) {
        // encodes the path once more, which the server undoes
        Request.Builder request = new Request.Builder()
            .url(HttpUrl.get(Constants.getSyncServer()).newBuilder().addPathSegments(path).build());

        return token == null ? request : request.header("Authorization", "Bearer " + token);
    }

    /**
     * Sends values as a JSON object.
     *
     * @param values a name and its value, then the next name and value
     */
    private <T> T post(String path, Class<T> type, String... values) throws IOException {
        JsonObject body = new JsonObject();
        for (int i = 0; i < values.length; i += 2) {
            body.addProperty(values[i], values[i + 1]);
        }

        return read(request(path).post(RequestBody.create(body.toString(), MediaType.get("application/json")))
            .build(), type);
    }

    /**
     * Sends a request and reads the JSON it is answered with.
     */
    private static <T> T read(Request request, Class<T> type) throws IOException {
        try (Response response = send(request)) {
            return Gsons.DEFAULT.fromJson(response.body().charStream(), type);
        } catch (JsonParseException e) {
            throw new IOException(e);
        }
    }

    /**
     * Sends a request. Whoever calls this has to close the answer.
     *
     * @throws SyncException if the server refused it, with a text for the user
     */
    private static Response send(Request request) throws IOException {
        Response response = Network.CLIENT.newCall(request).execute();

        if (response.isSuccessful()) {
            return response;
        }

        try (ResponseBody body = response.body()) {
            JsonObject answer = Gsons.DEFAULT.fromJson(body.string(), JsonObject.class);
            String error = answer.get("error").getAsString();
            throw new SyncException(error, explain(error, answer.get("message").getAsString()));
        } catch (JsonParseException | NullPointerException e) {
            // not from the sync server itself, but from the web server in front of it
            throw new SyncException("closed", response.code() == 403 ? GetText.tr("Sync isn't open yet.")
                : GetText.tr("The sync server can't be reached at the moment. Please try again later."));
        }
    }

    /**
     * Translates the server's errors.
     *
     * @param error the short name of the error, which never changes
     * @param message the server's own English text, for errors this launcher doesn't know yet
     */
    private static String explain(String error, String message) {
        switch (error) {
            case "wrong-password":
                return GetText.tr("The name or password is wrong.");
            case "name-taken":
                return GetText.tr("This name is taken. Please choose another one.");
            case "bad-name":
                return GetText.tr("A name has 3 to 20 letters, numbers, - or _.");
            case "bad-password":
                return GetText.tr("A password needs at least 10 characters and can't be your name.");
            case "wrong-key":
                return GetText.tr("This recovery key is wrong.");
            case "wrong-code":
                return GetText.tr("This code is wrong or too old.");
            case "code-needed":
                return GetText.tr("This account also needs a code. Please use \"Sign In With The Browser\".");
            case "too-many":
                return GetText.tr("Too many tries. Please wait a while.");
            case "full":
                return GetText.tr("Your storage is full. Delete something or sync less.");
            case "no-places":
            case "server-full":
                return GetText.tr("The server has no space left at the moment.");
            case "signed-out":
                return GetText.tr("This computer is no longer connected.");
            default:
                return message;
        }
    }
}
