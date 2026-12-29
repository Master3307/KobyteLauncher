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
package com.atlauncher.skins;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.Gsons;
import com.atlauncher.Network;
import com.atlauncher.constants.Constants;
import com.atlauncher.data.MicrosoftAccount;
import com.atlauncher.data.microsoft.Profile;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.MicrosoftAuthAPI;
import com.atlauncher.utils.MojangAPIUtils;
import com.google.gson.JsonObject;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Changes what an account wears. Everything here asks Minecraft's server, so not on Swing's thread.
 */
public final class Wardrobe {
    private Wardrobe() {}

    /**
     * Keeps the skin that was worn before in the library, because Minecraft's server forgets it
     *
     * @return if it worked
     */
    public static boolean wearSkin(MicrosoftAccount account, SkinLibrary library, Skin skin) {
        account.changeSkinPreCheck();
        try {
            keepWornSkin(account, library);
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't keep the skin that was worn before", e);
        }
        return MojangAPIUtils.uploadSkin(account, library.getFile(skin).toFile(), skin.slim ? "slim" : "classic");
    }

    /**
     * Saves the skin of an account that was downloaded before, so that the user always finds it in the library
     *
     * @param worn may be missing. Minecraft's default skins aren't saved, because the launcher also uses them if it
     *             doesn't know the real one.
     */
    public static void keepWornSkin(Path worn, String player, SkinLibrary library) {
        if (!Files.exists(worn)) {
            return;
        }
        try {
            byte[] png = Files.readAllBytes(worn);
            BufferedImage image = SkinImage.read(png);
            String id = SkinImage.hash(image);
            for (String name : new String[] {"default", "default-alex"}) {
                try (InputStream file = Wardrobe.class.getResourceAsStream("/assets/image/skins/" + name + ".png")) {
                    if (id.equals(SkinImage.hash(SkinImage.copy(ImageIO.read(file))))) {
                        return;
                    }
                }
            }
            library.add(png, new Skin(player, SkinImage.isSlim(image)));
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't save the worn skin", e);
        }
    }

    private static void keepWornSkin(MicrosoftAccount account, SkinLibrary library) throws IOException {
        Profile profile = MicrosoftAuthAPI.getMcProfile(account.getAccessToken());
        if (profile == null || profile.skins == null) {
            return;
        }
        for (com.atlauncher.data.microsoft.Skin worn : profile.skins) {
            if ("ACTIVE".equalsIgnoreCase(worn.state)) {
                Skin skin = new Skin(GetText.tr("Skin of {0}", account.minecraftUsername),
                    "slim".equalsIgnoreCase(worn.variant));
                skin.source = worn.url;
                library.add(SkinImport.download(worn.url), skin);
            }
        }
    }

    public static Profile getProfile(MicrosoftAccount account) throws IOException {
        account.changeSkinPreCheck();
        return MicrosoftAuthAPI.getMcProfile(account.getAccessToken());
    }

    /**
     * @param capeId one that the account owns, or null for none
     */
    public static boolean wearCape(MicrosoftAccount account, String capeId) {
        account.changeSkinPreCheck();
        JsonObject body = new JsonObject();
        body.addProperty("capeId", capeId);
        Request.Builder request = new Request.Builder().url(Constants.MICROSOFT_MINECRAFT_PROFILE_URL + "/capes/active")
            .header("Authorization", "Bearer " + account.getAccessToken());
        if (capeId == null) {
            request.delete();
        } else {
            request.put(RequestBody.create(Gsons.DEFAULT.toJson(body), MediaType.parse("application/json")));
        }
        try (Response response = Network.CLIENT.newCall(request.build()).execute()) {
            return response.isSuccessful();
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't change the cape", e);
            return false;
        }
    }
}
