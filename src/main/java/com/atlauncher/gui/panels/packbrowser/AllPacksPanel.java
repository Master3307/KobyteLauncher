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
package com.atlauncher.gui.panels.packbrowser;

import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import javax.swing.JPanel;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.minecraft.VersionManifestVersion;
import com.atlauncher.data.minecraft.VersionManifestVersionType;
import com.atlauncher.gui.card.NilCard;
import com.atlauncher.gui.components.Card;
import com.atlauncher.managers.LogManager;

/**
 * Searches all platforms at once. The first results of each come first, then the second ones and so on, because no
 * platform says how well a result fits.
 */
public class AllPacksPanel extends PackBrowserPlatformPanel {
    private final List<PackBrowserPlatformPanel> platforms;
    private int row;

    /**
     * @param platforms only for this page, because each remembers how far it has loaded
     */
    public AllPacksPanel(List<PackBrowserPlatformPanel> platforms) {
        this.platforms = platforms;
    }

    @Override
    protected void loadPacks(JPanel contentPanel, String minecraftVersion, String category, String sort,
        boolean sortDescending, String search, int page) {
        List<Component> cards = search(platforms, minecraftVersion, search, page);
        contentPanel.removeAll();
        row = 0;
        if (cards.isEmpty()) {
            cards.add(new NilCard(new HTMLBuilder().text(GetText
                .tr("There are no packs to display.<br/><br/>Try removing your search query and try again.")).build()));
        }
        add(contentPanel, cards);
    }

    @Override
    public void loadMorePacks(JPanel contentPanel, String minecraftVersion, String category, String sort,
        boolean sortDescending, String search, int page) {
        add(contentPanel, search(platforms.stream().filter(PackBrowserPlatformPanel::hasMorePages)
            .collect(Collectors.toList()), minecraftVersion, search, page));
    }

    private void add(JPanel contentPanel, List<Component> cards) {
        for (Component card : cards) {
            contentPanel.add(card, new GridBagConstraints(0, row++, 1, 1, 1, 0, GridBagConstraints.CENTER,
                GridBagConstraints.BOTH, UIConstants.FIELD_INSETS, 0, 0));
        }
    }

    /**
     * Asks all of them at the same time. One that doesn't answer is left out.
     */
    private static List<Component> search(List<PackBrowserPlatformPanel> platforms, String minecraftVersion,
        String search, int page) {
        if (platforms.isEmpty()) {
            return new ArrayList<>();
        }
        ExecutorService threads = Executors.newFixedThreadPool(platforms.size());
        try {
            List<CompletableFuture<List<Component>>> results = new ArrayList<>();
            for (PackBrowserPlatformPanel platform : platforms) {
                results.add(CompletableFuture.supplyAsync(() -> search(platform, minecraftVersion, search, page),
                    threads));
            }
            return mix(results.stream().map(CompletableFuture::join).collect(Collectors.toList()));
        } finally {
            threads.shutdown();
        }
    }

    private static List<Component> search(PackBrowserPlatformPanel platform, String minecraftVersion, String search,
        int page) {
        List<Component> cards = new ArrayList<>();
        try {
            JPanel packs = new JPanel(new GridBagLayout());
            String sort = platform.getSortFields().keySet().stream().findFirst().orElse(null);
            platform.loadPacks(packs, minecraftVersion, null, sort,
                platform.getSortFieldsDefaultOrder().getOrDefault(sort, true), search, page);
            for (Component card : packs.getComponents()) {
                if (!(card instanceof NilCard)) {
                    ((Card) card).setSource(platform.getPlatformName());
                    cards.add(card);
                }
            }
        } catch (RuntimeException e) {
            LogManager.logStackTrace("Could not search " + platform.getPlatformName(), e);
        }
        return cards;
    }

    /**
     * One of each list in turn
     */
    static <T> List<T> mix(List<List<T>> lists) {
        List<T> mixed = new ArrayList<>();
        int longest = lists.stream().mapToInt(List::size).max().orElse(0);
        for (int i = 0; i < longest; i++) {
            for (List<T> list : lists) {
                if (i < list.size()) {
                    mixed.add(list.get(i));
                }
            }
        }
        return mixed;
    }

    @Override
    public String getPlatformName() {
        return "UnifiedModPackSearch";
    }

    @Override
    public String getPlatformMessage() {
        return null;
    }

    @Override
    public String getAnalyticsCategory() {
        return "AllPacks";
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
    public Map<String, String> getSortFields() {
        return new LinkedHashMap<>();
    }

    @Override
    public Map<String, Boolean> getSortFieldsDefaultOrder() {
        return new LinkedHashMap<>();
    }

    @Override
    public boolean supportsSortOrder() {
        return false;
    }

    /**
     * Not all platforms can do it, and packs for other versions between the right ones would only confuse
     */
    @Override
    public boolean supportsMinecraftVersionFiltering() {
        return false;
    }

    @Override
    public List<VersionManifestVersionType> getSupportedMinecraftVersionTypesForFiltering() {
        return new ArrayList<>();
    }

    @Override
    public List<VersionManifestVersion> getSupportedMinecraftVersionsForFiltering() {
        return new ArrayList<>();
    }

    @Override
    public boolean supportsManualAdding() {
        return false;
    }

    @Override
    public void addById(String id) {}

    @Override
    public boolean hasPagination() {
        return true;
    }

    @Override
    public boolean hasMorePages() {
        return platforms.stream().anyMatch(PackBrowserPlatformPanel::hasMorePages);
    }
}
