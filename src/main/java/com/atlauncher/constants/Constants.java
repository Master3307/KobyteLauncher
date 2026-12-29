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
package com.atlauncher.constants;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

import com.atlauncher.App;
import com.atlauncher.data.LauncherVersion;
import com.atlauncher.data.ScreenResolution;
import com.atlauncher.utils.OS;

@SuppressWarnings("MutablePublicArray")
public class Constants {
    static {
        String versionFromFile;
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(App.class.getResourceAsStream("/version"), StandardCharsets.UTF_8))) {
            versionFromFile = reader.lines().collect(Collectors.joining("")).trim();
        } catch (IOException e) {
            versionFromFile = "3.0.0.0";
        }
        String[] versionParts = versionFromFile.split("\\.", 4);

        String stream = "Release";

        if (versionParts[3].endsWith(".Beta")) {
            versionParts[3] = versionParts[3].replace(".Beta", "");
            stream = "Beta";
        }

        VERSION = new LauncherVersion(Integer.parseInt(versionParts[0]), Integer.parseInt(versionParts[1]),
            Integer.parseInt(versionParts[2]), Integer.parseInt(versionParts[3]), stream,
            OS.getRunningProgramHashCode());
    }

    // Launcher config
    public static final LauncherVersion VERSION;
    public static final String LAUNCHER_NAME = "Kobyte Launcher";
    // the name without spaces, for file names, the User-Agent and other services
    public static final String LAUNCHER_ID = "KobyteLauncher";
    public static final String LAUNCHER_WEBSITE = "https://github.com/Master3307/KobyteLauncher";
    public static final String LAUNCHER_HOMEPAGE = "https://kobyte.master3307.org";
    public static final String DONATION_URL = "https://ko-fi.com/master3307";
    public static final String LAUNCHER_DOWNLOADS_URL = LAUNCHER_HOMEPAGE + "/download";
    /** Where everybody can translate the launcher, the website and the app. */
    public static final String TRANSLATE_URL = "https://weblate.master3307.org/engage/kobyte/";
    public static final String LAUNCHER_SUPPORT_URL = LAUNCHER_WEBSITE + "/blob/master/SUPPORT.md";
    public static final String DEFAULT_THEME_CLASS = "com.atlauncher.themes.Dark";
    // our own server with the releases, there are no updates while the key below is empty
    public static final String UPDATE_SERVER = "https://kobyte.master3307.org";
    // the key that scripts/release.mjs prints, so only releases signed by us are installed
    public static final String UPDATE_PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEVcLWaSlCcEyVVNBMopFVvClUMVUtYGhDe8wziKO2IfmhXcLbfUhX9ucB3nqjORQA09hrMUAogn1jI1Ec2/PYwA==";
    // where crash reports go, for users who turn them on; while empty, nothing is sent and the setting is greyed out
    public static final String SENTRY_DSN = "https://launcher@kobyte.master3307.org/crash/1";

    // where users can upload their log, only when they press the button
    public static final String PASTE_API_URL = "https://api.mclo.gs/1/log";
    public static final String PASTE_HOST = "api.mclo.gs";

    // The few files that nobody else offers any more: libraries of old Forge versions and a fixed Log4j
    private static final String DEFAULT_BASE_CDN_PROTOCOL = "https://";
    private static final String DEFAULT_BASE_CDN_DOMAIN = "kobyte.master3307.org";
    public static final String BASE_CDN_PATH = "/files/launcher";

    public static String BASE_CDN_PROTOCOL = DEFAULT_BASE_CDN_PROTOCOL;
    public static String BASE_CDN_DOMAIN = DEFAULT_BASE_CDN_DOMAIN;
    public static String DOWNLOAD_SERVER = DEFAULT_BASE_CDN_PROTOCOL + DEFAULT_BASE_CDN_DOMAIN + BASE_CDN_PATH;
    public static String DOWNLOAD_HOST = DEFAULT_BASE_CDN_DOMAIN;

    public static String getSyncServer() {
        return BASE_CDN_PROTOCOL + BASE_CDN_DOMAIN + "/sync";
    }

    public static String getSyncWebsite() {
        return BASE_CDN_PROTOCOL + BASE_CDN_DOMAIN + "/app";
    }

    public static String getPacksServer() {
        return BASE_CDN_PROTOCOL + BASE_CDN_DOMAIN + "/files/packs";
    }

    // CurseForge domains, endpoints, config, etc
    public static final String CURSEFORGE_CORE_API_URL = "https://api.curseforge.com/v1";
    // ours is not approved yet, and ATLauncher's must not be used. While empty, CurseForge has to stay off
    // in config.json
    public static final String CURSEFORGE_CORE_API_KEY = "";
    public static final String CURSEFORGE_API_KEY_HEADER = "x-api-key";
    public static final String CURSEFORGE_CORE_API_HOST = "api.curseforge.com";
    public static final String CURSEFORGE_FILE_DOWNLOAD_HOST = "edge.forgecdn.net";
    public static final int CURSEFORGE_FORGE_MODLOADER_ID = 1;
    public static final int CURSEFORGE_FABRIC_MODLOADER_ID = 4;
    public static final int CURSEFORGE_QUILT_MODLOADER_ID = 5;
    public static final int CURSEFORGE_NEOFORGE_MODLOADER_ID = 6;
    public static final int CURSEFORGE_PAGINATION_SIZE = 20;
    public static final int CURSEFORGE_FABRIC_MOD_ID = 306612;
    public static final int CURSEFORGE_LEGACY_FABRIC_MOD_ID = 400281;
    public static final int CURSEFORGE_JUMPLOADER_MOD_ID = 361988;
    public static final int CURSEFORGE_SINYTRA_CONNECTOR_MOD_ID = 890127;
    public static final int CURSEFORGE_FORGIFIED_FABRIC_API_MOD_ID = 889079;
    public static final int CURSEFORGE_PLUGINS_SECTION_ID = 5;
    public static final int CURSEFORGE_MODS_SECTION_ID = 6;
    public static final int CURSEFORGE_MODPACKS_SECTION_ID = 4471;
    public static final int CURSEFORGE_RESOURCE_PACKS_SECTION_ID = 12;
    public static final int CURSEFORGE_WORLDS_SECTION_ID = 17;
    public static final int CURSEFORGE_SHADER_PACKS_SECTION_ID = 6552;
    public static final int CURSEFORGE_DATA_PACKS_SECTION_ID = 6945;

    // Modrinth domains, endpoints, config, etc
    public static final String MODRINTH_API_URL = "https://api.modrinth.com/v2";
    public static final String MODRINTH_HOST = "api.modrinth.com";
    public static final String MODRINTH_FILE_DOWNLOAD_HOST = "cdn.modrinth.com";
    public static final String MODRINTH_DOWNLOAD_METADATA_HEADER = "modrinth-download-meta";
    public static final String MODRINTH_FABRIC_MOD_ID = "P7dR8mSH";
    public static final String MODRINTH_LEGACY_FABRIC_MOD_ID = "9CJED7xi";
    public static final String MODRINTH_QSL_MOD_ID = "qvIfYCYJ";
    public static final String MODRINTH_SINYTRA_CONNECTOR_MOD_ID = "u58R1TMW";
    public static final String MODRINTH_FORGIFIED_FABRIC_API_MOD_ID = "Aqlf1Shp";
    public static final int MODRINTH_PAGINATION_SIZE = 20;

    // FTB domains, endpoints, config, etc
    public static final String FTB_API_URL = "https://api.feed-the-beast.com/v1/modpacks/public";
    public static final String FTB_HOST = "api.feed-the-beast.com";
    public static final int FTB_PAGINATION_SIZE = 20;

    // Technic domains, endpoints, config, etc
    public static final String TECHNIC_API_URL = "https://api.technicpack.net";
    public static final String TECHNIC_HOST = "api.technicpack.net";
    public static final int TECHNIC_PAGINATION_SIZE = 20;

    // Forge domains, endpoints, etc
    public static final String FORGE_MAVEN = "https://maven.minecraftforge.net/net/minecraftforge/forge";
    public static final String FORGE_PROMOTIONS_FILE = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json";
    public static final String FORGE_VERSIONS_FILE = "https://files.minecraftforge.net/net/minecraftforge/forge/maven-metadata.json";
    public static final String FORGE_MAVEN_BASE = "https://maven.minecraftforge.net/";
    public static final String FORGE_HOST = "maven.minecraftforge.net";
    public static final String FORGE_OLD_MAVEN_BASE = "https://files.minecraftforge.net/maven/";

    // Fabric domains, endpoints, etc
    public static final String FABRIC_MAVEN = "https://maven.fabricmc.net/";
    public static final String FABRIC_META = "https://meta.fabricmc.net/v2/";
    public static final String FABRIC_HOST = "maven.fabricmc.net";

    // Legacy Fabric domains, endpoints, etc
    public static final String LEGACY_FABRIC_MAVEN = "https://maven.legacyfabric.net/";
    public static final String LEGACY_FABRIC_META = "https://meta.legacyfabric.net/v2/";
    public static final String LEGACY_FABRIC_HOST = "maven.legacyfabric.net";

    // NeoForge domains, endpoints, etc
    public static final String NEOFORGE_MAVEN = "https://maven.neoforged.net/releases/";
    public static final String NEOFORGE_VERSIONS = "https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/";
    public static final String NEOFORGE_HOST = "maven.neoforged.net";

    // Quilt domains, endpoints, etc
    public static final String QUILT_MAVEN = "https://maven.quiltmc.org/repository/release/";
    public static final String QUILT_META = "https://meta.quiltmc.org/v3/";
    public static final String PAPER_META = "https://fill.papermc.io/v3/projects/paper/versions/";
    public static final String PURPUR_META = "https://api.purpurmc.org/v2/purpur/";
    public static final String QUILT_HOST = "maven.quiltmc.org";

    // Minecraft domains, endpoints, etc
    public static final String LAUNCHER_META_MINECRAFT = "https://launchermeta.mojang.com";
    public static final String MINECRAFT_LIBRARIES = "https://libraries.minecraft.net/";
    public static final String MINECRAFT_RESOURCES = "https://resources.download.minecraft.net";
    public static final String MINECRAFT_VERSION_MANIFEST_URL = LAUNCHER_META_MINECRAFT
        + "/mc/game/version_manifest_v2.json";
    public static final String MINECRAFT_JAVA_RUNTIME_URL = LAUNCHER_META_MINECRAFT
        + "/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";
    public static final int MINECRAFT_DEFAULT_SERVER_PORT = 25565;

    // Misc
    public static final String LEGACY_JAVA_FIXER_URL = DEFAULT_BASE_CDN_PROTOCOL + DEFAULT_BASE_CDN_DOMAIN
        + BASE_CDN_PATH + "/legacyjavafixer-1.0.jar";
    public static final String LEGACY_JAVA_FIXER_MD5 = "12c337cb2445b56b097e7c25a5642710";
    public static final String[] DATE_FORMATS = { "dd/MM/yyyy", "MM/dd/yyyy", "yyyy/MM/dd", "dd MMMM yyyy",
        "dd-MM-yyyy", "MM-dd-yyyy", "yyyy-MM-dd" };
    /**
     * Explains every letter of a date format
     */
    public static final String DATE_FORMAT_PAGE = "https://docs.oracle.com/javase/8/docs/api/java/text/SimpleDateFormat.html";
    // instance name, pack name, pack version, minecraft version
    public static final String[] INSTANCE_TITLE_FORMATS = { "%1$s (%2$s %3$s)", "%1$s", "%1$s (%4$s)", "%1$s (%3$s)" };

    public static final ScreenResolution[] SCREEN_RESOLUTIONS = {
        new ScreenResolution(854, 480),
        new ScreenResolution(1280, 720),
        new ScreenResolution(1366, 768),
        new ScreenResolution(1600, 900),
        new ScreenResolution(1920, 1080),
        new ScreenResolution(2560, 1440),
        new ScreenResolution(3440, 1440),
        new ScreenResolution(3840, 2160)
    };

    public static final String DEFAULT_JAVA_PARAMETERS = "-XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=32M";

    // ours is not approved yet, and ATLauncher's must not be used. While empty, nobody can sign in
    public static final String MICROSOFT_LOGIN_CLIENT_ID = "";
    public static final int MICROSOFT_LOGIN_REDIRECT_PORT = 28562;
    public static final String MICROSOFT_LOGIN_REDIRECT_URL = "http://127.0.0.1:" + MICROSOFT_LOGIN_REDIRECT_PORT;
    public static final String MICROSOFT_LOGIN_REDIRECT_URL_ENCODED = "http%3A%2F%2F127.0.0.1%3A"
        + MICROSOFT_LOGIN_REDIRECT_PORT;
    public static final String[] MICROSOFT_LOGIN_SCOPES = { "XboxLive.signin", "offline_access" };

    // General Microsoft login constants
    public static final String MICROSOFT_LOGIN_URL = "https://login.live.com/oauth20_authorize.srf" + "?client_id="
        + MICROSOFT_LOGIN_CLIENT_ID
        + "&prompt=select_account&cobrandid=8058f65d-ce06-4c30-9559-473c9275a65d&response_type=code" + "&scope="
        + String.join("%20", MICROSOFT_LOGIN_SCOPES) + "&redirect_uri=" + MICROSOFT_LOGIN_REDIRECT_URL_ENCODED;
    public static final String MICROSOFT_DEVICE_CODE_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode";
    public static final String MICROSOFT_AUTH_TOKEN_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token";
    public static final String MICROSOFT_XBL_AUTH_TOKEN_URL = "https://user.auth.xboxlive.com/user/authenticate";
    public static final String MICROSOFT_XSTS_AUTH_TOKEN_URL = "https://xsts.auth.xboxlive.com/xsts/authorize";
    public static final String MICROSOFT_MINECRAFT_LOGIN_URL = "https://api.minecraftservices.com/launcher/login";
    public static final String MICROSOFT_MINECRAFT_PROFILE_URL = "https://api.minecraftservices.com/minecraft/profile";
    public static final String MICROSOFT_MINECRAFT_ENTITLEMENTS_URL = "https://api.minecraftservices.com/entitlements/license";

    public static void setBaseCdnDomain(String baseCdnDomain) {
        String host = baseCdnDomain.replace("https://", "").replace("http://", "");

        BASE_CDN_PROTOCOL = baseCdnDomain.startsWith("https://") ? "https://" : "http://";
        BASE_CDN_DOMAIN = host;
        DOWNLOAD_SERVER = baseCdnDomain + BASE_CDN_PATH;
        DOWNLOAD_HOST = host;
    }

    public static void setBaseCdnPath(String baseCdnPath) {
        DOWNLOAD_SERVER = BASE_CDN_PROTOCOL + BASE_CDN_DOMAIN + baseCdnPath;
    }
}
