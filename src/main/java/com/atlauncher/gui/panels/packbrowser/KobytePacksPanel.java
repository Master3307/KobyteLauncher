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
package com.atlauncher.gui.panels.packbrowser;

import java.awt.GridBagConstraints;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import javax.swing.JPanel;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.Constants;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.KobytePack;
import com.atlauncher.data.minecraft.VersionManifestVersion;
import com.atlauncher.data.minecraft.VersionManifestVersionType;
import com.atlauncher.gui.card.NilCard;
import com.atlauncher.gui.card.packbrowser.KobytePackCard;
import com.atlauncher.managers.ConfigManager;
import com.atlauncher.network.DownloadException;
import com.atlauncher.network.NetworkClient;
import com.google.gson.reflect.TypeToken;

import okhttp3.CacheControl;

/**
 * The Kobyte tab on the Packs page. All packs are in one list on our server, so it has no pages, sorting or filters.
 */
public class KobytePacksPanel extends PackBrowserPlatformPanel {
    GridBagConstraints gbc = new GridBagConstraints(0, 0, 1, 1, 1, 0, GridBagConstraints.CENTER,
        GridBagConstraints.BOTH, UIConstants.FIELD_INSETS, 0, 0);

    @Override
    protected void loadPacks(JPanel contentPanel, String minecraftVersion, String category, String sort,
            boolean sortDescending, String search, int page) {
        List<KobytePack> packs;
        String message;
        try {
            packs = filter(NetworkClient.getCachedWithThrow(Constants.getPacksServer() + "/packs.json",
                    new TypeToken<List<KobytePack>>() {}.getType(),
                    new CacheControl.Builder().maxAge(10, TimeUnit.MINUTES).build()), search);
            message = search.isEmpty() ? GetText.tr("There are no packs here yet.")
                    : GetText.tr("There are no packs to display.<br/><br/>Try removing your search query and try again.");
        } catch (DownloadException e) {
            packs = new ArrayList<>();
            // there is no list until the first pack is added
            message = Integer.valueOf(404).equals(e.statusCode) ? GetText.tr("There are no packs here yet.")
                    : GetText.tr("The packs could not be loaded. Try again later.");
        }

        contentPanel.removeAll();

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.fill = GridBagConstraints.BOTH;

        if (packs.isEmpty()) {
            contentPanel.add(new NilCard(new HTMLBuilder().text(message).build()), gbc);
        }

        for (KobytePack pack : packs) {
            contentPanel.add(new KobytePackCard(pack), gbc);
            gbc.gridy++;
        }
    }

    /**
     * The packs with the search text in their name, in the order of the server.
     *
     * @param packs null if the server's list is empty
     */
    static List<KobytePack> filter(List<KobytePack> packs, String search) {
        if (packs == null) {
            return new ArrayList<>();
        }

        String query = search.trim().toLowerCase(Locale.ENGLISH);
        return packs.stream().filter(pack -> pack.name.toLowerCase(Locale.ENGLISH).contains(query))
                .collect(Collectors.toList());
    }

    @Override
    public void loadMorePacks(JPanel contentPanel, String minecraftVersion, String category, String sort,
            boolean sortDescending, String search, int page) {
        // the list has every pack
    }

    @Override
    public String getPlatformName() {
        return "Kobyte";
    }

    @Override
    public String getAnalyticsCategory() {
        return "KobytePack";
    }

    @Override
    public boolean supportsSearch() {
        return true;
    }

    @Override
    public boolean hasCategories() {
        return false;
    }

    @Override
    public Map<String, String> getCategoryFields() {
        return new LinkedHashMap<>();
    }

    @Override
    public boolean hasSort() {
        return false;
    }

    @Override
    public boolean supportsSortOrder() {
        return false;
    }

    @Override
    public Map<String, String> getSortFields() {
        return new LinkedHashMap<>();
    }

    @Override
    public Map<String, Boolean> getSortFieldsDefaultOrder() {
        return new LinkedHashMap<>();
    }

    @Override
    public boolean supportsMinecraftVersionFiltering() {
        return false;
    }

    @Override
    public List<VersionManifestVersionType> getSupportedMinecraftVersionTypesForFiltering() {
        List<VersionManifestVersionType> supportedTypes = new ArrayList<>();

        return supportedTypes;
    }

    @Override
    public List<VersionManifestVersion> getSupportedMinecraftVersionsForFiltering() {
        List<VersionManifestVersion> supportedTypes = new ArrayList<>();

        return supportedTypes;
    }

    @Override
    public boolean hasPagination() {
        return false;
    }

    @Override
    public boolean hasMorePages() {
        return false;
    }

    @Override
    public boolean supportsManualAdding() {
        return false;
    }

    @Override
    public void addById(String id) {}

    @Override
    public String getPlatformMessage() {
        return ConfigManager.getConfigItem("platforms.kobyte.message", null);
    }
}
