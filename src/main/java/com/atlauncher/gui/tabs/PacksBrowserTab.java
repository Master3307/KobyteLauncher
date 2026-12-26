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
import java.awt.Graphics;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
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
import javax.swing.UIManager;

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
import com.atlauncher.gui.components.ScaledIcon;
import com.atlauncher.gui.panels.LoadingPanel;
import com.atlauncher.gui.panels.packbrowser.AllPacksPanel;
import com.atlauncher.gui.panels.packbrowser.CurseForgePacksPanel;
import com.atlauncher.gui.panels.packbrowser.FTBPacksPanel;
import com.atlauncher.gui.panels.packbrowser.KobytePacksPanel;
import com.atlauncher.gui.panels.packbrowser.ModrinthPacksPanel;
import com.atlauncher.gui.panels.packbrowser.PackBrowserPlatformPanel;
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
 * Everything to get a new pack: creating or importing one is the first entry on the left, then come the instances of
 * other launchers, and below them the platforms to download from.
 */
public final class PacksBrowserTab extends JPanel implements Tab, RelocalizationListener, ThemeListener {
    private static final int TAB_ICON_SIZE = 20;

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

    /**
     * An empty entry that nobody can choose, between what works with any pack and the platforms
     */
    private final JPanel separator = new JPanel();
    private final JTabbedPane platformTabbedPane = new JTabbedPane() {
        @Override
        public void paint(Graphics g) {
            super.paint(g);
            int index = indexOfComponent(separator);
            Rectangle bounds = index == -1 ? null : getBoundsAt(index);
            if (bounds != null) {
                g.setColor(UIManager.getColor("Separator.foreground"));
                g.fillRect(bounds.x + 12, bounds.y + bounds.height / 2, bounds.width - 24, 1);
            }
        }
    };

    private JScrollPane scrollPane;
    private JLayer<JScrollPane> layerForScrollPane;
    /**
     * The packs on the page. Each search gets a new one, so that a slow answer can't mix with that of another platform.
     */
    private JPanel contentPanel;

    /**
     * The platforms that didn't answer yet. Each is asked only once at a time.
     */
    private final Set<PackBrowserPlatformPanel> loading = new HashSet<>();
    private boolean reloadAfterLoading = false;
    /**
     * While the lists for a platform are filled, which isn't a choice of the user
     */
    private boolean isFilling = false;
    private int page = 1;

    public PacksBrowserTab() {
        super(new BorderLayout());
        setName("packsBrowserPanel");
        RelocalizationManager.addListener(this);
        ThemeManager.addListener(this);

        initComponents();
    }

    /**
     * Opens this page from another one
     */
    public static void open() {
        PacksBrowserTab tab = (PacksBrowserTab) App.launcherFrame.tabbedPane
            .getComponentAt(UIConstants.LAUNCHER_CREATE_PACK_TAB);
        tab.platformTabbedPane.setSelectedIndex(0);
        App.navigate(UIConstants.LAUNCHER_CREATE_PACK_TAB);
    }

    /**
     * @return null while something else than packs to download is shown
     */
    @Nullable
    private PackBrowserPlatformPanel getSelectedPlatform() {
        Component selected = platformTabbedPane.getSelectedComponent();
        return selected instanceof PackBrowserPlatformPanel ? (PackBrowserPlatformPanel) selected : null;
    }

