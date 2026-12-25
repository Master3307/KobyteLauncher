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
package com.atlauncher.gui.dialogs;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.compat.ModUpdates;
import com.atlauncher.data.DisableableMod;
import com.atlauncher.data.Instance;
import com.atlauncher.data.InstanceExportFormat;
import com.atlauncher.data.ModManagement;
import com.atlauncher.data.Server;
import com.atlauncher.gui.AddMods;
import com.atlauncher.gui.components.LineIcon;
import com.atlauncher.gui.components.ModsJCheckBox;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.gui.handlers.ModsJCheckBoxTransferHandler;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.network.Analytics;
import com.atlauncher.packs.ModsFromPack;
import com.atlauncher.utils.FilePicker;
import com.atlauncher.utils.FileUtils;
import com.atlauncher.utils.ModPlatforms;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Utils;
import com.formdev.flatlaf.icons.FlatSearchIcon;

/**
 * All mods of an instance or server in one list. The boxes on the left choose mods for the buttons below, the check
 * marks on the right show which are enabled.
 */
public class EditModsDialog extends JDialog {
    private static final long serialVersionUID = 7004414192679481818L;

    public final ModManagement instanceOrServer;

    private static final int CHOSEN_COLUMN = 0;
    private static final int NAME_COLUMN = 1;
    private static final int ENABLED_COLUMN = 5;

    private final List<DisableableMod> mods = new ArrayList<>();
    private final ModsTable model = new ModsTable();
    private final TableRowSorter<ModsTable> sorter = new TableRowSorter<>(model);
    private final JTable table = new JTable(model) {
        /**
         * A click adds a mod to the chosen ones or takes it away, the others stay as they are. A click on the last
         * column isn't about choosing.
         */
        @Override
        public void changeSelection(int row, int column, boolean toggle, boolean extend) {
            boolean isClick = EventQueue.getCurrentEvent() instanceof MouseEvent;
            if (!isClick || convertColumnIndexToModel(column) != ENABLED_COLUMN) {
                super.changeSelection(row, column, toggle || (isClick && !extend), extend);
            }
        }
    };
    /**
     * Also has those that the search hides, which the table itself forgets
     */
    private final Set<DisableableMod> chosen = new HashSet<>();
    private boolean isRestoring = false;
    private final JLabel count = new JLabel();
    private JButton checkForUpdatesButton;
    private JButton reinstallButton;
    private JButton enableButton;
    private JButton disableButton;
    private JButton removeButton;
    private JButton refreshMetadataButton;
    private String state = "";

    public EditModsDialog(Instance instance) {
        super(App.launcher.getParent(),
            // #. {0} is the name of the instance
            GetText.tr("Editing Mods For {0}", instance.launcher.name), ModalityType.DOCUMENT_MODAL);
        this.instanceOrServer = instance;

        setup();
    }

    public EditModsDialog(Server server) {
        super(App.launcher.getParent(),
            // #. {0} is the name of the instance
            GetText.tr("Editing Mods For {0}", server.name), ModalityType.DOCUMENT_MODAL);
        this.instanceOrServer = server;

        setup();
    }

