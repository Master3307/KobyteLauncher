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
package com.atlauncher.packs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.atlauncher.Gsons;
import com.atlauncher.data.MicrosoftAccount;
import com.atlauncher.data.Settings;
import com.google.gson.JsonObject;

public class ATLauncherPacksTest {
    @TempDir
    Path folder;

    @Test
    public void testStartsTheProgramThatBelongsToTheInstance() throws IOException {
        assertNull(getCommand(folder), "no ATLauncher there");

        Files.createFile(folder.resolve("ATLauncher.jar"));
        List<String> jar = getCommand(folder);
        assertEquals(Arrays.asList("-jar", folder.resolve("ATLauncher.jar").toString(), "--launch=My \"Pack\" & 1"),
            jar.subList(1, jar.size()));

        assertEquals(Arrays.asList("flatpak", "run", "com.atlauncher.ATLauncher", "--launch=My \"Pack\" & 1"),
            getCommand(folder.resolve(".var/app/com.atlauncher.ATLauncher/data")));

        Path app = Paths.get("/Applications/ATLauncher.app").toAbsolutePath();
        assertEquals(Arrays.asList("open", "-n", "-a", app.toString(), "--args", "--launch=My \"Pack\" & 1"),
            getCommand(app.resolve("Contents/Java")));
    }

    @Test
    public void testTakesTheAccountThatATLauncherWouldUse() throws IOException {
        FoundPack pack = new FoundPack();
        pack.folder = Files.createDirectories(folder.resolve("instances/Pack"));
        Path accounts = Files.createDirectories(folder.resolve("configs")).resolve("accounts.json");
        Path settings = folder.resolve("configs/ATLauncher.json");
        Path instance = pack.folder.resolve("instance.json");
        Date tomorrow = new Date(System.currentTimeMillis() + 86_400_000);
        write(accounts, Gsons.DEFAULT.toJson(Arrays.asList(account("one", tomorrow), account("two", tomorrow),
            account("old", new Date(0)))));

        write(settings, "{}");
        write(instance, "{\"launcher\": {}}");
        assertEquals("one", ATLauncherPacks.readAccount(pack).username, "nothing was chosen");
        write(settings, "{\"lastAccount\": \"TWO\"}");
        MicrosoftAccount last = ATLauncherPacks.readAccount(pack);
        assertEquals("two", last.username);
        assertNull(last.oauthToken, "nothing that could renew it");
        write(instance, "{\"launcher\": {\"account\": \"one\"}}");
        assertEquals("one", ATLauncherPacks.readAccount(pack).username, "the instance has its own");
        write(instance, "{\"launcher\": {\"account\": \"old\"}}");
        assertNull(ATLauncherPacks.readAccount(pack), "expired, and no other account instead");

        write(accounts, "[]");
        assertNull(ATLauncherPacks.readAccount(pack));
        write(accounts, "[{\"accessToken\": secret, \"oauthToken\": {}}]");
        IOException broken = assertThrows(IOException.class, () -> ATLauncherPacks.readAccount(pack));
        assertNull(broken.getCause(), "the cause could quote the file in the log");
    }

    @Test
    public void testOffUnlessWrittenIntoTheFile() {
        assertFalse(new Settings().useATLauncherSignIn);
    }

    private static void write(Path file, String text) throws IOException {
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    private static Map<String, Object> account(String name, Date expires) {
        Map<String, Object> account = new HashMap<>();
        account.put("username", name);
        account.put("minecraftUsername", name);
        account.put("uuid", "0");
        account.put("accessToken", "made-up");
        account.put("oauthToken", Gsons.DEFAULT.fromJson("{\"token_type\": \"\", \"expires_in\": 1, \"expires_at\": \"2026-12-30T00:00:00Z\", "
            + "\"scope\": \"\", \"access_token\": \"made-up\", \"refresh_token\": \"made-up\", \"user_id\": \"\", \"foci\": \"\"}",
            JsonObject.class));
        account.put("accessTokenExpiresAt", expires);
        return account;
    }

    private static List<String> getCommand(Path base) {
        FoundPack pack = new FoundPack();
        pack.folder = base.resolve("instances/MyPack1");
        // ATLauncher looks for the name, not for the folder
        pack.name = "My \"Pack\" & 1";
        return ATLauncherPacks.getCommand(pack);
    }
}
