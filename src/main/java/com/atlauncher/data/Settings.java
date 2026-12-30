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
package com.atlauncher.data;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.joda.time.format.DateTimeFormat;

import com.atlauncher.FileSystem;
import com.atlauncher.Gsons;
import com.atlauncher.annot.ExcludeFromGsonSerialization;
import com.atlauncher.constants.Constants;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Timestamper;
import com.atlauncher.utils.Utils;
import com.atlauncher.utils.sort.InstanceSortingStrategies;
import com.google.gson.annotations.SerializedName;

public class Settings {
    // Launcher things
    public String lastAccount;
    public boolean usingCustomJavaPath = false;
    public boolean firstTimeRun = true;
    public List<String> addedPacks = new ArrayList<>();
    public boolean ignoreOneDriveWarning = false;
    public boolean ignoreProgramFilesWarning = false;
    public boolean ignoreJavaOptionsWarning = false;
    public boolean seenCurseForgeProjectDistributionDialog = false;
    public int seenBundledJrePromptVersion = 0;
    public int seenOutdatedJavaPromptVersion = 0;

    // Window settings
    public boolean rememberWindowSizePosition = false;
    public Dimension consoleSize = new Dimension(650, 400);
    public Point consolePosition = new Point(0, 0);
    public Dimension launcherSize = new Dimension(1200, 700);
    public Point launcherPosition = null;

    // General
    /** The code of the language, like "de". ATLauncher and our first versions saved the name of English here. */
    public String language = Language.ENGLISH.code;
    public String theme = Constants.DEFAULT_THEME_CLASS;
    /** The logo's colours; null for those of the theme. */
    public Color cubeBlockColour = null;
    public Color cubeCubesColour = null;
    /** Shows a glowing surface on the block where the logo is large, see {@link com.atlauncher.themes.CubeSurface}. */
    public boolean detailedCube = true;
    public String dateFormat = Constants.DATE_FORMATS[0];
    public String instanceTitleFormat = Constants.INSTANCE_TITLE_FORMATS[0];
    public InstanceSortingStrategies defaultInstanceSorting = InstanceSortingStrategies.BY_NAME;
    // not ATLauncher's name, because the tabs have other numbers there
    @SerializedName("startTab")
    public int selectedTabOnStartup = UIConstants.toSavedTab(UIConstants.LAUNCHER_INSTANCES_TAB);
    public String customDownloadsPath = null;
    public Boolean showPackNameAndVersion = null;
    public boolean keepLauncherOpen = true;
    public boolean enableConsole = true;
    public boolean enableTrayMenu = true;
    public TrayIconColour trayIconColour = TrayIconColour.AUTOMATIC;
    public boolean enableFeralGamemode = OS.isLinux() && Utils.executableInPath("gamemoderun");
    @ExcludeFromGsonSerialization
    private boolean disableAddModRestrictions = false;
    public boolean disableCustomFonts = false;
    public boolean useNativeFilePicker = OS.isMac();
    public boolean useRecycleBin = true;
    public boolean enableArmSupport = true;

    // Mods
    public ModPlatform defaultModPlatform = ModPlatform.CURSEFORGE;
    public InstanceExportFormat defaultExportFormat = InstanceExportFormat.KOBYTE;
    // Resolve the default during validation so legacy settings can be distinguished from an explicit choice.
    public AddModRestriction addModRestriction = null;
    public boolean enableAddedModsByDefault = true;
    public boolean showFabricModsWhenSinytraInstalled = true;
    public boolean allowCurseForgeAlphaBetaFiles = false;
    public boolean dontCheckModsOnCurseForge = false;
    public boolean dontCheckModsOnModrinth = false;
    public boolean scanModsOnLaunch = true;
    /**
     * Doesn't start the game with certain malware. Never sync it, so nobody can turn it off from somewhere else.
     */
    public boolean blockMalware = true;
    /**
     * Starts ATLauncher's instances here, with the sign-in that ATLauncher saved, see
     * {@link com.atlauncher.packs.ATLauncherPacks}. Only by hand in this file, never in the settings, synced or on by
     * default: that sign-in belongs to ATLauncher's Microsoft ID, which a public launcher must not use.
     */
    public boolean useATLauncherSignIn = false;

