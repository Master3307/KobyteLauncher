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
package com.atlauncher.gui.tabs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JLayer;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.minecraft.VersionManifestVersion;
import com.atlauncher.evnt.listener.RelocalizationListener;
import com.atlauncher.evnt.listener.ThemeListener;
import com.atlauncher.evnt.manager.RelocalizationManager;
import com.atlauncher.evnt.manager.ThemeManager;
import com.atlauncher.gui.WheelScrollLayerUI;
import com.atlauncher.gui.components.LineIcon;
import com.atlauncher.gui.components.Page;
import com.atlauncher.gui.panels.packbrowser.CurseForgePacksPanel;
import com.atlauncher.gui.panels.packbrowser.FTBPacksPanel;
import com.atlauncher.gui.panels.packbrowser.KobytePacksPanel;
import com.atlauncher.gui.panels.packbrowser.ModrinthPacksPanel;
import com.atlauncher.gui.panels.packbrowser.PackBrowserPlatformPanel;
import com.atlauncher.gui.panels.packbrowser.PacksBrowserTabTitlePanel;
import com.atlauncher.gui.panels.packbrowser.TechnicPacksPanel;
import com.atlauncher.managers.ConfigManager;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.MinecraftManager;
import com.atlauncher.network.Analytics;
import com.atlauncher.network.analytics.AnalyticsEvent;
import com.atlauncher.utils.ComboItem;
import com.atlauncher.utils.Utils;
import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.icons.FlatSearchIcon;

/**
 * Everything to get a new pack: creating or importing one is the first entry on the left, below it are the platforms
 * to download from.
 */
public final class PacksBrowserTab extends JPanel implements Tab, RelocalizationListener, ThemeListener {
    private final JPanel actionsPanel = new JPanel();

    private final JPanel minecraftVersionPanel = new JPanel();
    private final JLabel minecraftVersionLabel = new JLabel(GetText.tr("Minecraft:"));
    private final JComboBox<ComboItem<String>> minecraftVersionComboBox = new JComboBox<>();

    private final JPanel categoriesPanel = new JPanel();
    private final JLabel categoriesLabel = new JLabel(GetText.tr("Category:"));
    private final JComboBox<ComboItem<String>> categoriesComboBox = new JComboBox<>();

    private final JPanel sortPanel = new JPanel();
    private final JLabel sortLabel = new JLabel(GetText.tr("Sort:"));
    private final JComboBox<ComboItem<String>> sortComboBox = new JComboBox<>();
    private boolean sortDescending = true;
    private final JButton ascendingSortButton = new JButton(Utils.getIconImage(App.THEME.getIconPath("ascending")));
    private final JButton descendingSortButton = new JButton(Utils.getIconImage(App.THEME.getIconPath("descending")));

    private final JTextField searchField = new JTextField(16);
    private final JButton addManuallyButton = new JButton(GetText.tr("Add Manually"));

    private final JPanel platformHeader = new JPanel(new BorderLayout());
    private final JPanel platformMessageJPanel = new JPanel(new BorderLayout());
    private final JLabel platformMessageJLabel = new JLabel();

    private final JTabbedPane platformTabbedPane = new JTabbedPane();
    private final JLabel createLabel = new JLabel(GetText.tr("Create Or Import"), LineIcon.ADD.at(36),
        SwingConstants.CENTER);
    /**
     * The platform the user looked at last
     */
    private int lastPlatform = 1;
    private final PackBrowserPlatformPanel curseForgePacksPanel = new CurseForgePacksPanel();
    private final PackBrowserPlatformPanel ftbPacksPanel = new FTBPacksPanel();
    private final PackBrowserPlatformPanel kobytePacksPanel = new KobytePacksPanel();
    private final PackBrowserPlatformPanel modrinthPacksPanel = new ModrinthPacksPanel();
    private final PackBrowserPlatformPanel technicPacksPanel = new TechnicPacksPanel();

    private JScrollPane scrollPane;
    private JLayer<JScrollPane> layerForScrollPane;
    private final JPanel contentPanel = new JPanel();

    private boolean loading = false;
    private boolean reloadAfterLoading = false;
    private int page = 1;

