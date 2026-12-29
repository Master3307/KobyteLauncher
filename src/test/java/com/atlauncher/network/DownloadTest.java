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
package com.atlauncher.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.App;
import com.atlauncher.constants.Constants;
import com.atlauncher.data.Settings;
import com.atlauncher.data.modrinth.ModrinthDownloadMetadata;
import com.atlauncher.utils.Hashing;

import okhttp3.Headers;
import okhttp3.OkHttpClient;

public class DownloadTest {
    /**
     * The network reads its timeout from them. Without this, the tests only worked after others that set them.
     */
    @BeforeAll
    public static void setUp() {
        if (App.settings == null) {
            App.settings = new Settings();
        }
    }

    @Test
    public void curseForgeFileDownloadsIncludeApiKeyHeader() {
        Headers headers = Download.buildHeadersForUrl(
            "https://edge.forgecdn.net/files/1234/56/ExampleMod-2.0-1.20.1.jar", Collections.emptyMap());

        String key = Constants.CURSEFORGE_CORE_API_KEY;
        assertEquals(key.isEmpty() ? null : key, headers.get(Constants.CURSEFORGE_API_KEY_HEADER));
    }

    @Test
    public void nonCurseForgeFileDownloadsDoNotIncludeApiKeyHeader() {
        Headers headers = Download.buildHeadersForUrl(
            "https://example.com/files/1234/56/ExampleMod-2.0-1.20.1.jar", Collections.emptyMap());

        assertNull(headers.get(Constants.CURSEFORGE_API_KEY_HEADER));
    }

    @Test
    public void explicitCurseForgeApiKeyHeaderIsPreserved() {
        Map<String, String> existingHeaders = new HashMap<>();
        existingHeaders.put("X-Api-Key", "custom-key");

        Headers headers = Download.buildHeadersForUrl(
            "https://edge.forgecdn.net/files/1234/56/ExampleMod-2.0-1.20.1.jar", existingHeaders);

        assertEquals("custom-key", headers.get(Constants.CURSEFORGE_API_KEY_HEADER));
    }

    @Test
    public void modrinthFileDownloadsIncludeMetadataHeaderWhenProvided() {
        Headers headers = Download.buildHeadersForUrl(
            "https://cdn.modrinth.com/data/project/versions/version/example.jar",
            Collections.emptyMap(),
            new ModrinthDownloadMetadata(ModrinthDownloadMetadata.Reason.MODPACK, "1.20.1", "fabric"));

        assertEquals("{\"reason\":\"modpack\",\"game_version\":\"1.20.1\",\"loader\":\"fabric\"}",
            headers.get(Constants.MODRINTH_DOWNLOAD_METADATA_HEADER));
    }

    @Test
    public void modrinthFileDownloadsIncludeDependentOnWhenProvided() {
        Headers headers = Download.buildHeadersForUrl(
            "https://cdn.modrinth.com/data/project/versions/version/example.jar",
            Collections.emptyMap(),
            new ModrinthDownloadMetadata(ModrinthDownloadMetadata.Reason.MODPACK, "1.20.1", "fabric",
                "g5RAIwpP"));

        assertEquals(
            "{\"reason\":\"modpack\",\"game_version\":\"1.20.1\",\"loader\":\"fabric\",\"dependent_on\":\"g5RAIwpP\"}",
            headers.get(Constants.MODRINTH_DOWNLOAD_METADATA_HEADER));
    }

    @Test
    public void modrinthMetadataOmitsDependentOnWhenNull() {
        Headers headers = Download.buildHeadersForUrl(
            "https://cdn.modrinth.com/data/project/versions/version/example.jar",
            Collections.emptyMap(),
            new ModrinthDownloadMetadata(ModrinthDownloadMetadata.Reason.STANDALONE, "1.20.1", "fabric"));

        assertEquals("{\"reason\":\"standalone\",\"game_version\":\"1.20.1\",\"loader\":\"fabric\"}",
            headers.get(Constants.MODRINTH_DOWNLOAD_METADATA_HEADER));
    }

    @Test
    public void modrinthMetadataHeaderIsOnlyAddedForModrinthCdnDownloads() {
        Headers headers = Download.buildHeadersForUrl(
            "https://api.modrinth.com/v2/project/example",
            Collections.emptyMap(),
            new ModrinthDownloadMetadata(ModrinthDownloadMetadata.Reason.STANDALONE, "1.20.1", "fabric"));

        assertNull(headers.get(Constants.MODRINTH_DOWNLOAD_METADATA_HEADER));
    }

    @Test
    public void explicitModrinthMetadataHeaderIsPreserved() {
        Map<String, String> existingHeaders = new HashMap<>();
        existingHeaders.put("Modrinth-Download-Meta", "custom-meta");

        Headers headers = Download.buildHeadersForUrl(
            "https://cdn.modrinth.com/data/project/versions/version/example.jar",
            existingHeaders,
            new ModrinthDownloadMetadata(ModrinthDownloadMetadata.Reason.UPDATE, "1.20.1", "fabric"));

        assertEquals("custom-meta", headers.get(Constants.MODRINTH_DOWNLOAD_METADATA_HEADER));
    }

    @Test
    public void anOutdatedCopyIsReplaced(@TempDir Path folder) throws Exception {
        Path cached = Files.write(folder.resolve("cached.jar"), "new".getBytes());
        Path copy = Files.write(folder.resolve("copy.jar"), "old".getBytes());

        Download.build().setUrl("https://example.invalid/file.jar").downloadTo(cached).copyTo(copy)
            .hash(Hashing.sha1(cached).toString()).downloadFile();

        assertEquals("new", new String(Files.readAllBytes(copy)));
    }

    @Test
    public void timeoutsAreRetriedOnlyAFewTimes(@TempDir Path folder) {
        AtomicInteger calls = new AtomicInteger();
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            // the check for the size and the download itself both ask
            if (calls.incrementAndGet() > 50) {
                throw new IOException("Still trying");
            }
            throw new SocketTimeoutException();
        }).build();

        assertThrows(SocketTimeoutException.class, () -> Download.build().setUrl("https://example.invalid/file.jar")
            .downloadTo(folder.resolve("file.jar")).withHttpClient(client).downloadFile());
        assertEquals(4, calls.get());
    }
}
