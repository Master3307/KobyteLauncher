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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import com.google.common.hash.Hashing;

import okhttp3.HttpUrl;

/**
 * Plays the browser, which comes back to the launcher with or without a code.
 */
public class BrowserSignInTest {
    private static HttpUrl getValues(BrowserSignIn signIn) {
        return HttpUrl.get("http://localhost/?" + signIn.getAddress("My PC & more").split("#")[1]);
    }

    /**
     * What the browser does when the page sends it to the launcher.
     */
    private static Thread open(HttpUrl values, String path) {
        Thread browser = new Thread(() -> {
            String address = "http://127.0.0.1:" + values.queryParameter("port");
            try {
                // a connection that is opened early and never used
                new Socket("127.0.0.1", Integer.parseInt(values.queryParameter("port"))).close();
                ((HttpURLConnection) new URL(address + "/favicon.ico").openConnection()).getInputStream();
            } catch (IOException ignored) {
                // there is no icon
            }
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL(address + path).openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.getResponseCode();
            } catch (IOException ignored) {
                // the test sees that nothing arrived
            }
        });
        browser.start();
        return browser;
    }

    @Test
    public void testThatTheCodeIsUsedTogetherWithTheSecret() throws Exception {
        try (MockedStatic<SyncApi> api = mockStatic(SyncApi.class); BrowserSignIn signIn = new BrowserSignIn()) {
            HttpUrl values = getValues(signIn);
            assertEquals("My PC & more", values.queryParameter("device"));

            SyncApi.Connection answer = new SyncApi.Connection();
            String[] secret = { null };
            api.when(() -> SyncApi.useBrowserCode(eq("ABC123"), anyString(), eq("PC"))).thenAnswer(call -> {
                secret[0] = call.getArgument(1);
                return answer;
            });

            Thread browser = open(values, "/?code=ABC123");
            assertEquals(answer, signIn.await("PC"));
            browser.join();
            assertEquals(values.queryParameter("challenge"),
                Hashing.sha256().hashString(secret[0], StandardCharsets.UTF_8).toString());
            assertFalse(signIn.getAddress("PC").contains(secret[0]), "the page must not see the secret");
        }
    }

    @Test
    public void testThatNothingHappensWhenItIsNotAllowed() throws Exception {
        try (BrowserSignIn signIn = new BrowserSignIn()) {
            open(getValues(signIn), "/");
            assertNull(signIn.await("PC"));
        }
    }

    @Test
    public void testThatItCanBeCancelled() throws Exception {
        try (BrowserSignIn signIn = new BrowserSignIn()) {
            Thread.currentThread().interrupt();
            Assertions.assertThrows(InterruptedIOException.class, () -> signIn.await("PC"));
            assertTrue(Thread.interrupted());
        }
    }
}