    /**
     * The names depend on the language, the pictures and their size on the theme
     */
    private void nameTabs() {
        // the ATLauncher theme has its list back: big pictures with the name below
        boolean isBig = UIManager.getBoolean("Launcher.originalLayout");
        int size = isBig ? 50 : TAB_ICON_SIZE;
        platformTabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_ICON_PLACEMENT,
            isBig ? SwingConstants.TOP : SwingConstants.LEADING);
        platformTabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_ALIGNMENT,
            isBig ? SwingConstants.CENTER : SwingConstants.LEADING);
        platformTabbedPane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_HEIGHT, isBig ? 73 : 32);
        showSeparator(!isBig);

        for (int i = 0; i < platformTabbedPane.getTabCount(); i++) {
            Component tab = platformTabbedPane.getComponentAt(i);
            if (tab instanceof CreatePackTab) {
                nameTab(i, GetText.tr("Create Or Import"), LineIcon.ADD.at(size));
            } else if (tab instanceof OtherLaunchersTab) {
                nameTab(i, GetText.tr("Other Launchers"), LineIcon.IMPORT.at(size));
            } else if (tab instanceof AllPacksPanel) {
                nameTab(i, GetText.tr("Search All"), LineIcon.SEARCH.at(size));
            } else if (tab instanceof PackBrowserPlatformPanel) {
                String platform = ((PackBrowserPlatformPanel) tab).getPlatformName();
                nameTab(i, platform, new ScaledIcon(Utils.getIconImage(App.THEME.getResourcePath(
                    "image/modpack-platform", platform.toLowerCase(Locale.ENGLISH))), size));
            }
        }
    }

    /**
     * Puts the separator before the first platform, or takes it away
     */
    private void showSeparator(boolean isShown) {
        platformTabbedPane.remove(separator);
        for (int i = 0; isShown && i < platformTabbedPane.getTabCount(); i++) {
            Component tab = platformTabbedPane.getComponentAt(i);
            if (tab instanceof PackBrowserPlatformPanel && !(tab instanceof AllPacksPanel)) {
                platformTabbedPane.insertTab(null, null, separator, null, i);
                platformTabbedPane.setEnabledAt(i, false);
                return;
            }
        }
    }

    private void nameTab(int index, String name, Icon icon) {
        platformTabbedPane.setTitleAt(index, name);
        platformTabbedPane.setIconAt(index, icon);
    }

    /**
     * Those that are turned on
     */
    private static List<PackBrowserPlatformPanel> createPlatforms() {
        return Stream.of(new CurseForgePacksPanel(), new FTBPacksPanel(), new KobytePacksPanel(),
            new ModrinthPacksPanel(), new TechnicPacksPanel())
            .filter(platform -> ConfigManager.getConfigItem(
                "platforms." + platform.getPlatformName().toLowerCase(Locale.ENGLISH) + ".modpacksEnabled", true))
            .collect(Collectors.toList());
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

        // platform message panel
        platformMessageJLabel.putClientProperty(FlatClientProperties.STYLE, "foreground: $Component.warning.focusedBorderColor");
        platformMessageJLabel.setBorder(BorderFactory.createEmptyBorder(8, 12, 4, 12));
        platformMessageJPanel.add(platformMessageJLabel, BorderLayout.CENTER);
        platformHeader.add(actionsPanel, BorderLayout.NORTH);
        platformHeader.add(platformMessageJPanel, BorderLayout.CENTER);

        // scrollpane

        scrollPane = new JScrollPane(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.getVerticalScrollBar().addAdjustmentListener(e -> {
            PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();

            if (selectedPanel != null && !loading.contains(selectedPanel) && selectedPanel.hasPagination() && selectedPanel.hasMorePages()) {
                int maxValue = scrollPane.getVerticalScrollBar().getMaximum()
                    - scrollPane.getVerticalScrollBar().getVisibleAmount();
                int currentValue = scrollPane.getVerticalScrollBar().getValue();

                if ((float) currentValue / (float) maxValue > 0.9f) {
                    loadMorePacks();
                }
            }
        });

        showNewContent();
        layerForScrollPane = new JLayer<>(scrollPane, new WheelScrollLayerUI());

        // tabs

        platformTabbedPane.setTabPlacement(SwingConstants.LEFT);

        platformTabbedPane.add(new CreatePackTab());
        platformTabbedPane.add(new OtherLaunchersTab());
        // with their own panels, because each remembers what it shows
        List<PackBrowserPlatformPanel> searched = createPlatforms();
        if (searched.size() > 1) {
            platformTabbedPane.add(new AllPacksPanel(searched));
        }
        List<PackBrowserPlatformPanel> platforms = createPlatforms();
        platforms.forEach(platformTabbedPane::add);
        nameTabs();

        // only what is somewhere in the window gets the new colours when the theme changes
        if (!platforms.isEmpty()) {
            showPacksIn(platforms.get(0));
        }

        platformTabbedPane.addChangeListener(e -> {
            PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();

            if (selectedPanel == null) {
                return;
            }

            // send analytics page view
            Analytics.sendScreenView(selectedPanel.getPlatformName() + " Platform Packs");

            afterTabChange();
        });

        add(platformTabbedPane, BorderLayout.CENTER);
    }

    /**
     * Loads the packs for the current choices. While the platform still answers, it waits, so the last choice always
     * wins.
     */
    private void startLoading() {
        PackBrowserPlatformPanel platform = getSelectedPlatform();
        if (platform == null || isFilling) {
            return;
        }
        if (loading.contains(platform)) {
            reloadAfterLoading = true;
            return;
        }

        reloadAfterLoading = false;
        page = 1;
        showNewContent();
        load(platform, false);
    }

    private void finishLoading(PackBrowserPlatformPanel platform) {
        loading.remove(platform);
        if (reloadAfterLoading && platform == getSelectedPlatform()) {
            startLoading();
        }
    }

    private void showNewContent() {
        contentPanel = new JPanel(new GridBagLayout());
        scrollPane.setViewportView(Page.atTop(contentPanel));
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

        isFilling = true;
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

        isFilling = false;
        if (loading.contains(selectedPanel)) {
            // it still answers the question from before, and is asked again after that
            showNewContent();
            contentPanel.add(new LoadingPanel(GetText.tr("Loading {0} Packs...", selectedPanel.getPlatformName())));
        }
        startLoading();
    }

    private void setSortOrder(boolean sortDescending) {
        this.sortDescending = sortDescending;
        ascendingSortButton.setVisible(!sortDescending);
        descendingSortButton.setVisible(sortDescending);
    }

    private void loadMorePacks() {
        PackBrowserPlatformPanel selectedPanel = getSelectedPlatform();
        page += 1;

        Analytics.trackEvent(
            AnalyticsEvent.forSearchEventPlatform("add_pack", searchField.getText(), page,
                selectedPanel.getPlatformName()));

        load(selectedPanel, true);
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

    /**
     * @param isMore adds the next page below the packs that are there already
     */
    private void load(PackBrowserPlatformPanel platform, boolean isMore) {
        // read here, because they may be those of another platform when the thread gets to it
        JPanel content = contentPanel;
        String minecraftVersion = platform.supportsMinecraftVersionFiltering() ? getChosen(minecraftVersionComboBox) : null;
        String category = platform.hasCategories() ? getChosen(categoriesComboBox) : null;
        String sort = platform.hasSort() ? getChosen(sortComboBox) : null;
        boolean isDescending = sortDescending;
        String search = searchField.getText();
        int wantedPage = page;

        loading.add(platform);
        new Thread(() -> {
            try {
                if (isMore) {
                    platform.loadMorePacks(content, minecraftVersion, category, sort, isDescending, search, wantedPage);
                } else {
                    platform.load(content, minecraftVersion, category, sort, isDescending, search, wantedPage);
                }
            } finally {
                SwingUtilities.invokeLater(() -> {
                    content.revalidate();
                    content.repaint();
                    finishLoading(platform);
                });
            }
        }).start();
    }

    private static String getChosen(JComboBox<ComboItem<String>> choices) {
        ComboItem<String> chosen = (ComboItem<String>) choices.getSelectedItem();
        return chosen == null ? null : chosen.getValue();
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
        nameTabs();
        categoriesLabel.setText(GetText.tr("Category:"));
        sortLabel.setText(GetText.tr("Sort:"));

        searchField.putClientProperty("JTextField.placeholderText", GetText.tr("Search"));
    }

    @Override
    public void onThemeChange() {
        nameTabs();
        ascendingSortButton.setIcon(Utils.getIconImage(App.THEME.getIconPath("ascending")));
        descendingSortButton.setIcon(Utils.getIconImage(App.THEME.getIconPath("descending")));
    }
}