    private Timer tabsEnabledTimer = null;

    public PacksBrowserTab() {
        super(new BorderLayout());
        setName("packsBrowserPanel");
        RelocalizationManager.addListener(this);
        ThemeManager.addListener(this);

        initComponents();
    }

    /**
     * Opens this page from another one
     *
     * @param isDownload whether to show the platforms, or how to create and import a pack
     */
    public static void open(boolean isDownload) {
        PacksBrowserTab tab = (PacksBrowserTab) App.launcherFrame.tabbedPane
            .getComponentAt(UIConstants.LAUNCHER_CREATE_PACK_TAB);
        if (isDownload != (tab.getSelectedPlatform() != null)) {
            tab.platformTabbedPane.setSelectedIndex(isDownload ? Math.min(tab.lastPlatform, tab.platformTabbedPane.getTabCount() - 1) : 0);
        }
        App.navigate(UIConstants.LAUNCHER_CREATE_PACK_TAB);
    }

    /**
     * @return null while creating and importing is shown
     */
    @Nullable
    private PackBrowserPlatformPanel getSelectedPlatform() {
        Component selected = platformTabbedPane.getSelectedComponent();
        return selected instanceof PackBrowserPlatformPanel ? (PackBrowserPlatformPanel) selected : null;
    }

    private void initComponents() {
        actionsPanel.setLayout(new BorderLayout());
        actionsPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 2, 12));
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        actionsPanel.add(filters, BorderLayout.WEST);
        JPanel search = new JPanel();
        search.setLayout(new BoxLayout(search, BoxLayout.X_AXIS));
        actionsPanel.add(search, BorderLayout.EAST);

        minecraftVersionPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 4, 0));
        minecraftVersionPanel.add(minecraftVersionLabel);
        minecraftVersionPanel.add(minecraftVersionComboBox);
        filters.add(minecraftVersionPanel);

        minecraftVersionComboBox.addActionListener(e -> startLoading());

        categoriesPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 4, 0));
        categoriesPanel.add(categoriesLabel);
        categoriesPanel.add(categoriesComboBox);
        filters.add(categoriesPanel);

        categoriesComboBox.addActionListener(e -> startLoading());

        sortPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 4, 0));
        sortPanel.add(sortLabel);
        sortPanel.add(sortComboBox);
        sortPanel.add(ascendingSortButton);
        sortPanel.add(descendingSortButton);
        ascendingSortButton.setVisible(false);
        filters.add(sortPanel);

        sortComboBox.addActionListener(e -> {
            // nothing is selected while the list is being filled
            if (sortComboBox.getSelectedItem() != null) {
                String newSort = ((ComboItem<String>) sortComboBox.getSelectedItem()).getValue();

                PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();
                setSortOrder(selectedPanel.getSortFieldsDefaultOrder().getOrDefault(newSort, true));

                startLoading();
            }
        });

        ascendingSortButton.addActionListener(e -> {
            setSortOrder(true);
            startLoading();
        });

        descendingSortButton.addActionListener(e -> {
            setSortOrder(false);
            startLoading();
        });

        searchField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                if (e.getKeyChar() == KeyEvent.VK_ENTER) {
                    executeSearch();
                }
            }
        });
        searchField.putClientProperty("JTextField.placeholderText", GetText.tr("Search"));
        searchField.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
        searchField.putClientProperty("JTextField.showClearButton", true);
        searchField.putClientProperty("JTextField.clearCallback", (Runnable) () -> {
            searchField.setText("");
            executeSearch();
        });
        search.add(searchField);
        search.add(Box.createHorizontalStrut(6));

        addManuallyButton.addActionListener(e -> {
            PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();

            String id = DialogManager.okDialog().setTitle(GetText.tr("Add Pack By ID/Slug/URL"))
                .setContent(GetText.tr("Enter an ID/slug/url for a pack to add manually:")).showInput();

            if (id != null && !id.isEmpty()) {
                selectedPanel.addById(id);
            }
        });
        search.add(addManuallyButton);

        // content panel

        contentPanel.setLayout(new GridBagLayout());

        // platform message panel
        platformMessageJLabel.putClientProperty(FlatClientProperties.STYLE, "foreground: $Component.warning.focusedBorderColor");
        platformMessageJLabel.setBorder(BorderFactory.createEmptyBorder(8, 12, 4, 12));
        platformMessageJPanel.add(platformMessageJLabel, BorderLayout.CENTER);
        platformHeader.add(actionsPanel, BorderLayout.NORTH);
        platformHeader.add(platformMessageJPanel, BorderLayout.CENTER);

        // scrollpane

        scrollPane = new JScrollPane(Page.atTop(contentPanel), JScrollPane.VERTICAL_SCROLLBAR_ALWAYS,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.getVerticalScrollBar().addAdjustmentListener(e -> {
            PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();

            if (selectedPanel != null && !loading && selectedPanel.hasPagination() && selectedPanel.hasMorePages()) {
                int maxValue = scrollPane.getVerticalScrollBar().getMaximum()
                    - scrollPane.getVerticalScrollBar().getVisibleAmount();
                int currentValue = scrollPane.getVerticalScrollBar().getValue();

                if ((float) currentValue / (float) maxValue > 0.9f) {
                    loadMorePacks();
                }
            }
        });

        layerForScrollPane = new JLayer<>(scrollPane, new WheelScrollLayerUI());

        // tabs

        platformTabbedPane.setTabPlacement(SwingConstants.LEFT);

        createLabel.setHorizontalTextPosition(SwingConstants.CENTER);
        createLabel.setVerticalTextPosition(SwingConstants.BOTTOM);
        platformTabbedPane.add(new CreatePackTab());
        platformTabbedPane.setTabComponentAt(0, createLabel);

        int index = 1;

        if (ConfigManager.getConfigItem("platforms.curseforge.modpacksEnabled", true)) {
            platformTabbedPane.add(curseForgePacksPanel);
            platformTabbedPane.setTabComponentAt(index++, new PacksBrowserTabTitlePanel("CurseForge"));
        }

        if (ConfigManager.getConfigItem("platforms.ftb.modpacksEnabled", true)) {
            platformTabbedPane.add(ftbPacksPanel);
            platformTabbedPane.setTabComponentAt(index++, new PacksBrowserTabTitlePanel("FTB"));
        }

        if (ConfigManager.getConfigItem("platforms.kobyte.modpacksEnabled", true)) {
            platformTabbedPane.add(kobytePacksPanel);
            platformTabbedPane.setTabComponentAt(index++, new PacksBrowserTabTitlePanel("Kobyte"));
        }

        if (ConfigManager.getConfigItem("platforms.modrinth.modpacksEnabled", true)) {
            platformTabbedPane.add(modrinthPacksPanel);
            platformTabbedPane.setTabComponentAt(index++, new PacksBrowserTabTitlePanel("Modrinth"));
        }

        if (ConfigManager.getConfigItem("platforms.technic.modpacksEnabled", true)) {
            platformTabbedPane.add(technicPacksPanel);
            platformTabbedPane.setTabComponentAt(index++, new PacksBrowserTabTitlePanel("Technic"));
        }

        // only what is somewhere in the window gets the new colours when the theme changes
        if (platformTabbedPane.getTabCount() > 1) {
            showPacksIn((PackBrowserPlatformPanel) platformTabbedPane.getComponentAt(1));
        }

        platformTabbedPane.addChangeListener(e -> {
            PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();

            if (selectedPanel == null) {
                return;
            }
            lastPlatform = platformTabbedPane.getSelectedIndex();

            // send analytics page view
            Analytics.sendScreenView(selectedPanel.getPlatformName() + " Platform Packs");

            afterTabChange();
            System.gc();
        });

        add(platformTabbedPane, BorderLayout.CENTER);
    }

    /**
     * Loads the packs for the current choices. While something is loading, it waits, so the last choice always wins.
     */
    private void startLoading() {
        if (getSelectedPlatform() == null) {
            return;
        }
        if (loading) {
            reloadAfterLoading = true;
            return;
        }

        reloadAfterLoading = false;
        loading = true;
        page = 1;

        // disable the tabs
        disableTabsWhileLoading();

        load(true);
    }

    private void finishLoading() {
        loading = false;
        enableTabsAfterLoading();

        if (reloadAfterLoading) {
            startLoading();
        }
    }

    private void disableTabsWhileLoading() {
        if (tabsEnabledTimer != null && tabsEnabledTimer.isRunning()) {
            tabsEnabledTimer.stop();
        }
        platformTabbedPane.setEnabled(false);
        tabsEnabledTimer = new Timer(30000, e2 -> platformTabbedPane.setEnabled(true));
        tabsEnabledTimer.setRepeats(false);
        tabsEnabledTimer.start();
    }

    private void enableTabsAfterLoading() {
        if (tabsEnabledTimer != null && tabsEnabledTimer.isRunning()) {
            tabsEnabledTimer.stop();
        }
        platformTabbedPane.setEnabled(true);
    }

    private void showPacksIn(PackBrowserPlatformPanel platform) {
        platform.add(platformHeader, BorderLayout.NORTH);
        platform.add(layerForScrollPane, BorderLayout.CENTER);
    }

    private void afterTabChange() {
        // add the scrollPane to the newly selected panel
        PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();
        showPacksIn(selectedPanel);

        // clear search
        searchField.setText("");

        // reset page
        loading = true;
        page = 1;

        // disable the tabs
        disableTabsWhileLoading();

        // remove minecraft version, category and sort values
        minecraftVersionComboBox.removeAllItems();
        categoriesComboBox.removeAllItems();
        sortComboBox.removeAllItems();

        // add in minecraft versions combo box items if the platform supports it
        if (selectedPanel.supportsMinecraftVersionFiltering()) {
            minecraftVersionComboBox.addItem(new ComboItem<>(null, GetText.tr("All Versions")));

            List<VersionManifestVersion> versionsToShow = !selectedPanel
                .getSupportedMinecraftVersionsForFiltering().isEmpty()
                ? selectedPanel.getSupportedMinecraftVersionsForFiltering()
                : MinecraftManager
                .getFilteredMinecraftVersions(
                    selectedPanel.getSupportedMinecraftVersionTypesForFiltering());

            for (VersionManifestVersion mv : versionsToShow) {
                if (mv != null) {
                    minecraftVersionComboBox.addItem(new ComboItem<>(mv.id, mv.id));
                }
            }
        }

        // add in categories combo box items if the platform supports it
        if (selectedPanel.hasCategories()) {
            categoriesComboBox.addItem(new ComboItem<>(null, GetText.tr("All Categories")));
            new Thread(() -> {
                Map<String, String> categories = selectedPanel.getCategoryFields();
                SwingUtilities.invokeLater(() -> {
                    if (platformTabbedPane.getSelectedComponent() == selectedPanel) {
                        categories.forEach((key, name) -> categoriesComboBox.addItem(new ComboItem<>(key, name)));
                    }
                });
            }).start();
        }

        // add in sort combo box items if the platform supports it
        if (selectedPanel.hasSort()) {
            for (Map.Entry<String, String> entry : selectedPanel.getSortFields().entrySet()) {
                sortComboBox.addItem(new ComboItem<>(entry.getKey(), entry.getValue()));
            }
        }

        if (selectedPanel.supportsSortOrder()) {
            String newSort = ((ComboItem<String>) sortComboBox.getSelectedItem()).getValue();

            setSortOrder(selectedPanel.getSortFieldsDefaultOrder().getOrDefault(newSort, true));
        } else {
            setSortOrder(true);
        }

        // hide minecraft version/sort/category if not needed
        searchField.setVisible(selectedPanel.supportsSearch());
        minecraftVersionPanel.setVisible(selectedPanel.supportsMinecraftVersionFiltering());
        categoriesPanel.setVisible(selectedPanel.hasCategories());
        sortPanel.setVisible(selectedPanel.hasSort());
        ascendingSortButton.setVisible(selectedPanel.supportsSortOrder() && !sortDescending);
        descendingSortButton.setVisible(selectedPanel.supportsSortOrder() && sortDescending);
        addManuallyButton.setVisible(selectedPanel.supportsManualAdding());

        String platformMessage = selectedPanel.getPlatformMessage();
        platformMessageJPanel.setVisible(platformMessage != null);
        platformMessageJLabel.setText(new HTMLBuilder().center().text(platformMessage).build());

        // filling the lists above isn't a choice
        reloadAfterLoading = false;

        // load in the content for the platform
        load(true);
    }

    private void setSortOrder(boolean sortDescending) {
        this.sortDescending = sortDescending;
        ascendingSortButton.setVisible(!sortDescending);
        descendingSortButton.setVisible(sortDescending);
    }

    private void loadMorePacks() {
        PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();

        if (selectedPanel.hasPagination()) {
            loading = true;
            disableTabsWhileLoading();
            page += 1;

            Analytics.trackEvent(
                AnalyticsEvent.forSearchEventPlatform("add_pack", searchField.getText(), page,
                    selectedPanel.getPlatformName()));

            // load in the content for the platform
            new Thread(() -> {
                String minecraftVersion = null;
                if (selectedPanel.hasCategories()) {
                    minecraftVersion = ((ComboItem<String>) minecraftVersionComboBox.getSelectedItem()).getValue();
                }

                String category = null;
                if (selectedPanel.hasCategories()) {
                    category = ((ComboItem<String>) categoriesComboBox.getSelectedItem()).getValue();
                }

                String sort = null;
                if (selectedPanel.hasSort()) {
                    sort = ((ComboItem<String>) sortComboBox.getSelectedItem()).getValue();
                }

                // load in the content for the platform
                try {
                    selectedPanel.loadMorePacks(contentPanel, minecraftVersion, category, sort, sortDescending,
                        searchField.getText(), page);
                } finally {
                    SwingUtilities.invokeLater(this::finishLoading);
                }

                revalidate();
                repaint();
            }).start();
        }
    }

    private void executeSearch() {
        PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();

        if (!searchField.getText().isEmpty()) {
            Analytics.trackEvent(
                AnalyticsEvent.forSearchEventPlatform("add_pack", searchField.getText(), page,
                    selectedPanel.getPlatformName()));
        }

        startLoading();
    }

    private void load(boolean scrollToTop) {
        PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();

        new Thread(() -> {
            String minecraftVersion = null;
            if (selectedPanel.supportsMinecraftVersionFiltering()
                && minecraftVersionComboBox.getSelectedItem() != null) {
                minecraftVersion = ((ComboItem<String>) minecraftVersionComboBox.getSelectedItem()).getValue();
            }

            String category = null;
            if (selectedPanel.hasCategories() && categoriesComboBox.getSelectedItem() != null) {
                category = ((ComboItem<String>) categoriesComboBox.getSelectedItem()).getValue();
            }

            String sort = null;
            if (selectedPanel.hasSort() && sortComboBox.getSelectedItem() != null) {
                sort = ((ComboItem<String>) sortComboBox.getSelectedItem()).getValue();
            }

            // load in the content for the platform
            try {
                selectedPanel.load(contentPanel, minecraftVersion, category, sort, sortDescending,
                    searchField.getText(), page);
            } finally {
                SwingUtilities.invokeLater(() -> {
                    if (scrollToTop) {
                        scrollPane.getVerticalScrollBar().setValue(0);
                    }

                    finishLoading();
                });
            }

            revalidate();
            repaint();
        }).start();
    }

    public void reload() {
        platformTabbedPane.setSelectedIndex(0);
    }

    public void refresh() {
    }

    @Override
    public String getTitle() {
        return GetText.tr("Add Pack");
    }

    @Override
    public String getAnalyticsScreenViewName() {
        return "Add Pack";
    }

    @Override
    public void onRelocalization() {
        createLabel.setText(GetText.tr("Create Or Import"));
        categoriesLabel.setText(GetText.tr("Category:"));
        sortLabel.setText(GetText.tr("Sort:"));

        searchField.putClientProperty("JTextField.placeholderText", GetText.tr("Search"));
    }

    @Override
    public void onThemeChange() {
        ascendingSortButton.setIcon(Utils.getIconImage(App.THEME.getIconPath("ascending")));
        descendingSortButton.setIcon(Utils.getIconImage(App.THEME.getIconPath("descending")));
    }
}