    // Java/Minecraft
    public int maximumMemory = 4096;
    public int metaspace = (OS.is64Bit() ? 256 : 128);
    public int windowWidth = 854;
    public int windowHeight = 480;
    public String javaPath;
    public String javaParameters = Constants.DEFAULT_JAVA_PARAMETERS;
    @SerializedName(value = "javaInstallLocation", alternate = { "baseJavaInstallFolder" })
    public String javaInstallLocation = null;
    public boolean maximiseMinecraft = false;
    public boolean ignoreJavaOnInstanceLaunch = false;
    public boolean useJavaProvidedByMinecraft = true;
    public boolean disableJava4ShellArguments = false;
    public boolean disableLegacyLaunching = false;
    public boolean useSystemGlfw = false;
    public boolean useSystemOpenAl = false;

    // Environment Variables
    public Map<String, String> environmentVariables = new HashMap<>();

    // Network
    public int concurrentConnections = 8;
    public int connectionTimeout = 60;
    public String modrinthApiKey = null;
    public boolean enableProxy = false;
    public String proxyHost = "";
    public int proxyPort = 8080;
    public String proxyType = "HTTP";
    public transient Proxy proxy;

    // Logging
    public boolean enableErrorReporting = false;

    // Backups
    public String backupsPath = null;
    public boolean enableAutomaticBackupAfterLaunch = false;
    public BackupMode backupMode = BackupMode.NORMAL;

    // Commands
    public boolean enableCommands = false;
    public String preLaunchCommand = null;
    public String postExitCommand = null;
    public String wrapperCommand = null;

    // "migrations"

