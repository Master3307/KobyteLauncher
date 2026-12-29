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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import com.atlauncher.data.LauncherVersion;

/**
 * Only a list signed with our key may be used for an update.
 */
public class LauncherUpdateTest {
    private static final String JSON = "{\"version\":\"3.5.0.1\",\"date\":\"2027-01-01\",\"stores\":[],\"files\":["
        + "{\"format\":\"windows-portable\",\"url\":\"/files/a.exe\",\"size\":5,\"sha256\":\"aa\"},"
        + "{\"format\":\"jar\",\"url\":\"/files/a.jar\",\"size\":7,\"sha256\":\"bb\"}]}";

    private static KeyPair key() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(256);
        return generator.generateKeyPair();
    }

    private static byte[] sign(KeyPair key, String text) throws GeneralSecurityException {
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(key.getPrivate());
        signer.update(text.getBytes(StandardCharsets.UTF_8));
        return signer.sign();
    }

    private static LauncherUpdate parse(String json, byte[] signature, KeyPair key) throws GeneralSecurityException {
        return LauncherUpdate.parse(json.getBytes(StandardCharsets.UTF_8), signature,
            Base64.getEncoder().encodeToString(key.getPublic().getEncoded()));
    }

    @Test
    public void testReadsASignedRelease() throws Exception {
        KeyPair key = key();
        LauncherUpdate update = parse(JSON, sign(key, JSON), key);

        assertTrue(new LauncherVersion(3, 4, 44, 0).needsUpdate(update.getVersion()));
        assertFalse(new LauncherVersion(3, 5, 0, 1).needsUpdate(update.getVersion()));
        assertFalse(new LauncherVersion(3, 6, 0, 0).needsUpdate(update.getVersion()));
        assertEquals("bb", update.getFile(false).getSha256());
        assertTrue(update.getFile(true).getUrl().endsWith("/files/a.exe"));
    }

    @Test
    public void testRefusesAChangedReleaseOrAnotherKey() throws Exception {
        KeyPair key = key();
        byte[] signature = sign(key, JSON);

        assertThrows(GeneralSecurityException.class, () -> parse(JSON.replace("bb", "cc"), signature, key));
        assertThrows(GeneralSecurityException.class, () -> parse(JSON, sign(key(), JSON), key));
    }
}
