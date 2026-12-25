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

import static java.lang.Math.max;
import static java.lang.Math.min;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.event.ActionListener;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumnModel;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.MCVersionRow;
import com.atlauncher.data.minecraft.loaders.LoaderType;
import com.atlauncher.data.minecraft.loaders.LoaderVersion;
import com.atlauncher.gui.PackImporter;
import com.atlauncher.gui.components.LockingPreservingCaretTextSetter;
import com.atlauncher.gui.components.LoaderDropDown;
import com.atlauncher.gui.components.Page;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.gui.components.SectionHeader;
import com.atlauncher.gui.components.TextLines;
import com.atlauncher.gui.dialogs.OtherLaunchersDialog;
import com.atlauncher.gui.panels.HierarchyPanel;
import com.atlauncher.listener.StatefulTextKeyAdapter;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.utils.ComboItem;
import com.atlauncher.utils.FilePicker;
import com.atlauncher.viewmodel.base.ICreatePackViewModel;
import com.atlauncher.viewmodel.impl.CreatePackViewModel;
import com.formdev.flatlaf.ui.FlatScrollPaneBorder;

import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.subjects.BehaviorSubject;

/**
 * The Add Pack page: importing one, or making a new instance or server
 */
public class CreatePackTab extends HierarchyPanel implements Tab {
    private JTextField nameField;
    private JTextArea descriptionField;
    private JCheckBox minecraftVersionReleasesFilterCheckbox;
    private JCheckBox minecraftVersionExperimentsFilterCheckbox;
    private JCheckBox minecraftVersionSnapshotsFilterCheckbox;
    private JCheckBox minecraftVersionBetasFilterCheckbox;
    private JCheckBox minecraftVersionAlphasFilterCheckbox;
    private LoaderDropDown loaderDropDown;
    private JComboBox<ComboItem<LoaderVersion>> loaderVersionsDropDown;
    private JButton createServerButton;
    private JButton createInstanceButton;
    private JPanel page;
    private ICreatePackViewModel viewModel;
    /**
     * Last time the loaderVersion has been changed.
     * <p>
     * Used to prevent an infinite changes from occuring.
     */
    private long loaderVersionLastChange = System.currentTimeMillis();
    @Nullable
    private JTable minecraftVersionTable = null;
    @Nullable
    private DefaultTableModel minecraftVersionTableModel = null;
    private final Map<String, Icon> minecraftIcons = new HashMap<>();
    private boolean hasScrolledToSelection = false;
    // Guard to prevent infinite selection loop
    private boolean isUpdatingSelection = false;

    public CreatePackTab() {
        super(new BorderLayout());
        setName("createPackPanel");
    }

    private String getReleasesText() {
        return GetText.tr("Releases");
    }

    private String getExperimentsText() {
        return GetText.tr("Experiments");
    }

    private String getSnapshotsText() {
        return GetText.tr("Snapshots");
    }

    private String getBetasText() {
        return GetText.tr("Betas");
    }

    private String getAlphasText() {
        return GetText.tr("Alphas");
    }

    private String getCreateServerText() {
        return GetText.tr("Create Server");
    }

    private String getCreateInstanceText() {
        return GetText.tr("Create Instance");
    }