    public void convert(Properties properties) {
        String importedDateFormat = properties.getProperty("dateformat");
        if (importedDateFormat != null) {
            if (importedDateFormat.equalsIgnoreCase("dd/M/yyy")) {
                importedDateFormat = "dd/MM/yyyy";
            } else if (importedDateFormat.equalsIgnoreCase("M/dd/yyy")) {
                importedDateFormat = "MM/dd/yyyy";
            } else if (importedDateFormat.equalsIgnoreCase("yyy/M/dd")) {
                importedDateFormat = "yyyy/MM/dd";
            }

            this.dateFormat = importedDateFormat;
        }

        String importedDisableAddModRestrictions = properties.getProperty("disableaddmodrestrictions");
        if (importedDisableAddModRestrictions != null) {
            disableAddModRestrictions = Boolean.parseBoolean(importedDisableAddModRestrictions);
        }

        String importedEnableConsole = properties.getProperty("enableconsole");
        if (importedEnableConsole != null) {
            enableConsole = Boolean.parseBoolean(importedEnableConsole);
        }

        String importedEnableTrayMenu = properties.getProperty("enabletrayicon");
        if (importedEnableTrayMenu != null) {
            enableTrayMenu = Boolean.parseBoolean(importedEnableTrayMenu);
        }

        String importedEnableFeralGamemode = properties.getProperty("enableferalgamemode");
        if (importedEnableFeralGamemode != null) {
            enableFeralGamemode = Boolean.parseBoolean(importedEnableFeralGamemode);
        }

        String importedEnableProxy = properties.getProperty("enableproxy");
        if (importedEnableProxy != null) {
            enableProxy = Boolean.parseBoolean(importedEnableProxy);

            if (enableProxy) {
                proxyHost = properties.getProperty("proxyhost", "");

                proxyPort = Integer.parseInt(properties.getProperty("proxyport", "8080"));

                proxyType = properties.getProperty("proxytype", "HTTP");
            }
        }

        String importedConcurrentConnections = properties.getProperty("concurrentconnections");
        if (importedConcurrentConnections != null) {
            concurrentConnections = Integer.parseInt(importedConcurrentConnections);
        }

        String importedFirstTimeRun = properties.getProperty("firsttimerun");
        if (importedFirstTimeRun != null) {
            firstTimeRun = Boolean.parseBoolean(importedFirstTimeRun);
        }

        String importedMaximumMemory = properties.getProperty("ram");
        if (importedMaximumMemory != null) {
            maximumMemory = Integer.parseInt(importedMaximumMemory);
        }

        String importedMetaspace = properties.getProperty("permGen");
        if (importedMetaspace != null) {
            metaspace = Integer.parseInt(importedMetaspace);
        }

        String importedWindowWidth = properties.getProperty("windowwidth");
        if (importedWindowWidth != null) {
            windowWidth = Integer.parseInt(importedWindowWidth);
        }

        String importedWindowHeight = properties.getProperty("windowheight");
        if (importedWindowHeight != null) {
            windowHeight = Integer.parseInt(importedWindowHeight);
        }

        String importedUsingCustomJavaPath = properties.getProperty("usingcustomjavapath");
        if (importedUsingCustomJavaPath != null) {
            usingCustomJavaPath = Boolean.parseBoolean(importedUsingCustomJavaPath);
        }

        String importedJavaPath = properties.getProperty("javapath");
        if (importedJavaPath != null) {
            javaPath = importedJavaPath;
        }

        String importedJavaParameters = properties.getProperty("javaparameters");
        if (importedJavaParameters != null) {
            javaParameters = importedJavaParameters;
        }

        String importedMaximiseMinecraft = properties.getProperty("maximiseminecraft");
        if (importedMaximiseMinecraft != null) {
            maximiseMinecraft = Boolean.parseBoolean(importedMaximiseMinecraft);
        }

        String importedIgnoreJavaOnInstanceLaunch = properties.getProperty("ignorejavaoninstancelaunch");
        if (importedIgnoreJavaOnInstanceLaunch != null) {
            ignoreJavaOnInstanceLaunch = Boolean.parseBoolean(importedIgnoreJavaOnInstanceLaunch);
        }

        String importedKeepLauncherOpen = properties.getProperty("keeplauncheropen");
        if (importedKeepLauncherOpen != null) {
            keepLauncherOpen = Boolean.parseBoolean(importedKeepLauncherOpen);
        }

        String importedLastAccount = properties.getProperty("lastaccount");
        if (importedLastAccount != null) {
            lastAccount = importedLastAccount;
        }

        String importedAddedPacks = properties.getProperty("addedpacks");
        if (importedAddedPacks != null) {
            addedPacks = Arrays.asList(importedAddedPacks.split(","));
        }

        // validate everything
        validate();

        // save
        save();
    }

    public void validate() {
        validateAddModRestriction();

        validateWindowSettings();

        validateDefaultModPlatform();

        validateCustomDownloadsPath();
        validateJavaInstallLocation();
        validateJavaPath();

        validateMemory();
        validateWindowSize();

        validateProxy();

        validateConcurrentConnections();

        validateConnectionTimeout();

        validateDateFormat();

        validateInstanceTitleFormat();

        validateBackupsPath();
    }

    private void validateWindowSettings() {
        if (consoleSize.width < 650) {
            consoleSize.setSize(650, consoleSize.height);
        }

        if (consoleSize.height < 400) {
            consoleSize.setSize(consoleSize.width, 400);
        }

        if (launcherSize.width < 1200) {
            launcherSize.setSize(1200, launcherSize.height);
        }

        if (launcherSize.height < 700) {
            launcherSize.setSize(launcherSize.width, 700);
        }

        if (launcherPosition != null
            && !OS.getScreenVirtualBounds().contains(new Rectangle(launcherPosition, launcherSize))) {
            launcherPosition = null;
        }

        if (consolePosition != null
            && !OS.getScreenVirtualBounds().contains(new Rectangle(consolePosition, consoleSize))) {
            consolePosition = null;
        }
    }

