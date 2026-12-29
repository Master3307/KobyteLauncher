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
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import com.atlauncher.Gsons;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * What Minecraft's server shows everybody about how a player looks, and the capes that other providers have for them.
 */
public class PlayerTextures {
    public String name;

    /**
     * Without dashes
     */
    public String uuid;
    public String skinUrl;
    public boolean isSlim;
    public String capeUrl;

    /**
     * Where a cape can come from. Only players with that provider's mod see its capes, so they are only for looking.
     */
    public enum CapeProvider {
        MINECRAFT("Minecraft"), OPTIFINE("OptiFine"), MINECRAFT_CAPES("MinecraftCapes"), LABYMOD("LabyMod");

        public final String label;

        CapeProvider(String label) {
            this.label = label;
        }
    }

    public static PlayerTextures ofPlayer(String name) throws IOException {
        JsonObject player = getJson("https://api.mojang.com/users/profiles/minecraft/" + name);
        return ofUuid(player.get("id").getAsString());
    }

    public static PlayerTextures ofUuid(String uuid) throws IOException {
        return parse(getJson("https://sessionserver.mojang.com/session/minecraft/profile/" + uuid.replace("-", "")));
    }

    static PlayerTextures parse(JsonObject profile) throws IOException {
        PlayerTextures player = new PlayerTextures();
        try {
            player.uuid = profile.get("id").getAsString();
            player.name = profile.get("name").getAsString();
            JsonArray properties = profile.getAsJsonArray("properties");
            for (JsonElement property : properties) {
                if (!property.getAsJsonObject().get("name").getAsString().equals("textures")) {
                    continue;
                }
                JsonObject textures = Gsons.DEFAULT.fromJson(new String(
                    Base64.getDecoder().decode(property.getAsJsonObject().get("value").getAsString()),
                    StandardCharsets.UTF_8), JsonObject.class).getAsJsonObject("textures");
                if (textures.has("SKIN")) {
                    JsonObject skin = textures.getAsJsonObject("SKIN");
                    player.skinUrl = skin.get("url").getAsString();
                    player.isSlim = skin.has("metadata")
                        && "slim".equals(skin.getAsJsonObject("metadata").get("model").getAsString());
                }
                if (textures.has("CAPE")) {
                    player.capeUrl = textures.getAsJsonObject("CAPE").get("url").getAsString();
                }
            }
            return player;
        } catch (RuntimeException e) {
            throw new IOException("Minecraft's server gave a strange answer", e);
        }
    }

    /**
     * @return null if the player has none there
     */
    public BufferedImage getCape(CapeProvider provider) throws IOException {
        String url;
        switch (provider) {
            case OPTIFINE:
                // this server has no encryption
                url = "http://s.optifine.net/capes/" + name + ".png";
                break;
            case MINECRAFT_CAPES:
                JsonElement cape = getJson("https://api.minecraftcapes.net/profile/" + uuid).get("cape_url");
                url = cape == null || cape.isJsonNull() ? null : cape.getAsString();
                break;
            case LABYMOD:
                url = "https://dl.labymod.net/capes/"
                    + uuid.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5");
                break;
            default:
                url = capeUrl;
        }
        if (url == null) {
            return null;
        }
        try {
            return SkinImage.readCape(SkinImport.download(url));
        } catch (IOException e) {
            // they answer with an error if there is none
            if (provider == CapeProvider.MINECRAFT) {
                throw e;
            }
            return null;
        }
    }

    private static JsonObject getJson(String url) throws IOException {
        try {
            JsonObject json = Gsons.DEFAULT.fromJson(
                new String(SkinImport.download(url), StandardCharsets.UTF_8), JsonObject.class);
            if (json == null) {
                throw new IOException("Empty answer");
            }
            return json;
        } catch (RuntimeException e) {
            throw new IOException("Not the answer that was expected", e);
        }
    }
}
