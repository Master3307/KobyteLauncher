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

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.atlauncher.constants.Constants;
import com.google.common.hash.Hashing;
import com.google.common.io.BaseEncoding;

import okhttp3.HttpUrl;

/**
 * Connects this computer after the user allowed it in the browser.
 *
 * The page sends the browser to an address on this computer with a code. The code only works together with the secret,
 * which never leaves this class before that, so neither a copied link nor another program gets into the account.
 */
public final class BrowserSignIn implements Closeable {
    /**
     * The only request that is answered: the website's, with the code, or without one if the user said no.
     */
    private static final Pattern REQUEST = Pattern.compile("GET /(?:\\?code=([0-9A-Za-z]{1,64}))? HTTP/1\\.[01]");

    private final ServerSocket server;
    private final String secret;

    /**
     * Starts to listen on a free port of this computer. Close it when the user is done.
     */
    public BrowserSignIn() throws IOException {
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        secret = BaseEncoding.base16().lowerCase().encode(random);
        // only reachable from this computer
        server = new ServerSocket(0, 5, InetAddress.getByAddress(new byte[] { 127, 0, 0, 1 }));
        server.setSoTimeout(300);
    }

    /**
     * What comes after # stays in the browser and is not sent to the website.
     */
    public String getAddress(String device) {
        HttpUrl values = new HttpUrl.Builder().scheme("http").host("localhost")
            .addQueryParameter("port", String.valueOf(server.getLocalPort()))
            .addQueryParameter("challenge", Hashing.sha256().hashString(secret, StandardCharsets.UTF_8).toString())
            .addQueryParameter("device", device).build();
        return Constants.getSyncWebsite() + "#" + values.encodedQuery();
    }

    /**
     * Waits until the user answers in the browser. Interrupt the thread to stop it.
     *
     * @return null if the user didn't allow it
     */
    public SyncApi.Connection await(String device) throws IOException {
        long end = System.nanoTime() + TimeUnit.MINUTES.toNanos(20);
        while (System.nanoTime() < end) {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedIOException();
            }
            try (Socket browser = server.accept()) {
                browser.setSoTimeout(2000);
                // browsers also open connections they don't use, and ask for an icon
                String line = new BufferedReader(
                    new InputStreamReader(browser.getInputStream(), StandardCharsets.US_ASCII)).readLine();
                Matcher request = REQUEST.matcher(line == null ? "" : line);
                if (!request.matches()) {
                    continue;
                }
                try {
                    return request.group(1) == null ? null
                        : SyncApi.useBrowserCode(request.group(1), secret, device);
                } finally {
                    browser.getOutputStream().write(("HTTP/1.1 302 Found\r\nLocation: " + Constants.getSyncWebsite()
                        + "\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                }
            } catch (SocketTimeoutException ignored) {
                // nobody was there, or didn't say anything
            }
        }
        return null;
    }

    @Override
    public void close() throws IOException {
        server.close();
    }
}
