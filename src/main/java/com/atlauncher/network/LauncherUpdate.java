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
package com.atlauncher.network;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import com.atlauncher.Gsons;
import com.atlauncher.Network;
import com.atlauncher.annot.Json;
import com.atlauncher.constants.Constants;
import com.atlauncher.data.LauncherVersion;

import okhttp3.CacheControl;
import okhttp3.Request;
import okhttp3.Response;

/**
 * The newest release from our own server. The download page reads the same latest.json.
 * It is signed, and it holds the hash of every file, so a changed file or list is never installed.
 */
@Json
public class LauncherUpdate {
    private String version;
    /**
     * One for each way to get the launcher, such as the jar and the Windows setup.
     */
    private List<ReleaseFile> files;

    /**
     * One download of a release.
     */
    @Json
    public static class ReleaseFile {
        /**
         * The names are in scripts/release.mjs.
         */
        private String format;
        /**
         * Without the server, because that is in our own constants.
         */
        private String url;
        private long size;
        private String sha256;

        public String getUrl() {
            return Constants.UPDATE_SERVER + url;
        }

        public long getSize() {
            return size;
        }

        public String getSha256() {
            return sha256;
        }
    }

    /**
     * @return if we have a key to check releases with; until then the launcher never looks for updates
     */
    public static boolean isEnabled() {
        return !Constants.UPDATE_SERVER.isEmpty() && !Constants.UPDATE_PUBLIC_KEY.isEmpty();
    }

    /**
     * Downloads the newest release and checks who signed it.
     *
     * @throws GeneralSecurityException if it isn't signed with our key; never use it then
     */
    public static LauncherUpdate getLatest() throws IOException, GeneralSecurityException {
        String url = Constants.UPDATE_SERVER + "/files/latest.json";
        return parse(get(url), get(url + ".sig"), Constants.UPDATE_PUBLIC_KEY);
    }

    /**
     * Checks the signature before anything is read from the file.
     *
     * @param publicKey the X.509 key in Base64, as in {@link Constants#UPDATE_PUBLIC_KEY}
     */
    static LauncherUpdate parse(byte[] json, byte[] signature, String publicKey) throws GeneralSecurityException {
        PublicKey key = KeyFactory.getInstance("EC")
            .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)));
        Signature verifier = Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(key);
        verifier.update(json);
        if (!verifier.verify(signature)) {
            throw new GeneralSecurityException("latest.json is not signed with our key");
        }

        return Gsons.DEFAULT.fromJson(new String(json, StandardCharsets.UTF_8), LauncherUpdate.class);
    }

    /**
     * Always asks the server, because an old list with a valid signature would hide an update.
     */
    private static byte[] get(String url) throws IOException {
        Request request = new Request.Builder().url(url).cacheControl(CacheControl.FORCE_NETWORK).build();
        try (Response response = Network.CLIENT.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException(url + " answered " + response.code());
            }
            return response.body().bytes();
        }
    }

    /**
     * The version of the release, which is never a beta.
     */
    public LauncherVersion getVersion() {
        int[] parts = Arrays.stream(version.split("\\.")).mapToInt(Integer::parseInt).toArray();
        return new LauncherVersion(parts[0], parts[1], parts[2], parts[3]);
    }

    /**
     * @param exe if the launcher runs from the Windows exe, instead of the jar
     */
    public ReleaseFile getFile(boolean exe) throws IOException {
        String format = exe ? "windows-portable" : "jar";
        return files.stream().filter(file -> format.equals(file.format)).findFirst()
            .orElseThrow(() -> new IOException("The release has no " + format + " file"));
    }
}