    private void validateAddModRestriction() {
        if (addModRestriction == null) {
            addModRestriction = disableAddModRestrictions ? AddModRestriction.NONE : AddModRestriction.STRICT;
        }

        disableAddModRestrictions = false;
    }

    private void validateDefaultModPlatform() {
        if (defaultModPlatform == null
            || !(defaultModPlatform == ModPlatform.CURSEFORGE || defaultModPlatform == ModPlatform.MODRINTH)) {
            defaultModPlatform = ModPlatform.CURSEFORGE;
        }
    }

    public void validateCustomDownloadsPath() {
        if (customDownloadsPath != null) {
            try {
                Path customDownloadsPathPath = Paths.get(customDownloadsPath);

                // set to null if path is not a directory that exists
                if (!Files.exists(customDownloadsPathPath) || !Files.isDirectory(customDownloadsPathPath)) {
                    LogManager.warn("Custom Downloads Path Is Incorrect! Deleting setting!");
                    customDownloadsPath = null;
                }
            } catch (Exception e) {
                LogManager.warn("Custom Downloads Path Is Incorrect! Deleting setting!");
                customDownloadsPath = null;
            }
        }
    }

    public void validateJavaInstallLocation() {
        if (javaInstallLocation != null) {
            try {
                Path javaInstallLocationPath = Paths.get(javaInstallLocation);

                // set to null if path is not a directory that exists
                if (!Files.exists(javaInstallLocationPath) || !Files.isDirectory(javaInstallLocationPath)) {
                    LogManager.warn("Java Install Location Is Incorrect! Deleting setting!");
                    javaInstallLocation = null;
                }
            } catch (Exception e) {
                LogManager.warn("Java Install Location Is Incorrect! Deleting setting!");
                javaInstallLocation = null;
            }
        }
    }

    public void validateJavaPath() {
        if (!usingCustomJavaPath || javaPath == null) {
            javaPath = OS.getDefaultJavaPath();
        }

        // now validate the java path actually exists
        if (!new File(javaPath, "bin" + File.separator + "java" + (OS.isWindows() ? ".exe" : "")).exists()) {
            LogManager.warn("Custom Java Path Is Incorrect! Defaulting to valid value!");
            javaPath = OS.getDefaultJavaPath();
        }
    }

    private void validateMemory() {
        boolean needToSave = false;
        int systemMemory = OS.getMaximumRam();

        if (systemMemory != 0 && maximumMemory > systemMemory) {
            LogManager.warn("Tried to allocate " + maximumMemory + "MB of maximum memory but only " + systemMemory
                + "MB is available to use!");

            if (OS.is64Bit()) {
                maximumMemory = Math.min((systemMemory / 1000) * 512, 8192);
                needToSave = true;
            } else {
                maximumMemory = 1024;
                needToSave = true;
            }
        }

        if (needToSave) {
            save();
        }
    }

    private void validateWindowSize() {
        int systemWindowWidth = OS.getMaximumWindowWidth();
        if (windowWidth > systemWindowWidth) {
            LogManager.warn("Tried to set window width to " + windowWidth + "px but the maximum is " + systemWindowWidth
                + "px!");

            windowWidth = systemWindowWidth;
        }

        int systemWindowHeight = OS.getMaximumWindowHeight();
        if (windowHeight > systemWindowHeight) {
            LogManager.warn("Tried to set window height to " + windowHeight + "px but the maximum is "
                + systemWindowHeight + "px!");

            windowHeight = systemWindowHeight;
        }
    }

