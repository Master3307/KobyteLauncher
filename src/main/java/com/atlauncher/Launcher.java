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
package com.atlauncher;

import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.net.URLDecoder;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

import javax.swing.JFrame;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.Constants;
import com.atlauncher.data.Instance;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.AccountManager;
import com.atlauncher.managers.ConfigManager;
import com.atlauncher.managers.CurseForgeUpdateManager;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.FTBUpdateManager;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.LWJGLManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.managers.MinecraftManager;
import com.atlauncher.managers.ModrinthModpackUpdateManager;
import com.atlauncher.managers.OfflineDocs;
import com.atlauncher.managers.PerformanceManager;
import com.atlauncher.managers.ServerManager;
import com.atlauncher.managers.TechnicModpackUpdateManager;
import com.atlauncher.network.Analytics;
import com.atlauncher.network.LauncherUpdate;
import com.atlauncher.network.analytics.AnalyticsEvent;
import com.atlauncher.packs.KobytePacks;
import com.atlauncher.sync.BackgroundSync;
import com.atlauncher.utils.Hashing;
import com.atlauncher.utils.Java;
import com.atlauncher.utils.OS;

public class Launcher {
    // Holding update data
    private LauncherUpdate latestUpdate; // Latest release on our own server

    // UI things
    private JFrame parent; // Parent JFrame of the actual Launcher

    // Update thread
    private Thread updateThread;

    // Minecraft tracking variables
    private Process minecraftProcess = null; // The process minecraft is running on
    public boolean minecraftLaunched = false; // If Minecraft has been Launched
    public Instance lastInstanceCrash = null; // The last instance that crashed
    public Date lastInstanceCrashTime = null; // The time the last instance crashed

    public void loadEverything() {
        PerformanceManager.start();
        checkForLauncherUpdate();

        ConfigManager.loadConfig(); // Load the config

        MinecraftManager.loadMinecraftVersions(); // Load info about the different Minecraft versions
        MinecraftManager.loadJavaRuntimes(); // Load info about the different java runtimes
        LWJGLManager.loadLWJGLVersions(); // Load info about the different LWJGL versions

        AccountManager.loadAccounts(); // Load the saved Accounts

        InstanceManager.loadInstances(); // Load the users installed Instances

        ServerManager.loadServers(); // Load the users installed servers

        App.TASKPOOL.execute(OfflineDocs::save);

        if (OS.isWindows() && !Java.is64Bit() && OS.is64Bit()) {
            LogManager.warn("You're using 32 bit Java on a 64 bit Windows install!");

            int ret = DialogManager.yesNoDialog().setTitle(GetText.tr("Running 32 Bit Java on 64 Bit Windows"))
                .setContent(new HTMLBuilder().center().text(GetText.tr(
                        "We have detected that you're running 64 bit Windows but not 64 bit Java.<br/><br/>This will cause severe issues playing all packs if not fixed.<br/><br/>Do you want to close the launcher and learn how to fix this issue now?"))
                    .build())
                .setType(DialogManager.ERROR).show();

            if (ret == 0) {
                OS.openWebBrowser("https://adoptium.net/temurin/releases/");
                System.exit(0);
            }
        }

        checkForExternalPackUpdates();

        PerformanceManager.end();
    }

    public boolean launcherHasUpdate() {
        if (!LauncherUpdate.isEnabled()) {
            return false;
        }

        try {
            this.latestUpdate = LauncherUpdate.getLatest();
            return Constants.VERSION.needsUpdate(this.latestUpdate.getVersion());
        } catch (IOException e) {
            // no internet, or no release yet
            LogManager.info("Could not check for a launcher update: " + e.getMessage());
            return false;
        } catch (GeneralSecurityException | RuntimeException e) {
            LogManager.logStackTrace("Exception when checking for a launcher update!", e);
            return false;
        }
    }

    public void downloadUpdate() {
        try {
            File thisFile = new File(Update.class.getProtectionDomain().getCodeSource().getLocation().getPath());
            String path = thisFile.getCanonicalPath();
            path = URLDecoder.decode(path, "UTF-8");
            LauncherUpdate.ReleaseFile update = this.latestUpdate.getFile(path.contains(".exe"));
            String saveAs = thisFile.getName();
            File newFile = FileSystem.TEMP.resolve(saveAs).toFile();
            LogManager.info("Downloading Launcher Update");
            Analytics.trackEvent(AnalyticsEvent.simpleEvent("launcher_update"));

            ProgressDialog<Boolean> progressDialog = new ProgressDialog<>(GetText.tr("Downloading Launcher Update"), 1,
                GetText.tr("Downloading Launcher Update"));
            progressDialog.addThread(new Thread(() -> {
                com.atlauncher.network.Download download = com.atlauncher.network.Download.build()
                    .setUrl(update.getUrl()).hash(update.getSha256()).size(update.getSize())
                    .withHttpClient(Network.createProgressClient(progressDialog)).downloadTo(newFile.toPath());

                progressDialog.setTotalBytes(download.getFilesize());

                try {
                    download.downloadFile();
                    if (!Hashing.sha256(newFile.toPath()).toString().equalsIgnoreCase(update.getSha256())) {
                        throw new IOException("The downloaded update doesn't match its hash");
                    }
                } catch (IOException e) {
                    LogManager.logStackTrace("Failed to download update", e);
                    progressDialog.setReturnValue(false);
                    progressDialog.close();
                    return;
                }

                progressDialog.setReturnValue(true);
                progressDialog.doneTask();
                progressDialog.close();
            }));
            progressDialog.start();

            if (Boolean.TRUE.equals(progressDialog.getReturnValue())) {
                runUpdate(path, newFile.getAbsolutePath());
            }
        } catch (IOException e) {
            LogManager.logStackTrace(e);
        }
    }

