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
package com.atlauncher.gui.tabs.settings;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.awt.event.ItemEvent;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.Constants;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.CheckState;
import com.atlauncher.data.Language;
import com.atlauncher.data.LauncherTheme;
import com.atlauncher.data.Settings;
import com.atlauncher.data.TrayIconColour;
import com.atlauncher.gui.components.ColourButton;
import com.atlauncher.gui.components.JLabelWithHover;
import com.atlauncher.listener.DelayedSavingKeyListener;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.themes.Cube;
import com.atlauncher.utils.ComboItem;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Utils;
import com.atlauncher.utils.sort.InstanceSortingStrategies;
import com.atlauncher.viewmodel.impl.settings.GeneralSettingsViewModel;
import com.formdev.flatlaf.FlatClientProperties;

public class GeneralSettingsTab extends AbstractSettingsTab {
    private final GeneralSettingsViewModel viewModel;
    private JLabelWithHover customDownloadsPathChecker;

    public GeneralSettingsTab(GeneralSettingsViewModel generalSettingsViewModel) {
        this.viewModel = generalSettingsViewModel;
    }

    @Override
    protected void onShow() {
        section(GetText.tr("Appearance"));

        // Language
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BELOW_BASELINE_TRAILING;

        JLabelWithHover languageLabel = new JLabelWithHover(GetText.tr("Language") + ":", HELP_ICON,
                GetText.tr("This specifies the language used by the Launcher."));
        add(languageLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;

        JPanel languagePanel = new JPanel();
        languagePanel.setLayout(new BoxLayout(languagePanel, BoxLayout.X_AXIS));

        JComboBox<Language> language = new JComboBox<>(viewModel.getLanguages());
        language.addItemListener(itemEvent -> {
            if (itemEvent.getStateChange() == ItemEvent.SELECTED)
                viewModel.setSelectedLanguage((Language) itemEvent.getItem());
        });
        addDisposable(viewModel.getSelectedLanguage().subscribe(language::setSelectedIndex));
        languagePanel.add(language);

        languagePanel.add(Box.createHorizontalStrut(UIConstants.SPACING_LARGE));

        JButton translateButton = new JButton(GetText.tr("Help Translate"));
        translateButton.addActionListener(e -> OS.openWebBrowser(Constants.TRANSLATE_URL));
        languagePanel.add(translateButton);

        add(languagePanel, gbc);

        // Theme

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;

        JLabelWithHover themeLabel = new JLabelWithHover(GetText.tr("Theme") + ":", HELP_ICON,
                GetText.tr("This sets the theme that the launcher will use."));

        add(themeLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JComboBox<ComboItem<String>> theme = new JComboBox<>();

        for (LauncherTheme launcherTheme : viewModel.getThemes()) {
            theme.addItem(new ComboItem<>(launcherTheme.id, launcherTheme.label));
        }
        theme.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
                boolean hasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, hasFocus);
                setIcon(Cube.getThemeIcon(((ComboItem<?>) value).getValue().toString()));
                return this;
            }
        });
        addDisposable(viewModel.getSelectedTheme().subscribe(theme::setSelectedIndex));

        theme.addItemListener(itemEvent -> {
            if (itemEvent.getStateChange() == ItemEvent.SELECTED) {
                viewModel.setSelectedTheme(((ComboItem<String>) itemEvent.getItem()).getValue());
            }
        });

        add(theme, gbc);

        // Logo Colours

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        add(new JLabelWithHover(GetText.tr("Logo Colours") + ":", HELP_ICON, new HTMLBuilder().center().split(100)
                .text(GetText.tr(
                        "The colours of the cube in the window, the tray and on the Packs page. Each theme has its own, until you pick others here."))
                .build()), gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JPanel logoColours = new JPanel();
        logoColours.setLayout(new BoxLayout(logoColours, BoxLayout.X_AXIS));
        logoColours.add(new ColourButton(GetText.tr("Block"), Cube::getBlock, viewModel::setCubeBlockColour));
        logoColours.add(Box.createHorizontalStrut(5));
        logoColours.add(new ColourButton(GetText.tr("Other Cubes"), Cube::getCubes, viewModel::setCubeCubesColour));
        add(logoColours, gbc);

        // Detailed Logo

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        add(new JLabelWithHover(GetText.tr("Detailed Logo") + ":", HELP_ICON, GetText.tr(
                "Shows a glowing surface on the block in the middle where the logo is large. Small icons always stay clean.")), gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JCheckBox detailedLogo = new JCheckBox();
        detailedLogo.setSelected(viewModel.isCubeDetailed());
        detailedLogo.addItemListener(e -> viewModel.setCubeDetailed(detailedLogo.isSelected()));
        add(detailedLogo, gbc);

        // Date Format

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;

        JLabelWithHover dateFormatLabel = new JLabelWithHover(GetText.tr("Date Format") + ":", HELP_ICON,
                GetText.tr("How the launcher writes dates. In your own format, d is the day, M the month and y the year."
                    + " MMMM writes the month's name."));

        add(dateFormatLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JComboBox<ComboItem<String>> dateFormat = new JComboBox<>();

        Date exampleDate = viewModel.getDate();

        for (String format : viewModel.getDateFormats()) {
            dateFormat.addItem(new ComboItem<>(format, new SimpleDateFormat(format).format(exampleDate)));
        }

        int ownIndex = dateFormat.getItemCount();
        dateFormat.addItem(new ComboItem<>(null, GetText.tr("Own Format")));

        JLabel ownDateExample = new JLabel();
        JButton dateFormatLink = new JButton(GetText.tr("Follows {0}", "SimpleDateFormat"));
        dateFormatLink.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_BORDERLESS);
        dateFormatLink.putClientProperty(FlatClientProperties.STYLE, "font: small; foreground: $Component.linkColor");
        dateFormatLink.setMargin(new Insets(2, 0, 0, 0));
        dateFormatLink.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        dateFormatLink.setAlignmentX(RIGHT_ALIGNMENT);
        dateFormatLink.addActionListener(e -> OS.openWebBrowser(Constants.DATE_FORMAT_PAGE));
        JTextField ownDateFormat = new JTextField(10);
        ownDateFormat.setName("ownDateFormat");
        ownDateFormat.getDocument().addDocumentListener(new DocumentListener() {
            private void update() {
                String format = ownDateFormat.getText();
                boolean isValid = Settings.isDateFormat(format);
                ownDateExample.setText(isValid ? new SimpleDateFormat(format).format(exampleDate)
                    : GetText.tr("Not a date format"));
                if (isValid && !format.equals(App.settings.dateFormat)) {
                    viewModel.setDateFormat(format);
                }
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                update();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                update();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                update();
            }
        });

        dateFormat.addItemListener(itemEvent -> {
            if (itemEvent.getStateChange() == ItemEvent.SELECTED) {
                String format = ((ComboItem<String>) itemEvent.getItem()).getValue();
                ownDateFormat.setVisible(format == null);
                ownDateExample.setVisible(format == null);
                dateFormatLink.setVisible(format == null);
                if (format == null) {
                    ownDateFormat.setText(App.settings.dateFormat);
                } else {
                    viewModel.setDateFormat(format);
                }
            }
        });
        ownDateFormat.setVisible(false);
        ownDateExample.setVisible(false);
        dateFormatLink.setVisible(false);

        // Each change comes back here. One of the fixed formats can appear while typing, which must not close the field.
        addDisposable(viewModel.getDateFormat().subscribe(index -> {
            if (dateFormat.getSelectedIndex() != ownIndex) {
                dateFormat.setSelectedIndex(index);
            }
        }));

        JPanel dateFormatPanel = new JPanel();
        dateFormatPanel.setLayout(new BoxLayout(dateFormatPanel, BoxLayout.LINE_AXIS));
        ownDateExample.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, UIConstants.SPACING_XLARGE));
        dateFormatPanel.add(ownDateExample);
        dateFormatPanel.add(ownDateFormat);
        dateFormatPanel.add(Box.createHorizontalStrut(UIConstants.SPACING_LARGE));
        dateFormatPanel.add(dateFormat);
        dateFormatPanel.setAlignmentX(RIGHT_ALIGNMENT);
        JPanel dateFormatFields = new JPanel();
        dateFormatFields.setLayout(new BoxLayout(dateFormatFields, BoxLayout.PAGE_AXIS));
        dateFormatFields.add(dateFormatPanel);
        dateFormatFields.add(dateFormatLink);
        add(dateFormatFields, gbc);

        // Instance Title Format

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;

        JLabelWithHover instanceTitleFormatLabel = new JLabelWithHover(GetText.tr("Instance Title Format") + ":",
                HELP_ICON, GetText.tr("This controls the format that instances titles are shown as."));

        add(instanceTitleFormatLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JComboBox<ComboItem<String>> instanceTitleFormat = new JComboBox<>();

        for (String format : viewModel.getInstanceTitleFormats()) {
            instanceTitleFormat.addItem(new ComboItem<>(format, String.format(format, GetText.tr("Instance Name"),
                    GetText.tr("Pack Name"), GetText.tr("Pack Version"), GetText.tr("Minecraft Version"))));
        }

        addDisposable(viewModel.getInstanceFormat().subscribe(instanceTitleFormat::setSelectedIndex));

        instanceTitleFormat.addItemListener(itemEvent -> {
            if (itemEvent.getStateChange() == ItemEvent.SELECTED)
                viewModel.setInstanceTitleFormat(((ComboItem<String>) itemEvent.getItem()).getValue());
        });

        add(instanceTitleFormat, gbc);

        section(GetText.tr("Window And Tray"));

        // Selected tab on startup

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;

        JLabelWithHover selectedTabOnStartupLabel = new JLabelWithHover(GetText.tr("Default Tab") + ":", HELP_ICON,
                GetText.tr("Which tab to have selected by default when opening the launcher."));

        add(selectedTabOnStartupLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JComboBox<ComboItem<Integer>> selectedTabOnStartup = new JComboBox<>();
        selectedTabOnStartup
                .addItem(new ComboItem<>(UIConstants.LAUNCHER_CREATE_PACK_TAB, GetText.tr("Add Pack")));
        selectedTabOnStartup.addItem(new ComboItem<>(UIConstants.LAUNCHER_INSTANCES_TAB, GetText.tr("Instances")));
        selectedTabOnStartup.addItem(new ComboItem<>(UIConstants.LAUNCHER_SERVERS_TAB, GetText.tr("Servers")));
        selectedTabOnStartup.addItem(new ComboItem<>(UIConstants.LAUNCHER_ACCOUNTS_TAB, GetText.tr("Accounts")));
        selectedTabOnStartup.addItem(new ComboItem<>(UIConstants.LAUNCHER_SKINS_TAB, GetText.tr("Skins")));
        selectedTabOnStartup.addItem(new ComboItem<>(UIConstants.LAUNCHER_TOOLS_TAB, GetText.tr("Tools")));
        selectedTabOnStartup.addItem(new ComboItem<>(UIConstants.LAUNCHER_SETTINGS_TAB, GetText.tr("Settings")));

        addDisposable(viewModel.getSelectedTabOnStartup().subscribe(selectedTabOnStartup::setSelectedIndex));

        selectedTabOnStartup.addItemListener(itemEvent -> {
            if (itemEvent.getStateChange() == ItemEvent.SELECTED)
                viewModel.setSelectedTabOnStartup(((ComboItem<Integer>) itemEvent.getItem()).getValue());
        });

        add(selectedTabOnStartup, gbc);

        section(GetText.tr("Appearance"));

        // Default instance sorting

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;

        JLabelWithHover defaultInstanceSortingLabel = new JLabelWithHover(GetText.tr("Default Instance Sort") + ":",
                HELP_ICON,
                GetText.tr("Default sorting of instances under the Instances tab."));

        add(defaultInstanceSortingLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JComboBox<InstanceSortingStrategies> defaultInstanceSorting = new JComboBox<>(
                InstanceSortingStrategies.values());
        addDisposable(viewModel.getInstanceSortingObservable().subscribe(defaultInstanceSorting::setSelectedIndex));
        defaultInstanceSorting.addItemListener(itemEvent -> {
            if (itemEvent.getStateChange() == ItemEvent.SELECTED)
                viewModel.setInstanceSorting((InstanceSortingStrategies) itemEvent.getItem());
        });

        add(defaultInstanceSorting, gbc);

        section(GetText.tr("Files And System"));

        // Custom Downloads Path

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.gridwidth = 1;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        JLabelWithHover customDownloadsPathLabel = new JLabelWithHover(GetText.tr("Downloads Folder") + ":", HELP_ICON,
                new HTMLBuilder().center().split(100).text(GetText.tr(
                        "This setting allows you to change the Downloads folder that the launcher looks in when downloading browser mods."))
                        .build());
        add(customDownloadsPathLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JPanel customDownloadsPathPanel = new JPanel();
        customDownloadsPathPanel.setLayout(new BoxLayout(customDownloadsPathPanel, BoxLayout.X_AXIS));

        JTextField customDownloadsPath = new JTextField(16);
        customDownloadsPathChecker = new JLabelWithHover("", null, null);
        addDisposable(viewModel.getCustomsDownloadPath().subscribe(customDownloadsPath::setText));
        customDownloadsPath.addKeyListener(
                new DelayedSavingKeyListener(
                        500,
                        () -> viewModel.setCustomsDownloadPath(customDownloadsPath.getText()),
                        viewModel::setCustomsDownloadPathPending));
        addDisposable(viewModel.getCustomDownloadsPathChecker().subscribe(this::setCustomDownloadsPathCheckState));

        JButton customDownloadsPathResetButton = new JButton(GetText.tr("Reset"));

        customDownloadsPathResetButton.addActionListener(e -> {
            viewModel.resetCustomDownloadPath();
            resetCustomDownloadsPathCheckLabel();
        });

        JButton customDownloadsPathBrowseButton = new JButton(GetText.tr("Browse"));
        customDownloadsPathBrowseButton.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setCurrentDirectory(new File(customDownloadsPath.getText()));
            chooser.setDialogTitle(GetText.tr("Select"));
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            chooser.setAcceptAllFileFilterUsed(false);

            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                File selectedPath = chooser.getSelectedFile();
                customDownloadsPath.setText(selectedPath.getAbsolutePath());
                viewModel.setCustomsDownloadPath(selectedPath.getAbsolutePath());
                viewModel.setCustomsDownloadPathPending();
            }
        });

        customDownloadsPathPanel.add(customDownloadsPath);
        customDownloadsPathPanel.add(Box.createHorizontalStrut(5));
        customDownloadsPathPanel.add(customDownloadsPathChecker);
        customDownloadsPathPanel.add(Box.createHorizontalStrut(5));
        customDownloadsPathPanel.add(customDownloadsPathResetButton);
        customDownloadsPathPanel.add(Box.createHorizontalStrut(5));
        customDownloadsPathPanel.add(customDownloadsPathBrowseButton);

        add(customDownloadsPathPanel, gbc);

        section(GetText.tr("Window And Tray"));

        // Keep Launcher Open

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        JLabelWithHover keepLauncherOpenLabel = new JLabelWithHover(GetText.tr("Keep Launcher Open") + "?", HELP_ICON,
                GetText.tr("This determines if Kobyte Launcher should stay open or exit after Minecraft has exited"));
        add(keepLauncherOpenLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JCheckBox keepLauncherOpen = new JCheckBox();
        keepLauncherOpen.addItemListener(e -> viewModel.setKeepLauncherOpen(e.getStateChange() == ItemEvent.SELECTED));
        addDisposable(viewModel.getKeepLauncherOpen().subscribe(keepLauncherOpen::setSelected));
        add(keepLauncherOpen, gbc);

        // Enable Console

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        JLabelWithHover enableConsoleLabel = new JLabelWithHover(GetText.tr("Enable Console") + "?", HELP_ICON,
                GetText.tr("If you want the console to be visible when opening the Launcher."));
        add(enableConsoleLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JCheckBox enableConsole = new JCheckBox();
        enableConsole.addItemListener(e -> viewModel.setEnableConsole(e.getStateChange() == ItemEvent.SELECTED));
        addDisposable(viewModel.getEnableConsole().subscribe(enableConsole::setSelected));
        add(enableConsole, gbc);

        // Enable Tray Icon

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        JLabelWithHover enableTrayIconLabel = new JLabelWithHover(GetText.tr("Enable Tray Menu") + "?", HELP_ICON,
                new HTMLBuilder().center().split(100).text(GetText.tr(
                        "The Tray Menu is a little icon that shows in your system taskbar which allows you to perform different functions to do various things with the launcher such as starting an instance, hiding or showing the launcher and the console, killing Minecraft or closing Kobyte Launcher."))
                        .build());
        add(enableTrayIconLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JCheckBox enableTrayIcon = new JCheckBox();
        enableTrayIcon.addItemListener(e -> viewModel.setEnableTrayMenuOpen(e.getStateChange() == ItemEvent.SELECTED));
        addDisposable(viewModel.getEnableTrayMenu().subscribe(enableTrayIcon::setSelected));
        add(enableTrayIcon, gbc);

        // Tray Icon Colour

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        add(new JLabelWithHover(GetText.tr("Tray Icon Colour") + ":", HELP_ICON, new HTMLBuilder().center().split(100)
                .text(GetText.tr(
                        "White suits a dark panel and black a light one. Automatic matches your other icons on Linux, and is coloured on other systems."))
                .build()), gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JComboBox<ComboItem<TrayIconColour>> trayIconColour = new JComboBox<>();
        trayIconColour.setName("trayIconColour");
        trayIconColour.addItem(new ComboItem<>(TrayIconColour.AUTOMATIC, GetText.tr("Automatic")));
        trayIconColour.addItem(new ComboItem<>(TrayIconColour.COLOURED, GetText.tr("Coloured")));
        trayIconColour.addItem(new ComboItem<>(TrayIconColour.WHITE, GetText.tr("White")));
        trayIconColour.addItem(new ComboItem<>(TrayIconColour.BLACK, GetText.tr("Black")));
        addDisposable(viewModel.getTrayIconColour().subscribe(trayIconColour::setSelectedIndex));
        trayIconColour.addItemListener(itemEvent -> {
            if (itemEvent.getStateChange() == ItemEvent.SELECTED) {
                viewModel.setTrayIconColour(((ComboItem<TrayIconColour>) itemEvent.getItem()).getValue());
            }
        });
        add(trayIconColour, gbc);

        section(GetText.tr("Files And System"));

        // Enable Feral Gamemode

        if (viewModel.showFeralGameMode()) {
            boolean gameModeExistsInPath = viewModel.hasFeralGameMode();

            gbc.gridx = 0;
            gbc.gridy++;
            gbc.insets = UIConstants.LABEL_INSETS;
            gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
            JLabelWithHover enableFeralGamemodeLabel = new JLabelWithHover(GetText.tr("Enable Feral Gamemode") + "?",
                    HELP_ICON, GetText.tr("This will enable Feral Gamemode for packs launched."));
            add(enableFeralGamemodeLabel, gbc);

            gbc.gridx++;
            gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
            gbc.anchor = GridBagConstraints.BASELINE_LEADING;
            JCheckBox enableFeralGamemode = new JCheckBox();
            enableFeralGamemode
                    .addItemListener(e -> viewModel.setEnableFeralGameMode(e.getStateChange() == ItemEvent.SELECTED));
            addDisposable(viewModel.getEnableFeralGameMode().subscribe(enableFeralGamemode::setSelected));

            if (!gameModeExistsInPath) {
                enableFeralGamemodeLabel.setToolTipText(GetText.tr(
                        "This will enable Feral Gamemode for packs launched (disabled because gamemoderun not found in PATH, please install Feral Gamemode or add it to your PATH)."));
                enableFeralGamemodeLabel.setEnabled(false);

                enableFeralGamemode.setEnabled(false);
                enableFeralGamemode.setSelected(false);
            }
            add(enableFeralGamemode, gbc);
        }

        section(GetText.tr("Appearance"));

        // Disable custom fonts

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        JLabelWithHover disableCustomFontsLabel = new JLabelWithHover(GetText.tr("Disable Custom Fonts?"), HELP_ICON,
                new HTMLBuilder().center().split(100).text(GetText.tr(
                        "This will disable custom fonts used by themes. If your system has issues with font display not looking right, you can disable this to switch to a default compatible font."))
                        .build());
        add(disableCustomFontsLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JCheckBox disableCustomFonts = new JCheckBox();
        disableCustomFonts.addItemListener(itemEvent -> {
            viewModel.setDisableCustomFonts(itemEvent.getStateChange() == ItemEvent.SELECTED);
        });
        addDisposable(viewModel.getDisableCustomFonts().subscribe(disableCustomFonts::setSelected));
        add(disableCustomFonts, gbc);

        section(GetText.tr("Window And Tray"));

        // Remember gui sizes and positions

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        JLabelWithHover rememberWindowSizePositionLabel = new JLabelWithHover(
                GetText.tr("Remember Window Size & Positions?"), HELP_ICON,
                new HTMLBuilder().center().split(100).text(GetText.tr(
                        "This will remember the windows positions and size so they keep the same size and position when you restart the launcher."))
                        .build());
        add(rememberWindowSizePositionLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JCheckBox rememberWindowSizePosition = new JCheckBox();
        rememberWindowSizePosition
                .addItemListener(e -> viewModel.setRememberWindowStuff(e.getStateChange() == ItemEvent.SELECTED));
        addDisposable(viewModel.getRememberWindowSizePosition().subscribe(rememberWindowSizePosition::setSelected));
        add(rememberWindowSizePosition, gbc);

        section(GetText.tr("Files And System"));

        // Use native file picker

        if (viewModel.getShowNativeFilePickerOption()) {
            gbc.gridx = 0;
            gbc.gridy++;
            gbc.insets = UIConstants.LABEL_INSETS;
            gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
            JLabelWithHover useNativeFilePickerLabel = new JLabelWithHover(GetText.tr("Use Native File Picker?"),
                    HELP_ICON,
                    new HTMLBuilder().center().split(100)
                            .text(GetText
                                    .tr("This will use your operating systems native file picker when selecting files."))
                            .build());
            add(useNativeFilePickerLabel, gbc);

            gbc.gridx++;
            gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
            gbc.anchor = GridBagConstraints.BASELINE_LEADING;
            JCheckBox useNativeFilePicker = new JCheckBox();
            useNativeFilePicker
                    .addItemListener(e -> viewModel.setUseNativeFilePicker(e.getStateChange() == ItemEvent.SELECTED));
            addDisposable(viewModel.getUseNativeFilePicker().subscribe(useNativeFilePicker::setSelected));
            add(useNativeFilePicker, gbc);
        }

        // Use recycle bin

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        JLabelWithHover useRecycleBinLabel = new JLabelWithHover(GetText.tr("Use Recycle Bin/Trash?"), HELP_ICON,
                new HTMLBuilder().center().split(100)
                        .text(GetText
                                .tr("This will use your operating systems recycle bin/trash where possible when deleting files/instances/servers instead of just deleting them entirely, allowing you to recover files if you make a mistake or want to get them back."))
                        .build());
        add(useRecycleBinLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JCheckBox useRecycleBin = new JCheckBox();
        useRecycleBin.addItemListener(e -> viewModel.setUseRecycleBin(e.getStateChange() == ItemEvent.SELECTED));
        addDisposable(viewModel.getUseRecycleBin().subscribe(useRecycleBin::setSelected));
        add(useRecycleBin, gbc);

        if (viewModel.showArmSupport()) {
            // Enable ARM Support

            gbc.gridx = 0;
            gbc.gridy++;
            gbc.insets = UIConstants.LABEL_INSETS;
            gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
            JLabelWithHover enableArmSupportLabel = new JLabelWithHover(GetText.tr("Enable ARM Support?"), HELP_ICON,
                    new HTMLBuilder().center().split(100)
                            .text(GetText
                                    .tr("Support for ARM devices is still experimental. If you experience issues on an ARM based device, please turn this off."))
                            .build());
            add(enableArmSupportLabel, gbc);

            gbc.gridx++;
            gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
            gbc.anchor = GridBagConstraints.BASELINE_LEADING;
            JCheckBox enableArmSupport = new JCheckBox();
            enableArmSupport.addItemListener(e -> viewModel.setEnableArmSupport(e.getStateChange() == ItemEvent.SELECTED));
            addDisposable(viewModel.getEnableArmSupport().subscribe(enableArmSupport::setSelected));
            add(enableArmSupport, gbc);
        }
    }

    @Override
    public String getTitle() {
        return GetText.tr("General");
    }

    @Override
    public String getAnalyticsScreenViewName() {
        return "General";
    }

    private void showCustomDownloadsPathWarning() {
        DialogManager.okDialog()
                .setTitle(GetText.tr("Help"))
                .setContent(
                        new HTMLBuilder()
                                .center()
                                .text(
                                        GetText.tr(
                                                "The Downloads Folder Path you set is incorrect.<br/><br/>Please verify it points to a folder and try again."))
                                .build())
                .setType(DialogManager.ERROR)
                .show();
    }

    private void setLabelState(String tooltip, String path) {
        try {
            customDownloadsPathChecker.setToolTipText(tooltip);
            ImageIcon icon = Utils.getIconImage(path);
            if (icon != null) {
                customDownloadsPathChecker.setIcon(icon);
                icon.setImageObserver(customDownloadsPathChecker);
            }
        } catch (NullPointerException ignored) {
            // ignored
        }
    }

    private void resetCustomDownloadsPathCheckLabel() {
        customDownloadsPathChecker.setText("");
        customDownloadsPathChecker.setIcon(null);
        customDownloadsPathChecker.setToolTipText(null);
    }

    private void setCustomDownloadsPathCheckState(CheckState state) {
        if (state == CheckState.NotChecking) {
            resetCustomDownloadsPathCheckLabel();
        } else if (state == CheckState.CheckPending) {
            setLabelState(GetText.tr("Downloads folder path change pending"),
                    "/assets/icon/warning.png");
        } else if (state == CheckState.Checking) {
            setLabelState(GetText.tr("Checking downloads folder path"),
                    "/assets/image/loading-bars-small.gif");
        } else if (state instanceof CheckState.Checked) {
            if (((CheckState.Checked) state).valid) {
                resetCustomDownloadsPathCheckLabel();
            } else {
                setLabelState(GetText.tr("Invalid!"), "/assets/icon/error.png");
                showCustomDownloadsPathWarning();
            }
        }
    }

    @Override
    protected void onDestroy() {
        removeAll();
        customDownloadsPathChecker = null;
    }

    @Override
    protected void createViewModel() {
    }
}