    private void validateProxy() {
        if (enableProxy) {
            if (proxyPort <= 0 || proxyPort > 65535) {
                LogManager.warn("Tried to set proxy port to " + proxyPort
                    + " which is not a valid port! Proxy support disabled!");
                enableProxy = false;
                proxyPort = 8080;
            }

            if (!proxyType.equals("SOCKS") && !proxyType.equals("HTTP") && !proxyType.equals("DIRECT")) {
                LogManager.warn(
                    "Tried to set proxy type to " + proxyType + " which is not valid! Proxy support disabled!");
                enableProxy = false;
                proxyType = "HTTP";
            }
        }

        if (enableProxy) {
            Proxy.Type type = Proxy.Type.HTTP;

            switch (this.proxyType) {
                case "HTTP":
                    type = Proxy.Type.HTTP;
                    break;
                case "SOCKS":
                    type = Proxy.Type.SOCKS;
                    break;
                case "DIRECT":
                    type = Proxy.Type.DIRECT;
                    break;
            }

            proxy = new Proxy(type, new InetSocketAddress(proxyHost, proxyPort));
        } else {
            proxy = Proxy.NO_PROXY;
        }
    }

    private void validateConcurrentConnections() {
        if (concurrentConnections < 1 || concurrentConnections > 100) {
            LogManager.warn("Tried to set the number of concurrent connections to " + concurrentConnections
                + " which is not valid! Must be between 1 and 100. Setting back to default of 8!");
            concurrentConnections = 8;
        }
    }

    private void validateConnectionTimeout() {
        if (connectionTimeout < 1 || connectionTimeout > 600) {
            LogManager.warn("Tried to set the number of connection timeout to " + connectionTimeout
                + " which is not valid! Must be between 1 and 600. Setting back to default of 60!");
            connectionTimeout = 60;
        }
    }

    /**
     * If dates can be shown in this format, which can be the user's own. The list of Minecraft versions reads it with
     * Joda-Time and everything else with Java, and each of them allows letters the other one doesn't.
     */
    public static boolean isDateFormat(String format) {
        if (format == null || format.trim().isEmpty() || format.length() > 50) {
            return false;
        }

        try {
            new SimpleDateFormat(format);
            DateTimeFormat.forPattern(format);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private void validateDateFormat() {
        if (!isDateFormat(dateFormat)) {
            LogManager.warn("Tried to set the date format to " + dateFormat + " which is not valid! Setting "
                + "back to default of " + Constants.DATE_FORMATS[0] + "!");
            dateFormat = Constants.DATE_FORMATS[0];
        }
    }

    private void validateInstanceTitleFormat() {
        if (!Arrays.asList(Constants.INSTANCE_TITLE_FORMATS).contains(instanceTitleFormat)) {
            LogManager.warn(
                "Tried to set the instance title format to " + instanceTitleFormat + " which is not valid! Setting "
                    + "back to default of " + Constants.INSTANCE_TITLE_FORMATS[0] + "!");
            instanceTitleFormat = Constants.INSTANCE_TITLE_FORMATS[0];
        }

        if (showPackNameAndVersion != null) {
            if (showPackNameAndVersion) {
                instanceTitleFormat = Constants.INSTANCE_TITLE_FORMATS[0];
            } else {
                instanceTitleFormat = Constants.INSTANCE_TITLE_FORMATS[1];
            }

            showPackNameAndVersion = null;
            save();
        }
    }

    public void validateBackupsPath() {
        if (backupsPath != null) {
            try {
                Path backupsPathPath = Paths.get(backupsPath);

                // set to null if path is not a directory that exists
                if (!Files.exists(backupsPathPath) || !Files.isDirectory(backupsPathPath)) {
                    LogManager.warn("Backups Path Is Incorrect! Deleting setting!");
                    backupsPath = null;
                }
            } catch (Exception e) {
                LogManager.warn("Backups Path Is Incorrect! Deleting setting!");
                backupsPath = null;
            }
        }
    }

    public void save() {
        try (OutputStreamWriter fileWriter = new OutputStreamWriter(
            Files.newOutputStream(FileSystem.SETTINGS), StandardCharsets.UTF_8)) {
            Gsons.DEFAULT.toJson(this, fileWriter);
        } catch (IOException e) {
            LogManager.logStackTrace("Error saving settings", e);
        }

        try {
            Timestamper.updateDateFormat(dateFormat);
        } catch (Exception e) {
            LogManager.logStackTrace("Error updating date format to " + dateFormat, e);
        }
    }
}