    private void setup() {
        setSize(900, 600);
        setMinimumSize(new Dimension(820, 420));
        setLocationRelativeTo(App.launcher.getParent());
        setResizable(true);
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent arg0) {
                dispose();
            }
        });

        setupComponents();

        instanceOrServer.scanMissingMods(this);

        loadMods();
    }

    private void setupComponents() {
        Analytics.sendScreenView("Edit Mods Dialog");

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(createTop(), BorderLayout.NORTH);
        content.add(createList(), BorderLayout.CENTER);
        content.add(createBottom(), BorderLayout.SOUTH);
        setContentPane(content);
        // the first button would have it otherwise
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                table.requestFocusInWindow();
            }

            // the launcher behind it can be used meanwhile
            @Override
            public void windowActivated(WindowEvent e) {
                if (!getState().equals(state)) {
                    loadMods();
                }
            }
        });
    }

    /**
     * What gets mods in and out, and the search
     */
    private JPanel createTop() {
        JPanel buttons = createRow();

        JButton browse = new PrimaryButton(isForPlugins() ? GetText.tr("Add Plugins") : GetText.tr("Add Mods"));
        browse.addActionListener(e -> AddMods.open(browse, instanceOrServer, this::reloadPanels));
        buttons.add(browse);

        JButton addFiles = new JButton(GetText.tr("Add Files"));
        addFiles.addActionListener(e -> addFiles());
        addButton(buttons, addFiles);

        if (instanceOrServer instanceof Instance) {
            JButton addFromPack = new JButton(GetText.tr("Add From Pack"));
            addFromPack.setToolTipText(GetText.tr("Adds the mods of a shared file or .mrpack to this instance."));
            addFromPack.addActionListener(e -> addFromPack((Instance) instanceOrServer));
            addButton(buttons, addFromPack);

            JButton share = new JButton(GetText.tr("Share Mods"));
            share.setToolTipText(GetText.tr("Saves only the mods as a file that others can add or install."));
            share.addActionListener(e -> shareMods((Instance) instanceOrServer));
            addButton(buttons, share);
        }

        JTextField search = new JTextField(18);
        search.setName("modSearch");
        search.putClientProperty("JTextField.placeholderText", GetText.tr("Search"));
        search.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
        search.putClientProperty("JTextField.showClearButton", true);
        search.getDocument().addDocumentListener(new DocumentListener() {
            private void changed() {
                String text = search.getText().trim().toLowerCase(Locale.ENGLISH);
                isRestoring = true;
                sorter.setRowFilter(text.isEmpty() ? null : new RowFilter<ModsTable, Integer>() {
                    @Override
                    public boolean include(Entry<? extends ModsTable, ? extends Integer> entry) {
                        DisableableMod mod = mods.get(entry.getIdentifier());
                        return (mod.getName() + " " + mod.file).toLowerCase(Locale.ENGLISH).contains(text);
                    }
                });
                showChosen();
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                changed();
            }
        });

        JPanel top = new JPanel(new BorderLayout(12, 0));
        top.add(buttons, BorderLayout.CENTER);
        top.add(search, BorderLayout.EAST);
        return top;
    }

    private JScrollPane createList() {
        sorter.setComparator(NAME_COLUMN, String.CASE_INSENSITIVE_ORDER);
        table.setName("mods");
        table.setRowSorter(sorter);
        table.setFillsViewportHeight(true);
        table.setShowGrid(false);
        table.getTableHeader().setReorderingAllowed(false);
        ((JLabel) table.getTableHeader().getDefaultRenderer()).setHorizontalAlignment(SwingConstants.LEADING);
        table.setDefaultRenderer(String.class, new ModRenderer());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!isRestoring && !e.getValueIsAdjusting()) {
                for (int row = 0; row < table.getRowCount(); row++) {
                    DisableableMod mod = mods.get(table.convertRowIndexToModel(row));
                    if (table.isRowSelected(row)) {
                        chosen.add(mod);
                    } else {
                        chosen.remove(mod);
                    }
                }
                selectionChanged();
            }
        });
        int[] widths = { 36, 310, 110, 110, 230, 70 };
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getColumnModel().getColumn(CHOSEN_COLUMN).setMaxWidth(widths[CHOSEN_COLUMN]);
        table.getColumnModel().getColumn(CHOSEN_COLUMN).setHeaderRenderer(new ChooseAllRenderer());
        table.getColumnModel().getColumn(ENABLED_COLUMN).setMaxWidth(widths[ENABLED_COLUMN]);
        sorter.setSortable(CHOSEN_COLUMN, false);
        table.getTableHeader().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (table.columnAtPoint(e.getPoint()) == CHOSEN_COLUMN) {
                    if (areAllChosen()) {
                        table.clearSelection();
                    } else {
                        table.selectAll();
                    }
                }
            }
        });

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                if (SwingUtilities.isLeftMouseButton(e) && row >= 0
                    && table.columnAtPoint(e.getPoint()) == ENABLED_COLUMN) {
                    DisableableMod mod = mods.get(table.convertRowIndexToModel(row));
                    setEnabled(Collections.singletonList(mod), mod.isDisabled());
                }
                showMenu(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                showMenu(e);
            }
        });
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
            .put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "remove");
        table.getActionMap().put("remove", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!chosen.isEmpty()) {
                    removeMods();
                }
            }
        });

        JScrollPane scroller = new JScrollPane(table);
        scroller.getVerticalScrollBar().setUnitIncrement(16);
        ModsJCheckBoxTransferHandler dropHandler = new ModsJCheckBoxTransferHandler(this, true);
        table.setTransferHandler(dropHandler);
        scroller.setTransferHandler(dropHandler);
        return scroller;
    }

    /**
     * What is done with the chosen mods
     */
    private JPanel createBottom() {
        JPanel buttons = createRow();

        checkForUpdatesButton = new JButton(GetText.tr("Check For Updates"));
        checkForUpdatesButton.addActionListener(e -> checkForUpdates());
        reinstallButton = new JButton(GetText.tr("Reinstall"));
        reinstallButton.addActionListener(e -> reinstall());
        if (canUpdate()) {
            addButton(buttons, checkForUpdatesButton);
            addButton(buttons, reinstallButton);
        }

        refreshMetadataButton = new JButton(GetText.tr("Refresh Metadata"));
        refreshMetadataButton.setToolTipText(GetText.tr("Looks up again where the mods are from and what they are."));
        refreshMetadataButton.addActionListener(e -> refreshMetadata());
        addButton(buttons, refreshMetadataButton);

        enableButton = new JButton(GetText.tr("Enable"));
        enableButton.addActionListener(e -> setEnabled(getSelected(), true));
        addButton(buttons, enableButton);

        disableButton = new JButton(GetText.tr("Disable"));
        disableButton.addActionListener(e -> setEnabled(getSelected(), false));
        addButton(buttons, disableButton);

        removeButton = new JButton(GetText.tr("Remove"));
        removeButton.addActionListener(e -> removeMods());
        addButton(buttons, removeButton);

        JPanel bottom = new JPanel(new BorderLayout(12, 0));
        bottom.add(count, BorderLayout.CENTER);
        bottom.add(buttons, BorderLayout.EAST);
        return bottom;
    }

    private static JPanel createRow() {
        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.LINE_AXIS));
        return row;
    }

    private static void addButton(JPanel row, JButton button) {
        if (row.getComponentCount() > 0) {
            row.add(Box.createHorizontalStrut(6));
        }
        row.add(button);
    }

    private boolean isForPlugins() {
        return instanceOrServer.getLoaderVersion() != null && (instanceOrServer.getLoaderVersion().isPaper()
            || instanceOrServer.getLoaderVersion().isPurpur());
    }

    private boolean canUpdate() {
        return instanceOrServer instanceof Server
            || ((Instance) instanceOrServer).launcher.enableCurseForgeIntegration;
    }

    private void showMenu(MouseEvent e) {
        int row = table.rowAtPoint(e.getPoint());
        if (!e.isPopupTrigger() || row < 0) {
            return;
        }
        new ModsJCheckBox(mods.get(table.convertRowIndexToModel(row)), this).getContextMenu()
            .show(table, e.getX(), e.getY());
    }

    private boolean areAllChosen() {
        return table.getRowCount() > 0 && table.getSelectedRowCount() == table.getRowCount();
    }

    /**
     * Marks the chosen mods again after the rows changed
     */
    private void showChosen() {
        isRestoring = true;
        table.clearSelection();
        for (int row = 0; row < table.getRowCount(); row++) {
            if (chosen.contains(mods.get(table.convertRowIndexToModel(row)))) {
                table.addRowSelectionInterval(row, row);
            }
        }
        isRestoring = false;
        selectionChanged();
    }

    private void addFiles() {
        String[] modTypes;

        if (instanceOrServer instanceof Instance) {
            modTypes = new String[] { "Mods Folder", "Data Pack", "Resource Pack", "Shader Pack",
                "Inside Minecraft.jar" };
        } else if (instanceOrServer.getLoaderVersion() != null && (instanceOrServer.getLoaderVersion().isPaper()
            || instanceOrServer.getLoaderVersion().isPurpur())) {
            modTypes = new String[] { "Plugins Folder" };
        } else {
            modTypes = new String[] { "Mods Folder" };
        }

        FileChooserDialog fcd = new FileChooserDialog(this, GetText.tr("Add Mod"), GetText.tr("Mod"),
            GetText.tr("Add"), GetText.tr("Type of Mod"), modTypes);
        fcd.setVisible(true);

        if (fcd.wasClosed()) {
            return;
        }

        final ProgressDialog<Object> progressDialog = new ProgressDialog<>(GetText.tr("Copying Mods"), 0,
            GetText.tr("Copying Mods"), this);

        progressDialog.addThread(new Thread(() -> {
            List<File> files = fcd.getChosenFiles();
            if (files != null && !files.isEmpty()) {
                boolean reload = false;
                for (File file : files) {
                    String typeTemp = fcd.getSelectorValue();
                    com.atlauncher.data.Type type = null;
                    if (typeTemp.equalsIgnoreCase("Mods Folder")) {
                        type = com.atlauncher.data.Type.mods;
                    } else if (typeTemp.equalsIgnoreCase("Inside Minecraft.jar")) {
                        int ret = DialogManager.yesNoDialog().setTitle(GetText.tr("Add As Mod?"))
                            .setContent(new HTMLBuilder().text(GetText.tr(
                                    "Adding as Inside Minecraft.jar is usually not what you want and will likely cause issues.<br/><br/>If you're adding mods this is usually not correct. Do you want to add this as a mod instead?"))
                                .build())
                            .setType(DialogManager.WARNING).show();

                        if (ret != 0) {
                            type = com.atlauncher.data.Type.jar;
                        } else {
                            type = com.atlauncher.data.Type.mods;
                        }
                    } else if (typeTemp.equalsIgnoreCase("CoreMods Mod")) {
                        type = com.atlauncher.data.Type.coremods;
                    } else if (typeTemp.equalsIgnoreCase("Texture Pack")) {
                        type = com.atlauncher.data.Type.texturepack;
                    } else if (typeTemp.equalsIgnoreCase("Data Pack")) {
                        type = com.atlauncher.data.Type.datapack;
                    } else if (typeTemp.equalsIgnoreCase("Resource Pack")) {
                        type = com.atlauncher.data.Type.resourcepack;
                    } else if (typeTemp.equalsIgnoreCase("Shader Pack")) {
                        type = com.atlauncher.data.Type.shaderpack;
                    } else if (typeTemp.equalsIgnoreCase("Plugins Folder")) {
                        type = com.atlauncher.data.Type.plugins;
                    }
                    if (type != null) {
                        DisableableMod mod = DisableableMod.generateMod(file, type,
                            App.settings.enableAddedModsByDefault);
                        File copyTo = App.settings.enableAddedModsByDefault ? mod.getFile(instanceOrServer)
                            : mod.getDisabledFile(instanceOrServer);

                        if (copyTo.exists()) {
                            LogManager.warn("The file " + file.getName() + " already exists. Not adding!");
                            continue;
                        }

                        if (!copyTo.getParentFile().exists()) {
                            copyTo.getParentFile().mkdirs();
                        }

                        if (Utils.copyFile(file, copyTo, true)) {
                            instanceOrServer.addMod(mod);
                            reload = true;
                        }
                    }
                }
                if (reload) {
                    reloadPanels();
                }
            }
            progressDialog.close();
        }));

        progressDialog.start();
    }

    private void addFromPack(Instance instance) {
        for (Path file : FilePicker.open(this, false)) {
            ModsFromPack pack;
            try {
                pack = new ModsFromPack(file);
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't read " + file, e);
                showProblem(GetText.tr("{0} isn't a Kobyte or Modrinth pack.", file.getFileName()));
                continue;
            }
            if (!instance.id.equals(pack.getMinecraft()) && DialogManager.yesNoDialog().setParent(this)
                .setTitle(GetText.tr("Add From Pack"))
                .setContent(GetText.tr("These mods are for Minecraft {0}, and this instance has {1}. Add them anyway?",
                    pack.getMinecraft(), instance.id))
                .setType(DialogManager.WARNING).show() != DialogManager.YES_OPTION) {
                continue;
            }

            ProgressDialog<Integer> progress = new ProgressDialog<>(GetText.tr("Add From Pack"), 0,
                GetText.tr("Adding the mods"), this);
            progress.addThread(new Thread(() -> {
                try {
                    progress.setReturnValue(pack.addTo(instance.getRoot()));
                } catch (IOException e) {
                    LogManager.logStackTrace("Couldn't add the mods of " + file, e);
                }
                progress.close();
            }));
            progress.start();

            // finds the new files and what they are
            instance.scanMissingMods(this);
            loadMods();
            reloadPanels();
            if (progress.getReturnValue() == null) {
                showProblem(GetText.tr("Not all mods could be added. The console says why."));
            } else if (progress.getReturnValue() == 0) {
                showProblem(GetText.tr("This instance already has all mods of {0}.", file.getFileName()));
            }
        }
    }

    private void shareMods(Instance instance) {
        Path target = FilePicker.save(this, instance.getSafeName() + "Mods", ".mrpack");
        if (target == null) {
            return;
        }
        ProgressDialog<Boolean> progress = new ProgressDialog<>(GetText.tr("Share Mods"), 0,
            GetText.tr("Saving the mods"), this);
        progress.addThread(new Thread(() -> {
            try {
                Path folder = Files.createTempDirectory(FileSystem.TEMP, "share");
                Path pack = instance.export(instance.launcher.name, "1", "", InstanceExportFormat.KOBYTE,
                    folder.toString(), Collections.singletonList("mods")).left();
                if (pack != null) {
                    Files.move(pack, target, StandardCopyOption.REPLACE_EXISTING);
                    progress.setReturnValue(true);
                }
                FileUtils.deleteDirectory(folder);
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't save the mods", e);
            }
            progress.close();
        }));
        progress.start();

        if (progress.getReturnValue() == null) {
            showProblem(GetText.tr("The mods couldn't be saved. The console says why."));
        } else {
            OS.openFileExplorer(target, true);
        }
    }

    private void showProblem(String text) {
        DialogManager.okDialog().setParent(this).setTitle(getTitle()).setContent(text).setType(DialogManager.WARNING)
            .show();
    }

    /**
     * Changes with everything the table shows, so that it is only read anew if another window changed something
     */
    private String getState() {
        return instanceOrServer.getMods().stream()
            .map(mod -> mod.file + mod.disabled + mod.version + mod.skipped).collect(Collectors.joining("\n"));
    }

    private void loadMods() {
        state = getState();
        isRestoring = true;
        mods.clear();
        instanceOrServer.getMods().stream().filter(DisableableMod::wasSelected)
            .filter(m -> !m.skipped && m.type != com.atlauncher.data.Type.worlds)
            .sorted(Comparator.comparing(DisableableMod::getName, String.CASE_INSENSITIVE_ORDER)).forEach(mods::add);
        model.fireTableDataChanged();
        chosen.retainAll(mods);
        showChosen();
    }

    private List<DisableableMod> getSelected() {
        return mods.stream().filter(chosen::contains).collect(Collectors.toList());
    }

    private void selectionChanged() {
        List<DisableableMod> selected = getSelected();
        // without a choice it checks all of them
        checkForUpdatesButton.setEnabled((selected.isEmpty() ? mods : selected).stream()
            .anyMatch(DisableableMod::isUpdatable));
        reinstallButton.setEnabled(selected.stream().anyMatch(DisableableMod::isUpdatable));
        refreshMetadataButton.setEnabled(!selected.isEmpty());
        enableButton.setEnabled(selected.stream().anyMatch(DisableableMod::isDisabled));
        disableButton.setEnabled(selected.stream().anyMatch(mod -> !mod.isDisabled()));
        removeButton.setEnabled(!selected.isEmpty());

        long disabled = mods.stream().filter(DisableableMod::isDisabled).count();
        count.setText(!selected.isEmpty() ? GetText.tr("{0} of {1} chosen", selected.size(), mods.size())
            : mods.isEmpty() ? GetText.tr("Nothing here yet")
            : GetText.tr("{0} enabled, {1} disabled", mods.size() - disabled, disabled));
        table.getTableHeader().repaint();
    }

    /**
     * Mods from Modrinth are checked together in one window. The others are asked for one by one, as before.
     */
    private void checkForUpdates() {
        List<DisableableMod> selected = (chosen.isEmpty() ? this.mods : getSelected()).stream()
            .filter(DisableableMod::isUpdatable).collect(Collectors.toList());
        Map<Boolean, List<DisableableMod>> mods = selected.stream()
            .collect(Collectors.partitioningBy(ModUpdates::canUpdate));

        if (!mods.get(true).isEmpty()) {
            ModUpdatesDialog.check(this, Collections.singletonMap(instanceOrServer, mods.get(true)));
        }

        if (!mods.get(false).isEmpty()) {
            ProgressDialog<Void> progressDialog = new ProgressDialog<>(GetText.tr("Checking For Updates"),
                mods.get(false).size(), GetText.tr("Checking For Updates"), this);
            progressDialog.addThread(new Thread(() -> {
                for (DisableableMod mod : mods.get(false)) {
                    mod.checkForUpdate(progressDialog, instanceOrServer);
                    progressDialog.doneTask();
                }

                progressDialog.close();
            }));
            progressDialog.start();

            DialogManager.okDialog().setTitle(GetText.tr("Checking For Updates Complete"))
                .setContent(GetText.tr("The selected mods have been checked for updates.")).show();
        }

        reloadPanels();
    }

    private void reinstall() {
        for (DisableableMod mod : getSelected()) {
            if (mod.isUpdatable()) {
                mod.reinstall(this, instanceOrServer);
            }
        }
        reloadPanels();
    }

    private void setEnabled(List<DisableableMod> changed, boolean isEnabled) {
        for (DisableableMod mod : changed) {
            if (isEnabled) {
                mod.enable(instanceOrServer);
            } else {
                mod.disable(instanceOrServer);
            }
        }
        reloadPanels();
    }

    private void removeMods() {
        int ret = DialogManager.yesNoDialog(false)
            .setTitle(GetText.tr("Delete Selected Mods?"))
            .setContent(new HTMLBuilder().center().text(GetText.tr(
                    "This will delete the selected mods from the instance.<br/><br/>Are you sure you want to do this?"))
                .build())
            .setType(DialogManager.WARNING).show();

        if (ret == 0) {
            for (DisableableMod mod : getSelected()) {
                instanceOrServer.getMods().remove(mod);
                FileUtils.delete((mod.isDisabled() ? mod.getDisabledFile(instanceOrServer)
                    : mod.getFile(instanceOrServer)).toPath(), true);
            }
            reloadPanels();
        }
    }

    private void refreshMetadata() {
        List<DisableableMod> modsToRefresh = getSelected();
        final ProgressDialog<Boolean> dialog = new ProgressDialog<>(GetText.tr("Refreshing Metadata"), 0,
            GetText.tr("Refreshing Metadata"),
            "Aborting refreshing metadata");
        dialog.addThread(new Thread(() -> {
            ModPlatforms.identify(modsToRefresh, instanceOrServer, true);

            instanceOrServer.save();

            dialog.close();
        }));
        dialog.start();

        reloadPanels();
    }

    /**
     * Saves what changed and shows it. Other parts of the launcher call it too.
     */
    public void reloadPanels() {
        instanceOrServer.save();
        loadMods();
    }

    private static String getKind(com.atlauncher.data.Type type) {
        switch (type) {
            case plugins:
                return GetText.tr("Plugin");
            case resourcepack:
            case texturepack:
                return GetText.tr("Resource Pack");
            case shaderpack:
                return GetText.tr("Shader Pack");
            case datapack:
                return GetText.tr("Data Pack");
            default:
                return GetText.tr("Mod");
        }
    }

    private class ModsTable extends AbstractTableModel {
        private final String[] columns = { "", GetText.tr("Name"), GetText.tr("Version"),
            GetText.tr("Type"), GetText.tr("File"), GetText.tr("Enabled") };

        @Override
        public int getRowCount() {
            return mods.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == CHOSEN_COLUMN ? Boolean.class : String.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            DisableableMod mod = mods.get(row);
            switch (column) {
                case CHOSEN_COLUMN:
                    return chosen.contains(mod);
                case NAME_COLUMN:
                    return mod.getName();
                case 2:
                    // many mods say this when they don't know it
                    return mod.getVersion() == null || mod.getVersion().equals("Unknown") ? "" : mod.getVersion();
                case 3:
                    return getKind(mod.type);
                case ENABLED_COLUMN:
                    return mod.isDisabled() ? GetText.tr("No") : GetText.tr("Yes");
                default:
                    return mod.file;
            }
        }
    }

    /**
     * Disabled mods are paler, and the tooltip says what a mod does
     */
    private class ModRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
            boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
            DisableableMod mod = mods.get(table.convertRowIndexToModel(row));
            if (!isSelected) {
                setForeground(mod.isDisabled() ? UIManager.getColor("Label.disabledForeground")
                    : mod.hasColour() ? mod.getColour() : table.getForeground());
            }
            boolean isMark = table.convertColumnIndexToModel(column) == ENABLED_COLUMN;
            setHorizontalAlignment(isMark ? SwingConstants.CENTER : SwingConstants.LEADING);
            setIcon(isMark && !mod.isDisabled() ? LineIcon.CHECK : null);
            if (isMark) {
                setText("");
                setToolTipText(mod.isDisabled() ? GetText.tr("Click to enable") : GetText.tr("Click to disable"));
                return this;
            }
            String description = mod.getDescription();
            setToolTipText(description == null || description.isEmpty() ? null
                : new HTMLBuilder().text(description).split(100).build());
            return this;
        }
    }

    /**
     * The box in the header, which chooses all mods that are shown
     */
    private class ChooseAllRenderer implements TableCellRenderer {
        private final JCheckBox box = new JCheckBox();

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
            boolean hasFocus, int row, int column) {
            box.updateUI();
            box.setHorizontalAlignment(SwingConstants.CENTER);
            box.setBackground(table.getTableHeader().getBackground());
            box.setSelected(areAllChosen());
            return box;
        }
    }
}