    public void runUpdate(String currentPath, String temporaryUpdatePath) {
        List<String> arguments = new ArrayList<>();

        String path = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        if (OS.isWindows()) {
            path += "w";
        }
        arguments.add(path);
        arguments.add("-cp");
        arguments.add(temporaryUpdatePath);
        arguments.add("com.atlauncher.Update");
        arguments.add(currentPath);
        arguments.add(temporaryUpdatePath);

        // pass in all the original arguments
        arguments.addAll(Arrays.asList(App.PASSED_ARGS));

        ProcessBuilder processBuilder = new ProcessBuilder();
        processBuilder.command(arguments);

        LogManager.info("Running launcher update with command " + arguments);

        try {
            processBuilder.start();
        } catch (IOException e) {
            LogManager.logStackTrace(e);
        }

        Analytics.endSession();
        System.exit(0);
    }

    public void checkForExternalPackUpdates() {
        if (updateThread != null && updateThread.isAlive()) {
            updateThread.interrupt();
        }

        updateThread = new Thread(() -> {
            if (InstanceManager.getInstances().stream().anyMatch(Instance::isFTBPack)) {
                FTBUpdateManager.checkForUpdates();
            }
            if (InstanceManager.getInstances().stream().anyMatch(Instance::isCurseForgePack)) {
                CurseForgeUpdateManager.checkForUpdates();
            }
            if (InstanceManager.getInstances().stream().anyMatch(Instance::isTechnicPack)) {
                TechnicModpackUpdateManager.checkForUpdates();
            }
            if (InstanceManager.getInstances().stream().anyMatch(Instance::isModrinthPack)) {
                ModrinthModpackUpdateManager.checkForUpdates();
            }
            if (InstanceManager.getInstances().stream().anyMatch(Instance::isKobytePack)) {
                KobytePacks.checkForUpdates();
            }
        });
        updateThread.start();
    }

    public void updateData() {
        updateData(false);
    }

    public void updateData(boolean force) {
        App.TASKPOOL.execute(this::checkForExternalPackUpdates);
        checkForLauncherUpdate();

        MinecraftManager.loadMinecraftVersions(); // Load info about the different Minecraft versions
        MinecraftManager.loadJavaRuntimes(); // Load info about the different java runtimes
    }

    private void checkForLauncherUpdate() {
        PerformanceManager.start();

        LogManager.debug("Checking for launcher update");
        if (launcherHasUpdate()) {
            if (App.noLauncherUpdate) {
                int ret = DialogManager.okDialog().setTitle(GetText.tr("Launcher Update Available"))
                    .setContent(new HTMLBuilder().center().split(80).text(GetText.tr(
                            "An update to the launcher is available. Please update via your package manager or manually by visiting {0} to get the latest features and bug fixes.",
                            Constants.LAUNCHER_DOWNLOADS_URL))
                        .build())
                    .addOption(GetText.tr("Visit Downloads Page")).setType(DialogManager.INFO).show();

                if (ret == 1) {
                    OS.openWebBrowser(Constants.LAUNCHER_DOWNLOADS_URL);
                }

                return;
            }

            if (!App.wasUpdated) {
                downloadUpdate(); // Update the Launcher
            } else {
                DialogManager.okDialog().setTitle(GetText.tr("Update Failed!"))
                    .setContent(new HTMLBuilder().center()
                        .text(GetText.tr("Update failed. Please click Ok to close "
                            + "the launcher and open up the downloads page.<br/><br/>Download "
                            + "the update and replace the old exe/jar file."))
                        .build())
                    .setType(DialogManager.ERROR).show();
                OS.openWebBrowser(Constants.LAUNCHER_DOWNLOADS_URL);
                Analytics.endSession();
                System.exit(0);
            }
        }
        LogManager.debug("Finished checking for launcher update");
        PerformanceManager.end();
    }

    /**
     * Sets the main parent JFrame reference for the Launcher
     *
     * @param parent The Launcher main JFrame
     */
    public void setParentFrame(JFrame parent) {
        this.parent = parent;
    }

    public void setMinecraftLaunched(boolean launched) {
        this.minecraftLaunched = launched;
        if (!launched) {
            // Instance paused it before the start
            BackgroundSync.resume(BackgroundSync.GAME);
        }
        if (App.TRAY_MENU != null) {
            App.TRAY_MENU.setMinecraftLaunched(launched);
        }
    }

    /**
     * Returns the JFrame reference of the main Launcher
     *
     * @return Main JFrame of the Launcher
     */
    public Window getParent() {
        return this.parent;
    }

    public void showKillMinecraft(Process minecraft) {
        this.minecraftProcess = minecraft;
        this.lastInstanceCrash = null;
        this.lastInstanceCrashTime = null;
        App.console.showKillMinecraft();
    }

    /**
     * If the user ended Minecraft here, which looks like a crash otherwise
     */
    public boolean wasMinecraftKilled() {
        return this.minecraftProcess == null;
    }

    public void hideKillMinecraft() {
        App.console.hideKillMinecraft();
    }

    public void killMinecraft() {
        if (this.minecraftProcess != null) {
            LogManager.error("Killing Minecraft");

            this.minecraftProcess.destroy();
            this.minecraftProcess = null;
        } else {
            LogManager.error("Cannot kill Minecraft as there is no instance open!");
        }
    }

    public void setLastInstanceCrash(Instance instance) {
        this.lastInstanceCrash = instance;
        this.lastInstanceCrashTime = new Date();
    }
}