    /**
     * Everything about packs that already exist somewhere. Files, folders and links can also be dropped on the page.
     */
    private JPanel createImportPanel() {
        JTextField link = new JTextField();
        link.setName("packLink");
        link.putClientProperty("JTextField.placeholderText", GetText.tr("Link to a pack"));
        link.putClientProperty("JTextField.showClearButton", true);
        JButton importButton = new JButton(GetText.tr("Import"));
        ActionListener importLink = e -> {
            if (!link.getText().trim().isEmpty() && PackImporter.importLink(this, link.getText().trim())) {
                link.setText("");
            }
        };
        link.addActionListener(importLink);
        importButton.addActionListener(importLink);

        JButton filesButton = new JButton(GetText.tr("Choose Files"));
        filesButton.addActionListener(
            e -> PackImporter.importFiles(this, FilePicker.open(SwingUtilities.getWindowAncestor(this), false)));
        JButton folderButton = new JButton(GetText.tr("Choose Folder"));
        folderButton.addActionListener(
            e -> PackImporter.importFiles(this, FilePicker.open(SwingUtilities.getWindowAncestor(this), true)));
        JButton launcherButton = new JButton(GetText.tr("From Another Launcher"));
        launcherButton.addActionListener(e -> OtherLaunchersDialog.show(this));

        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.setBorder(BorderFactory.createEmptyBorder(8, 5, 6, 0));
        row.add(link);
        for (JButton button : new JButton[] { importButton, filesButton, folderButton, launcherButton }) {
            row.add(Box.createHorizontalStrut(6));
            row.add(button);
        }

        TextLines formats = new TextLines();
        formats.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 5));
        formats.setText(GetText.tr("Kobyte, Modrinth (.mrpack), CurseForge, MultiMC and Prism files, zipped instances, and instance folders of any launcher. You can also drop them here."), Page.MAX_WIDTH - 40);

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.PAGE_AXIS));
        for (JComponent part : new JComponent[] { new SectionHeader(GetText.tr("Import A Pack")), row, formats,
            new SectionHeader(GetText.tr("Create Your Own")) }) {
            part.setAlignmentX(LEFT_ALIGNMENT);
            panel.add(part);
        }
        return panel;
    }

    private void setupMainPanel() {
        JPanel mainPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();

        // Name
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.EAST;
        JLabel nameLabel = new JLabel(GetText.tr("Instance Name") + ":");
        mainPanel.add(nameLabel, gbc);
        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        LockingPreservingCaretTextSetter nameFieldSetter = new LockingPreservingCaretTextSetter(nameField);
        addDisposable(viewModel.name().subscribe((it) -> nameFieldSetter.setText(it.orElse(null))));
        nameField.addKeyListener(new StatefulTextKeyAdapter(
            (e) -> viewModel.setName(nameField.getText()),
            (e) -> nameFieldSetter.setLocked(true),
            (e) -> SwingUtilities.invokeLater(() -> nameFieldSetter.setLocked(false))));
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        mainPanel.add(nameField, gbc);

        // Description
        gbc.gridx = 0;
        gbc.gridy++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.NORTHEAST;
        JLabel descriptionLabel = new JLabel(GetText.tr("Description") + ":");
        mainPanel.add(descriptionLabel, gbc);
        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JScrollPane descriptionScrollPane = new JScrollPane(
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        descriptionScrollPane.setBorder(new FlatScrollPaneBorder());
        descriptionScrollPane.setPreferredSize(new Dimension(450, 48));
        descriptionScrollPane.setMinimumSize(new Dimension(450, 48));
        descriptionScrollPane.setViewportView(descriptionField);

        descriptionField.setLineWrap(true);
        LockingPreservingCaretTextSetter descriptionFieldSetter = new LockingPreservingCaretTextSetter(
            descriptionField);
        addDisposable(viewModel.description().subscribe((it) -> descriptionFieldSetter.setText(it.orElse(null))));
        descriptionField.addKeyListener(new StatefulTextKeyAdapter(
            (e) -> viewModel.setDescription(descriptionField.getText()),
            (e) -> descriptionFieldSetter.setLocked(true),
            (e) -> SwingUtilities.invokeLater(() -> descriptionFieldSetter.setLocked(false))));
        gbc.fill = GridBagConstraints.HORIZONTAL;
        mainPanel.add(descriptionScrollPane, gbc);

        // Minecraft Version
        gbc.gridx = 0;
        gbc.gridy++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.EAST;
        mainPanel.add(new JLabel(GetText.tr("Minecraft Version") + ":"), gbc);
        JPanel minecraftVersionFilterPanel = new JPanel(new FlowLayout(FlowLayout.LEADING, 14, 0));

        // the layout also puts its gap before the first one
        minecraftVersionFilterPanel.setBorder(BorderFactory.createEmptyBorder(0, -14, 0, 0));
        // Release checkbox
        setupReleaseCheckbox(minecraftVersionFilterPanel);

        // Experiments checkbox
        setupExperimentsCheckbox(minecraftVersionFilterPanel);

        // Snapshots checkbox
        setupSnapshotsCheckbox(minecraftVersionFilterPanel);

        // Old Betas checkbox
        setupOldBetasCheckbox(minecraftVersionFilterPanel);

        // Old Alphas checkbox
        setupOldAlphasCheckbox(minecraftVersionFilterPanel);

        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.WEST;
        mainPanel.add(minecraftVersionFilterPanel, gbc);
        gbc.gridy++;
        JScrollPane minecraftVersionScrollPane = new JScrollPane(
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        minecraftVersionScrollPane.setBorder(new FlatScrollPaneBorder());
        minecraftVersionScrollPane.setPreferredSize(new Dimension(450, 160));
        setupMinecraftVersionsTable();
        minecraftVersionScrollPane.setViewportView(minecraftVersionTable);
        // the table gets the room that is left, so the page itself never needs to scroll
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1;
        mainPanel.add(minecraftVersionScrollPane, gbc);

        // Loader Type
        gbc.gridx = 0;
        gbc.gridy++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weighty = 0;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.EAST;
        JLabel loaderTypeLabel = new JLabel(GetText.tr("Loader") + ":");
        mainPanel.add(loaderTypeLabel, gbc);
        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        setupLoaders();
        mainPanel.add(loaderDropDown, gbc);

        // Loader Version
        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        JLabel loaderVersionLabel = new JLabel(GetText.tr("Loader Version") + ":");
        mainPanel.add(loaderVersionLabel, gbc);
        gbc.gridx++;
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        addDisposable(viewModel.loaderVersionsDropDownEnabled().subscribe(loaderVersionsDropDown::setEnabled));

        addDisposable(viewModel.loaderVersions().subscribe((loaderVersionsOptional) -> {
            loaderVersionsDropDown.removeAllItems();
            if (!loaderVersionsOptional.isPresent()) {
                setEmpty();
            } else {
                int loaderVersionLength = 0;

                List<LoaderVersion> loaderVersions = loaderVersionsOptional.get();

                for (LoaderVersion version : loaderVersions) {
                    // ensures that font width is taken into account
                    loaderVersionLength = max(
                        loaderVersionLength,
                        getFontMetrics(App.THEME.getNormalFont())
                            .stringWidth(version.toString()) + 25);

                    loaderVersionsDropDown.addItem(new ComboItem<>(version, version.toString()));
                }

                // ensures that the dropdown is at least 200 px wide
                loaderVersionLength = max(200, loaderVersionLength);

                // ensures that there is a maximum width of 400 px to prevent overflow
                loaderVersionLength = min(400, loaderVersionLength);
                loaderVersionsDropDown.setPreferredSize(new Dimension(loaderVersionLength,
                    loaderVersionsDropDown.getMinimumSize().height));

            }
        }));
        addDisposable(viewModel.selectedLoaderVersionIndex().subscribe((index) -> {
            if (loaderVersionsDropDown.getItemAt(index) != null) {
                loaderVersionLastChange = System.currentTimeMillis();
                loaderVersionsDropDown.setSelectedIndex(index);
            }
        }));
        loaderVersionsDropDown.addActionListener((e) -> {
            // A user cannot change the loader version in under 100 ms. It is physically
            // impossible.
            if (e.getWhen() > (loaderVersionLastChange + 100)) {
                ComboItem<LoaderVersion> comboItem = (ComboItem<LoaderVersion>) loaderVersionsDropDown
                    .getSelectedItem();

                if (comboItem != null) {
                    LoaderVersion version = comboItem.getValue();
                    if (version != null) {
                        viewModel.setLoaderVersion(version);
                    }
                }
            }
        });

        addDisposable(viewModel.loaderLoading().subscribe((it) -> {
            loaderVersionsDropDown.removeAllItems();
            if (it) {
                loaderVersionsDropDown.addItem(new ComboItem<>(null, GetText.tr("Getting Loader Versions")));
            } else {
                setEmpty();
            }
        }));
        mainPanel.add(loaderVersionsDropDown, gbc);

        page = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Page.MAX_WIDTH, Integer.MAX_VALUE);
            }
        };
        page.add(createImportPanel(), BorderLayout.NORTH);
        mainPanel.setBorder(BorderFactory.createEmptyBorder(0, UIConstants.SPACING_LARGE, 0, 0));
        page.add(mainPanel, BorderLayout.CENTER);

        // this layout respects the maximum width
        JPanel space = new JPanel();
        space.setLayout(new BoxLayout(space, BoxLayout.LINE_AXIS));
        space.setBorder(BorderFactory.createEmptyBorder(0, 7, 8, 7));
        space.add(page);
        add(space, BorderLayout.CENTER);

        TransferHandler dropHandler = PackImporter.createDropHandler();
        setTransferHandler(dropHandler);
        // a table has its own, which would refuse the files
        minecraftVersionTable.setTransferHandler(dropHandler);
    }

    private void setEmpty() {
        loaderVersionsDropDown.addItem(new ComboItem<>(null, GetText.tr("Select Loader First")));
    }

    private void setupLoaders() {
        addDisposable(viewModel.loaderTypeNoneEnabled().subscribe(loaderDropDown::setEnabled));
        addDisposable(viewModel.loaderTypeNoneSelected().filter(it -> it).subscribe(it -> loaderDropDown.setLoader(null)));
        addLoader(LoaderType.FABRIC, viewModel.showFabricOption(), viewModel.isFabricVisible(),
            viewModel.loaderTypeFabricSelected());
        addLoader(LoaderType.FORGE, viewModel.showForgeOption(), viewModel.isForgeVisible(),
            viewModel.loaderTypeForgeSelected());
        addLoader(LoaderType.LEGACY_FABRIC, viewModel.showLegacyFabricOption(), viewModel.isLegacyFabricVisible(),
            viewModel.loaderTypeLegacyFabricSelected());
        addLoader(LoaderType.NEOFORGE, viewModel.showNeoForgeOption(), viewModel.isNeoForgeVisible(),
            viewModel.loaderTypeNeoForgeSelected());
        addLoader(LoaderType.PAPER, viewModel.showPaperOption(), viewModel.isPaperVisible(),
            viewModel.loaderTypePaperSelected());
        addLoader(LoaderType.PURPUR, viewModel.showPurpurOption(), viewModel.isPurpurVisible(),
            viewModel.loaderTypePurpurSelected());
        addLoader(LoaderType.QUILT, viewModel.showQuiltOption(), viewModel.isQuiltVisible(),
            viewModel.loaderTypeQuiltSelected());
    }

    private void addLoader(LoaderType loader, boolean isOn, Observable<Boolean> visible, Observable<Boolean> selected) {
        if (isOn) {
            addDisposable(visible.subscribe(it -> loaderDropDown.setOffered(loader, it)));
            addDisposable(selected.filter(it -> it).subscribe(it -> loaderDropDown.setLoader(loader)));
        }
    }

    private void setupOldAlphasCheckbox(JPanel minecraftVersionFilterPanel) {
        addDisposable(viewModel.oldAlphaSelected().subscribe(minecraftVersionAlphasFilterCheckbox::setSelected));
        addDisposable(viewModel.oldAlphaEnabled().subscribe(minecraftVersionAlphasFilterCheckbox::setEnabled));
        minecraftVersionAlphasFilterCheckbox.addActionListener(
            it -> viewModel.setOldAlphaSelected(minecraftVersionAlphasFilterCheckbox.isSelected()));
        if (viewModel.showOldAlphaOption()) {
            minecraftVersionFilterPanel.add(minecraftVersionAlphasFilterCheckbox);
        }
    }

    private void setupOldBetasCheckbox(JPanel minecraftVersionFilterPanel) {
        addDisposable(viewModel.oldBetaSelected().subscribe(minecraftVersionBetasFilterCheckbox::setSelected));
        addDisposable(viewModel.oldBetaEnabled().subscribe(minecraftVersionBetasFilterCheckbox::setEnabled));
        minecraftVersionBetasFilterCheckbox.addActionListener(
            it -> viewModel.setOldBetaSelected(minecraftVersionBetasFilterCheckbox.isSelected()));
        if (viewModel.showOldBetaOption()) {
            minecraftVersionFilterPanel.add(minecraftVersionBetasFilterCheckbox);
        }
    }

    private void setupSnapshotsCheckbox(JPanel minecraftVersionFilterPanel) {
        addDisposable(viewModel.snapshotSelected().subscribe(minecraftVersionSnapshotsFilterCheckbox::setSelected));
        addDisposable(viewModel.snapshotEnabled().subscribe(minecraftVersionSnapshotsFilterCheckbox::setEnabled));
        minecraftVersionSnapshotsFilterCheckbox.addActionListener(
            it -> viewModel.setSnapshotSelected(minecraftVersionSnapshotsFilterCheckbox.isSelected()));
        if (viewModel.showSnapshotOption()) {
            minecraftVersionFilterPanel.add(minecraftVersionSnapshotsFilterCheckbox);
        }
    }

    private void setupExperimentsCheckbox(JPanel minecraftVersionFilterPanel) {
        addDisposable(viewModel.experimentSelected().subscribe(minecraftVersionExperimentsFilterCheckbox::setSelected));
        addDisposable(viewModel.experimentEnabled().subscribe(minecraftVersionExperimentsFilterCheckbox::setEnabled));
        minecraftVersionExperimentsFilterCheckbox.addActionListener(
            it -> viewModel.setExperimentSelected(minecraftVersionExperimentsFilterCheckbox.isSelected()));
        if (viewModel.showExperimentOption()) {
            minecraftVersionFilterPanel.add(minecraftVersionExperimentsFilterCheckbox);
        }
    }

    private void setupReleaseCheckbox(JPanel minecraftVersionFilterPanel) {
        addDisposable(viewModel.releaseSelected().subscribe(minecraftVersionReleasesFilterCheckbox::setSelected));
        addDisposable(viewModel.releaseEnabled().subscribe(minecraftVersionReleasesFilterCheckbox::setEnabled));
        minecraftVersionReleasesFilterCheckbox.setSelected(true);
        minecraftVersionReleasesFilterCheckbox.addActionListener(
            it -> viewModel.setReleaseSelected(minecraftVersionReleasesFilterCheckbox.isSelected()));
        if (viewModel.showReleaseOption()) {
            minecraftVersionFilterPanel.add(minecraftVersionReleasesFilterCheckbox);
        }
    }

    @SuppressWarnings("null")
    private void setupMinecraftVersionsTable() {
        minecraftVersionTableModel = new DefaultTableModel(
            new String[][] {},
            new String[] { GetText.tr("Version"), GetText.tr("Released"), GetText.tr("Type") }) {
            @Override
            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return false;
            }
        };

        minecraftVersionTable = new JTable(minecraftVersionTableModel);
        minecraftVersionTable.getTableHeader().setReorderingAllowed(false);
        ((JLabel) minecraftVersionTable.getTableHeader().getDefaultRenderer())
            .setHorizontalAlignment(SwingConstants.LEADING);
        ListSelectionModel sm = minecraftVersionTable.getSelectionModel();
        sm.addListSelectionListener((e) -> {
            if (isUpdatingSelection || e.getValueIsAdjusting()) {
                return;
            }
            ListSelectionModel lsm = (ListSelectionModel) e.getSource();

            int minIndex = e.getFirstIndex();
            int maxIndex = e.getLastIndex();
            for (int i = minIndex; i <= maxIndex; i++) {
                if (lsm.isSelectedIndex(i)) {
                    viewModel.setSelectedMinecraftVersion(
                        (String) minecraftVersionTableModel.getValueAt(i, 0));
                }
            }
        });

        BehaviorSubject<Boolean> isTableSetup = BehaviorSubject.createDefault(false);

        addDisposable(viewModel.minecraftVersions().subscribe((minecraftVersions) -> {
            isUpdatingSelection = true;
            // remove all rows
            int rowCount = 0;
            if (minecraftVersionTableModel != null) {
                rowCount = minecraftVersionTableModel.getRowCount();
            }

            if (rowCount > 0) {
                for (int i = rowCount - 1; i >= 0; i--) {
                    if (minecraftVersionTableModel != null) {
                        minecraftVersionTableModel.removeRow(i);
                    }
                }
            }

            for (MCVersionRow row : minecraftVersions) {
                minecraftIcons.put(row.id, row.icon);
                if (minecraftVersionTableModel != null) {
                    minecraftVersionTableModel.addRow(
                        new Object[] {
                            row.id,
                            row.date,
                            row.type
                        });
                }
            }

            // refresh the table
            if (minecraftVersionTable != null) {
                minecraftVersionTable.revalidate();
            }
            isTableSetup.onNext(true);
            isUpdatingSelection = false;
        }));

        addDisposable(Observable.combineLatest(
            isTableSetup.filter(setup -> setup),
            viewModel.selectedMinecraftVersionIndex(),
            (setup, index) -> index).subscribe(it -> {
            if (minecraftVersionTable != null) {
                int rowCount = minecraftVersionTable.getRowCount();

                if (it < rowCount) {
                    minecraftVersionTable.setRowSelectionInterval(it, it);
                    minecraftVersionTable.revalidate();

                    if (!hasScrolledToSelection) {
                        Rectangle rect = minecraftVersionTable.getCellRect(it, 0, true);
                        minecraftVersionTable.scrollRectToVisible(rect);
                        hasScrolledToSelection = true;
                    }
                }
            }
        }));

        TableColumnModel cm = minecraftVersionTable.getColumnModel();
        cm.getColumn(0).setPreferredWidth(600);
        cm.getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object id, boolean isSelected,
                boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, id, isSelected, hasFocus, row, column);
                setIcon(minecraftIcons.get(id));
                setIconTextGap(8);
                return this;
            }
        });
        cm.getColumn(1).setPreferredWidth(120);
        cm.getColumn(2).setPreferredWidth(120);
        cm.getColumn(0).setResizable(false);
        cm.getColumn(1).setResizable(false);
        cm.getColumn(1).setMaxWidth(200);
        cm.getColumn(2).setResizable(false);
        cm.getColumn(2).setMaxWidth(200);
        minecraftVersionTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        minecraftVersionTable.setShowVerticalLines(false);
    }

    private void setupBottomPanel() {
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 5));
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -6));
        bottomPanel.add(createServerButton);
        createServerButton.addActionListener((event) -> { // user has no instances, they may not be aware this is not
            // how to play
            if (viewModel.warnUserAboutServer()) {
                int ret = DialogManager.yesNoDialog().setTitle(GetText.tr("Are you sure you want to create a server?"))
                    .setContent(
                        new HTMLBuilder().center().text(
                                GetText.tr(
                                    "Creating a server won't allow you play Minecraft, it's for letting others play together.<br/><br/>If you just want to play Minecraft, you don't want to create a server, and instead will want to create an instance.<br/><br/>Are you sure you want to create a server?"))
                            .build())
                    .setType(DialogManager.QUESTION).show();
                if (ret != 0) {
                    return;
                }
            }
            viewModel.createServer();
        });
        addDisposable(viewModel.createInstanceDisabledReason()
            .subscribe((reason) -> createInstanceButton.setToolTipText(reason.orElse(null))));
        addDisposable(viewModel.createInstanceEnabled().subscribe(createInstanceButton::setEnabled));
        addDisposable(viewModel.createServerEnabled().subscribe(createServerButton::setEnabled));
        bottomPanel.add(createInstanceButton);
        createInstanceButton.addActionListener((event) -> viewModel.createInstance());
        page.add(bottomPanel, BorderLayout.SOUTH);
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
    protected void createViewModel() {
        viewModel = new CreatePackViewModel();
    }

    @Override
    protected void onShow() {
        hasScrolledToSelection = false;
        nameField = new JTextField(32);
        descriptionField = new JTextArea(2, 40);
        minecraftVersionReleasesFilterCheckbox = new JCheckBox(getReleasesText());
        minecraftVersionExperimentsFilterCheckbox = new JCheckBox(getExperimentsText());
        minecraftVersionSnapshotsFilterCheckbox = new JCheckBox(getSnapshotsText());
        minecraftVersionBetasFilterCheckbox = new JCheckBox(getBetasText());
        minecraftVersionAlphasFilterCheckbox = new JCheckBox(getAlphasText());
        loaderDropDown = new LoaderDropDown(viewModel::setLoaderType);
        loaderVersionsDropDown = new JComboBox<>();
        loaderVersionsDropDown.setPreferredSize(loaderDropDown.getPreferredSize());
        createServerButton = new JButton(getCreateServerText());
        createInstanceButton = new PrimaryButton(getCreateInstanceText());

        setupMainPanel();
        setupBottomPanel();
    }

    @Override
    protected void onDestroy() {
        removeAll();
        page = null;
        nameField = null;
        descriptionField = null;
        minecraftVersionReleasesFilterCheckbox = null;
        minecraftVersionExperimentsFilterCheckbox = null;
        minecraftVersionSnapshotsFilterCheckbox = null;
        minecraftVersionBetasFilterCheckbox = null;
        minecraftVersionAlphasFilterCheckbox = null;
        loaderDropDown = null;
        loaderVersionsDropDown = null;
        createServerButton = null;
        createInstanceButton = null;
    }
}