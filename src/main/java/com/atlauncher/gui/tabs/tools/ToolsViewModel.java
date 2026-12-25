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
package com.atlauncher.gui.tabs.tools;

import oshi.SystemInfo;
import oshi.hardware.GraphicsCard;
import oshi.hardware.HardwareAbstractionLayer;

import java.io.File;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.constants.Constants;
import com.atlauncher.managers.ActivityLog;
import com.atlauncher.managers.LogManager;
import com.atlauncher.network.Analytics;
import com.atlauncher.network.analytics.AnalyticsEvent;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Utils;
import com.atlauncher.viewmodel.impl.AboutTabViewModel;

public class ToolsViewModel {
    public boolean isDebugEnabled() {
        return LogManager.showDebug;
    }

    public boolean isLaunchInDebugEnabled() {
        return !OS.isUsingFlatpak() && !isDebugEnabled();
    }

    public void launchInDebug() {
        Analytics.trackEvent(AnalyticsEvent.forToolRun("debug_mode"));

        OS.relaunchInDebugMode();
    }

    public void clearDownloads() {
        ActivityLog.CLEAN_UP.write("Deleted the downloads");
        Analytics.trackEvent(AnalyticsEvent.forToolRun("download_clearer"));

        for (File file : FileSystem.DOWNLOADS.toFile().listFiles()) {
            if (!file.equals(FileSystem.TECHNIC_DOWNLOADS.toFile())) {
                Utils.delete(file);
            }
        }

        for (File file : FileSystem.TECHNIC_DOWNLOADS.toFile().listFiles()) {
            Utils.delete(file);
        }

        for (File file : FileSystem.FAILED_DOWNLOADS.toFile().listFiles()) {
            Utils.delete(file);
        }
    }

    /**
     * What somebody who helps with a problem asks for first. Leaves out everything that says who the user is, such as
     * folders with their name.
     */
    public String getSystemInfo() {
        StringBuilder info = new StringBuilder(new AboutTabViewModel().getInfo());

        try {
            SystemInfo systemInfo = OS.getSystemInfo();
            HardwareAbstractionLayer hardware = systemInfo.getHardware();
            info.append("\nSystem:\t").append(systemInfo.getOperatingSystem());
            String desktop = System.getenv("XDG_CURRENT_DESKTOP");
            if (desktop != null) {
                info.append("\nDesktop:\t").append(desktop).append(" (").append(System.getenv("XDG_SESSION_TYPE"))
                    .append(")");
            }
            info.append("\nCPU:\t").append(hardware.getProcessor().getProcessorIdentifier().getName().trim());
            info.append("\nMemory:\t").append(OS.getSystemRam()).append(" MB, ")
                .append(App.settings.maximumMemory).append(" MB for Minecraft");
            for (GraphicsCard card : hardware.getGraphicsCards()) {
                info.append("\nGraphics:\t").append(card.getName()).append(" (").append(card.getVersionInfo())
                    .append(")");
            }
        } catch (Throwable t) {
            // the library behind this doesn't know every system
            LogManager.logStackTrace("Couldn't read the hardware", t, false);
        }

        return info.toString();
    }

    public void deleteLibraries() {
        ActivityLog.CLEAN_UP.write("Deleted the libraries");
        Analytics.trackEvent(AnalyticsEvent.forToolRun("libraries_deleter"));

        for (File file : FileSystem.LIBRARIES.toFile().listFiles()) {
            Utils.delete(file);
        }
    }

    public void clearLogs() {
        ActivityLog.CLEAN_UP.write("Deleted the old logs");
        Analytics.trackEvent(AnalyticsEvent.forToolRun("log_clearer"));

        if (Files.exists(FileSystem.LOGS.resolve("old"))) {
            for (File file : FileSystem.LOGS.resolve("old").toFile().listFiles()) {
                Utils.delete(file);
            }
        }
    }

    private final String[] HOSTS = { Constants.DOWNLOAD_HOST, "launchermeta.mojang.com", "libraries.minecraft.net",
        "api.minecraftservices.com", "login.microsoftonline.com", Constants.CURSEFORGE_CORE_API_HOST,
        Constants.MODRINTH_HOST, Constants.FTB_HOST, Constants.TECHNIC_HOST, Constants.FABRIC_HOST,
        Constants.FORGE_HOST, Constants.LEGACY_FABRIC_HOST, Constants.NEOFORGE_HOST, Constants.QUILT_HOST };

    public int hostsLength() {
        return HOSTS.length;
    }

    /**
     * Writes the results to the log, nothing is sent anywhere.
     */
    public void runNetworkChecker(Consumer<Void> onTaskComplete) {
        Analytics.trackEvent(AnalyticsEvent.forToolRun("network_checker"));

        for (String host : HOSTS) {
            String addresses;

            try {
                addresses = Arrays.stream(InetAddress.getAllByName(host)).map(InetAddress::getHostAddress)
                    .collect(Collectors.joining(", "));
            } catch (UnknownHostException e) {
                addresses = "not found";
            }

            LogManager.info(String.format("Network test of %s%nAddresses: %s%nPing: %s%nRoute: %s", host, addresses,
                Utils.pingAddress(host), Utils.traceRoute(host)));
            onTaskComplete.accept(null);
        }
    }
}
