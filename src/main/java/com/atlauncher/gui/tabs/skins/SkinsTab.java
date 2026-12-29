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
package com.atlauncher.gui.tabs.skins;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.Gsons;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.MicrosoftAccount;
import com.atlauncher.data.microsoft.Cape;
import com.atlauncher.data.microsoft.Profile;
import com.atlauncher.gui.components.DropDownButton;
import com.atlauncher.gui.components.LineIcon;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.gui.panels.HierarchyPanel;
import com.atlauncher.gui.tabs.Tab;
import com.atlauncher.managers.AccountManager;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.skins.PlayerTextures;
import com.atlauncher.skins.SeenSkins;
import com.atlauncher.skins.Skin;
import com.atlauncher.skins.SkinFile;
import com.atlauncher.skins.SkinImage;
import com.atlauncher.skins.SkinImport;
import com.atlauncher.skins.SkinLibrary;
import com.atlauncher.skins.SkinModel;
import com.atlauncher.skins.Wardrobe;
import com.atlauncher.utils.ComboItem;
import com.atlauncher.utils.FilePicker;
import com.atlauncher.utils.MicrosoftAuthAPI;
import com.atlauncher.utils.OS;
import com.formdev.flatlaf.FlatClientProperties;

/**
 * The user's skins: a list of all, and the chosen one in 3D beside it.
 */
public class SkinsTab extends HierarchyPanel implements Tab {
    private static final int TILE_WIDTH = 152;
    private static final int GAP = 10;
    private static final int PICTURE_WIDTH = 100;
    private static final int PICTURE_HEIGHT = 160;

    private final SkinLibrary library = SkinLibrary.OWN;

    /**
     * Small pictures for the list, by the skin's hash and arms. Drawn one after the other when they are first seen.
     */
    private final Map<String, BufferedImage> pictures = new HashMap<>();
    private final Set<String> drawing = new HashSet<>();
    private ExecutorService drawer;

    private final DefaultListModel<Skin> shownSkins = new DefaultListModel<>();
    private JList<Skin> list;
    private JTextField search;
    private JPanel cards;
    private JLabel empty;
    private SkinView view;
    private JLabel title;
    private JLabel subtitle;
    private JComboBox<ComboItem<Object>> cape;
    private JTextField player;
    private JLabel playerLabel;
    private JLabel capeInfo;
    private JButton wearCape;
    private JButton wear;
    private JButton edit;
    private JButton duplicate;
    private JButton share;
    private JButton savePicture;
    private JButton delete;
    private JPanel buttons;

    /**
     * The hash of the skin the account wears, or null if that isn't known
     */
    private String wornId;

    /**
     * The account to dress, if it's not the one in use
     */
    private MicrosoftAccount chosenAccount;

    /**
     * Counts the capes asked for, because an old answer may come after a new question
     */
    private int capeRequest;

    public SkinsTab() {
        super(new BorderLayout());
    }

    /**
     * Opens this page to change the skin of an account that isn't in use
     */
    public void showFor(MicrosoftAccount account) {
        chosenAccount = account;
        App.navigate(UIConstants.LAUNCHER_SKINS_TAB);
    }

    @Override
    protected void onShow() {
        drawer = createDrawer("skin-pictures");

        add(createPreview(), BorderLayout.WEST);
        JPanel right = new JPanel(new BorderLayout(0, 12));
        right.setBorder(BorderFactory.createEmptyBorder(16, 0, 16, 16));
        right.add(createTopRow(), BorderLayout.NORTH);
        right.add(createList(), BorderLayout.CENTER);
        add(right, BorderLayout.CENTER);
        setTransferHandler(new Drop());

        // those from before the launcher saved them by itself
        AccountManager.getAccounts().forEach(account -> Wardrobe.keepWornSkin(
            FileSystem.SKINS.resolve(account.getUUIDNoDashes() + ".png"), account.minecraftUsername, library));
        wornId = findWornId();
        showSkins(library.getSkins().stream().filter(skin -> skin.id.equals(wornId)).collect(Collectors.toList()));
        loadOwnCapes();
    }

    /**
     * Draws one picture after the other, and lets the rest of the launcher go first
     */
    @SuppressWarnings("ThreadPriorityCheck") // only a wish, nothing depends on it
    static ExecutorService createDrawer(String name) {
        return Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, name);
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY);
            return thread;
        });
    }

    private String findWornId() {
        Path worn = getWornFile();
        try {
            return worn == null ? null : SkinImage.hash(SkinImage.read(Files.readAllBytes(worn)));
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't read the skin of the account", e);
            return null;
        }
    }

    /**
     * @return null without an account, or if its skin wasn't downloaded yet
     */
    private Path getWornFile() {
        MicrosoftAccount account = getAccount();
        Path worn = account == null ? null : FileSystem.SKINS.resolve(account.getUUIDNoDashes() + ".png");
        return worn == null || !Files.exists(worn) ? null : worn;
    }

    private MicrosoftAccount getAccount() {
        // it could have been removed since
        return AccountManager.getAccounts().contains(chosenAccount) ? chosenAccount
            : AccountManager.getSelectedAccount();
    }

    private Window getWindow() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private JPanel createPreview() {
        view = new SkinView();
        title = new JLabel("", SwingConstants.CENTER);
        title.setFont(App.THEME.getBoldFont().deriveFont(18f));
        subtitle = new JLabel("", SwingConstants.CENTER);
        subtitle.setForeground(UIManager.getColor("Label.disabledForeground"));

        JPanel options = new JPanel(new GridBagLayout());
        JComboBox<ComboItem<SkinModel.Animation>> animation = new JComboBox<>();
        getAnimationNames().forEach((one, name) -> animation.addItem(new ComboItem<>(one, name)));
        animation.addActionListener(e -> view.setAnimation(
            ((ComboItem<SkinModel.Animation>) animation.getSelectedItem()).getValue()));
        addOption(options, 0, GetText.tr("Animation"), animation);

        cape = new JComboBox<>();
        cape.addItem(new ComboItem<>(null, GetText.tr("None")));
        cape.addItem(new ComboItem<>(PlayerTextures.CapeProvider.MINECRAFT, "Minecraft"));
        cape.addItem(new ComboItem<>(PlayerTextures.CapeProvider.OPTIFINE, "OptiFine"));
        cape.addItem(new ComboItem<>(PlayerTextures.CapeProvider.MINECRAFT_CAPES, "MinecraftCapes"));
        cape.addItem(new ComboItem<>(PlayerTextures.CapeProvider.LABYMOD, "LabyMod"));
        cape.setToolTipText(
            GetText.tr("Capes of OptiFine, MinecraftCapes and LabyMod are only seen by players who have that mod."));
        cape.addActionListener(e -> showCape(true));
        addOption(options, 1, GetText.tr("Cape"), cape);

        player = new JTextField(getAccount() == null ? "" : getAccount().minecraftUsername);
        player.putClientProperty("JTextField.placeholderText", GetText.tr("Player's name"));
        player.addActionListener(e -> showCape(true));
        playerLabel = addOption(options, 2, GetText.tr("Cape of"), player);
        showPlayerField();

        capeInfo = new JLabel("", SwingConstants.CENTER);
        capeInfo.setVisible(false);
        capeInfo.setForeground(UIManager.getColor("Label.disabledForeground"));
        wearCape = new JButton(GetText.tr("Wear Cape"));
        wearCape.addActionListener(e -> wearCape());
        wearCape.setVisible(getAccount() != null && MicrosoftAuthAPI.canSignIn());

        JCheckBox outer = new JCheckBox(GetText.tr("Outer layer"), true);
        outer.addActionListener(e -> view.setOuterLayer(outer.isSelected()));
        JCheckBox night = new JCheckBox(GetText.tr("Night"));
        night.setToolTipText(GetText.tr("Shows what glows for players with the mod Entity Texture Features."));
        night.addActionListener(e -> view.setNight(night.isSelected()));
        JPanel checks = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        checks.add(outer);
        checks.add(night);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridwidth = 2;
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 4, 0);
        gbc.gridy = 3;
        options.add(capeInfo, gbc);
        gbc.gridy = 4;
        options.add(wearCape, gbc);
        gbc.gridy = 5;
        options.add(checks, gbc);

        JPanel names = new JPanel(new BorderLayout(0, 2));
        names.add(title, BorderLayout.NORTH);
        names.add(subtitle, BorderLayout.CENTER);
        JPanel below = new JPanel(new BorderLayout(0, 12));
        below.add(names, BorderLayout.NORTH);
        below.add(createButtons(), BorderLayout.CENTER);
        below.add(options, BorderLayout.SOUTH);

        JPanel preview = new JPanel(new BorderLayout(0, 8));
        preview.putClientProperty(FlatClientProperties.STYLE_CLASS, "card");
        preview.add(view, BorderLayout.CENTER);
        preview.add(below, BorderLayout.SOUTH);
        for (JPanel part : new JPanel[] {names, below, options, checks}) {
            part.setOpaque(false);
        }

        JPanel left = new JPanel(new BorderLayout());
        left.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        left.setPreferredSize(new Dimension(332, 100));
        left.add(preview, BorderLayout.CENTER);
        return left;
    }

    /**
     * Only the capes of other mods are asked for by name
     */
    private void showPlayerField() {
        boolean isNeeded = ((ComboItem<Object>) cape.getSelectedItem()).getValue() instanceof PlayerTextures.CapeProvider;
        player.setVisible(isNeeded);
        playerLabel.setVisible(isNeeded);
    }

    private void setCapeInfo(String text) {
        capeInfo.setText(text);
        capeInfo.setVisible(!text.isEmpty());
    }

    private static Map<SkinModel.Animation, String> getAnimationNames() {
        Map<SkinModel.Animation, String> names = new EnumMap<>(SkinModel.Animation.class);
        names.put(SkinModel.Animation.STANDING, GetText.tr("Standing"));
        names.put(SkinModel.Animation.WALKING, GetText.tr("Walking"));
        names.put(SkinModel.Animation.RUNNING, GetText.tr("Running"));
        names.put(SkinModel.Animation.WAVING, GetText.tr("Waving"));
        names.put(SkinModel.Animation.CROUCHING, GetText.tr("Crouching"));
        names.put(SkinModel.Animation.SITTING, GetText.tr("Sitting"));
        names.put(SkinModel.Animation.FLYING, GetText.tr("Flying"));
        return names;
    }

    private static JLabel addOption(JPanel options, int row, String text, JComponent field) {
        JLabel label = new JLabel(text);
        label.setLabelFor(field);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = row;
        gbc.anchor = GridBagConstraints.LINE_START;
        gbc.insets = new Insets(0, 0, 6, 12);
        options.add(label, gbc);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        gbc.insets = new Insets(0, 0, 6, 0);
        options.add(field, gbc);
        return label;
    }

    private JPanel createTopRow() {
        JPopupMenu menu = new JPopupMenu();
        addItem(menu, GetText.tr("Files"), () -> importPaths(FilePicker.open(getWindow(), false)));
        addItem(menu, GetText.tr("Folder"), () -> importPaths(FilePicker.open(getWindow(), true)));
        addItem(menu, GetText.tr("Links Or Players"), this::askForLinks);
        addItem(menu, GetText.tr("Players You Met"), this::chooseSeen);
        SkinImport.getOtherLaunchers().forEach((name, path) -> addItem(menu, name,
            () -> importPaths(java.util.Collections.singletonList(path))));
        menu.addSeparator();
        addItem(menu, GetText.tr("Paint A New One"), this::paintNew);
        DropDownButton add = new DropDownButton(GetText.tr("Add Skins"), menu);
        add.setIcon(LineIcon.PLUS.at(12));

        JButton reload = new JButton(GetText.tr("Update Worn Skins"));
        reload.setToolTipText(GetText.tr("Gets the newest skins of all your accounts."));
        reload.setEnabled(!AccountManager.getAccounts().isEmpty());
        reload.addActionListener(e -> {
            AccountManager.getAccounts().forEach(MicrosoftAccount::updateSkin);
            wornId = findWornId();
            // they may be new in the library
            showSkins(list.getSelectedValuesList());
        });

        search = new JTextField(16);
        search.putClientProperty("JTextField.placeholderText", GetText.tr("Name, author or tag"));
        search.putClientProperty("JTextField.showClearButton", true);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                showSkins(list.getSelectedValuesList());
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                insertUpdate(e);
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                insertUpdate(e);
            }
        });

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        left.add(add);
        left.add(javax.swing.Box.createHorizontalStrut(8));
        left.add(reload);
        JPanel row = new JPanel(new BorderLayout());
        row.add(left, BorderLayout.WEST);
        row.add(search, BorderLayout.EAST);
        return row;
    }

    private static void addItem(JPopupMenu menu, String text, Runnable onClick) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(e -> onClick.run());
        menu.add(item);
    }

    private JPanel createList() {
        list = new JList<Skin>(shownSkins) {
            @Override
            public String getToolTipText(MouseEvent e) {
                int index = locationToIndex(e.getPoint());
                if (index == -1 || !getCellBounds(index, index).contains(e.getPoint())) {
                    return null;
                }
                Skin skin = getModel().getElementAt(index);
                return skin.name + (skin.notes == null ? "" : ": " + skin.notes);
            }
        };
        list.setName("skinsList");
        list.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        list.setVisibleRowCount(0);
        list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        list.setFixedCellWidth(TILE_WIDTH);
        list.setFixedCellHeight(PICTURE_HEIGHT + 56);
        list.setCellRenderer(new Tile());
        list.setOpaque(false);
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelected();
            }
        });
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && list.getSelectedValuesList().size() == 1) {
                    editSelected();
                }
            }
        });
        list.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_DELETE && !list.isSelectionEmpty()) {
                    deleteSelected();
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(24);
        empty = new JLabel("", SwingConstants.CENTER);
        empty.setForeground(UIManager.getColor("Label.disabledForeground"));
        cards = new JPanel(new CardLayout());
        cards.add(scrollPane, "list");
        cards.add(empty, "empty");
        return cards;
    }

    /**
     * What can be done with the chosen skins, right below them. There are no buttons without a chosen one.
     */
    private JPanel createButtons() {
        wear = new PrimaryButton("");
        MicrosoftAccount account = getAccount();
        wear.setText(account == null || AccountManager.getAccounts().size() < 2 ? GetText.tr("Wear")
            : GetText.tr("Wear As {0}", account.minecraftUsername));
        wear.addActionListener(e -> wearSelected());
        edit = new JButton(GetText.tr("Edit"));
        edit.addActionListener(e -> editSelected());
        duplicate = new JButton(GetText.tr("Duplicate"));
        duplicate.setToolTipText(GetText.tr("Opens a copy to paint on. The skin itself stays as it is."));
        duplicate.addActionListener(e -> duplicateSelected());
        share = new JButton(GetText.tr("Share"));
        share.setToolTipText(GetText.tr("Makes one file with the chosen skins and what you know about them."));
        share.addActionListener(e -> shareSelected());
        savePicture = new JButton(GetText.tr("Save As PNG"));
        savePicture.setToolTipText(GetText.tr("The skin alone, for other programs."));
        savePicture.addActionListener(e -> saveSelectedPicture());
        delete = new JButton(GetText.tr("Delete"));
        delete.addActionListener(e -> deleteSelected());

        JPanel first = new JPanel(new GridLayout(1, 0, 6, 0));
        first.add(wear);
        first.add(edit);
        first.add(duplicate);
        JPanel second = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        second.add(share, gbc);
        gbc.insets = new Insets(0, 6, 0, 0);
        second.add(savePicture, gbc);
        second.add(delete, gbc);
        buttons = new JPanel(new BorderLayout(0, 6));
        buttons.add(first, BorderLayout.NORTH);
        buttons.add(second, BorderLayout.SOUTH);
        for (JPanel part : new JPanel[] {first, second, buttons}) {
            part.setOpaque(false);
        }
        return buttons;
    }

    /**
     * @param selected the skins to select, or null for the first one
     */
    private void showSkins(Collection<Skin> selected) {
        String text = search.getText().trim().toLowerCase(Locale.ROOT);
        List<Skin> skins = library.getSkins();
        shownSkins.clear();
        skins.stream().filter(skin -> Stream.concat(Stream.of(skin.name, skin.author), skin.tags.stream())
            .anyMatch(s -> s != null && s.toLowerCase(Locale.ROOT).contains(text))).forEach(shownSkins::addElement);

        if (selected != null) {
            for (Skin skin : selected) {
                int index = shownSkins.indexOf(skin);
                if (index != -1) {
                    list.addSelectionInterval(index, index);
                    list.ensureIndexIsVisible(index);
                }
            }
        }
        empty.setText(skins.isEmpty() ? "<html><center>" + GetText.tr("No skins yet.<br>Add some with the button above, or drop files and links here.") + "</center></html>"
            : GetText.tr("No skin is called that."));
        ((CardLayout) cards.getLayout()).show(cards, shownSkins.isEmpty() ? "empty" : "list");
        showSelected();
    }

    /**
     * Without a chosen skin, the player shows what the account wears
     */
    private void showSelected() {
        List<Skin> selected = list.getSelectedValuesList();
        MicrosoftAccount account = getAccount();
        boolean canWear = account != null && MicrosoftAuthAPI.canSignIn();
        wear.setEnabled(selected.size() == 1 && canWear);
        wear.setToolTipText(canWear ? null : GetText.tr("Sign in on the Accounts page first."));
        edit.setEnabled(selected.size() == 1);
        duplicate.setEnabled(selected.size() == 1);
        savePicture.setEnabled(selected.size() == 1);
        buttons.setVisible(!selected.isEmpty());

        if (selected.isEmpty()) {
            Path worn = getWornFile();
            title.setText(account == null ? "Steve" : account.minecraftUsername);
            subtitle.setText(account == null ? " " : GetText.tr("Worn now"));
            try {
                BufferedImage image = worn != null ? SkinImage.read(Files.readAllBytes(worn))
                    : getDefaultSkin();
                view.setSkin(image, SkinImage.isSlim(image));
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't show the skin of the account", e);
            }
            return;
        }

        Skin skin = selected.get(0);
        title.setText(selected.size() == 1 ? skin.name : GetText.tr("{0} skins", selected.size()));
        String about = Stream.concat(Stream.of(skin.id.equals(wornId) ? GetText.tr("Worn now") : "",
                skin.author == null ? "" : GetText.tr("by {0}", skin.author)), skin.tags.stream())
            .filter(s -> !s.isEmpty()).collect(Collectors.joining(", "));
        subtitle.setText(selected.size() > 1 || about.isEmpty() ? " " : about);
        try {
            view.setSkin(library.getImage(skin), skin.slim);
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't read the skin " + skin.name, e);
        }
    }

    private static BufferedImage getDefaultSkin() throws IOException {
        return SkinImage.copy(ImageIO.read(SkinsTab.class.getResource("/assets/image/skins/default.png")));
    }

    private void importPaths(List<Path> paths) {
        if (!paths.isEmpty()) {
            importSkins(skins -> paths.forEach(skins::addPath));
        }
    }

    private void askForLinks() {
        JTextArea links = new JTextArea(6, 46);
        links.setLineWrap(true);
        JPanel question = new JPanel(new BorderLayout(0, 8));
        question.add(new JLabel("<html>" + GetText.tr(
            "One link or player name in each line.<br>For skins from Essential: right-click the skin in its wardrobe and choose Copy Link.")
            + "</html>"), BorderLayout.NORTH);
        question.add(new JScrollPane(links), BorderLayout.CENTER);
        int answer = DialogManager.okCancelDialog().setParent(getWindow()).setTitle(GetText.tr("Links Or Players"))
            .setContent(question).show();
        if (answer == DialogManager.OK_OPTION && !links.getText().trim().isEmpty()) {
            importSkins(skins -> skins.addLinks(links.getText()));
        }
    }

    private void chooseSeen() {
        ProgressDialog<List<SeenSkins.Seen>> progress = new ProgressDialog<>(GetText.tr("Players You Met"), 0,
            GetText.tr("Looking for skins"), getWindow());
        progress.addThread(new Thread(() -> {
            progress.setReturnValue(SeenSkins.find());
            progress.close();
        }));
        progress.start();

        List<SeenSkins.Seen> seen = progress.getReturnValue();
        if (seen == null) {
            return;
        }
        if (seen.isEmpty()) {
            DialogManager.okDialog().setParent(getWindow()).setTitle(GetText.tr("Players You Met"))
                .setContent(GetText.tr("Minecraft hasn't kept any skins yet. Play on a server with others first."))
                .setType(DialogManager.INFO).show();
            return;
        }
        List<SeenSkins.Seen> chosen = new SeenSkinsDialog(getWindow(), seen).choose();
        if (!chosen.isEmpty()) {
            SimpleDateFormat format = new SimpleDateFormat(App.settings.dateFormat);
            importSkins(skins -> chosen.forEach(skin -> skins.addSeen(skin.file,
                GetText.tr("Seen on {0}", format.format(new Date(skin.time))))));
        }
    }

    private void importSkins(Consumer<SkinImport> start) {
        ProgressDialog<SkinImport> progress = new ProgressDialog<>(GetText.tr("Add Skins"), 0,
            GetText.tr("Looking for skins"), getWindow());
        progress.addThread(new Thread(() -> {
            SkinImport skins = new SkinImport(library);
            start.accept(skins);
            progress.setReturnValue(skins);
            progress.close();
        }));
        progress.start();

        SkinImport skins = progress.getReturnValue();
        if (skins == null) {
            showSkins(null);
            return;
        }
        for (String link : skins.getBrowserLinks()) {
            waitForDownload(skins, link);
        }
        search.setText("");
        list.clearSelection();
        showSkins(skins.getAdded());
        if (!skins.getProblems().isEmpty()) {
            DialogManager.okDialog().setParent(getWindow()).setTitle(GetText.tr("Add Skins"))
                .setContent(skins.getProblems().stream().limit(10).collect(Collectors.joining("\n")))
                .setType(DialogManager.WARNING).show();
        }
    }

    /**
     * For pages that only let browsers in: the user downloads the skin there, and it is taken from the download folder.
     * Closing the window stops waiting.
     */
    private void waitForDownload(SkinImport skins, String link) {
        Path folder = FileSystem.getUserDownloadsPath();
        Instant since = Instant.now();
        int before = skins.getAdded().size();
        ProgressDialog<Void> progress = new ProgressDialog<>(GetText.tr("Waiting For Your Download"), 0,
            GetText.tr("Download the skin in your browser. It is added once it is in {0}", folder), getWindow());
        progress.setSize(620, 100);
        progress.setLocationRelativeTo(getWindow());
        progress.addThread(new Thread(() -> {
            while (!progress.wasClosed && skins.getAdded().size() == before) {
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException e) {
                    return;
                }
                skins.addDownloads(folder, since);
            }
            progress.close();
        }));
        OS.openWebBrowser(link);
        progress.start();
    }

    private void paintNew() {
        try {
            openEditor(new Skin(GetText.tr("My Skin"), false), getDefaultSkin(), false);
        } catch (IOException e) {
            LogManager.logStackTrace(e);
        }
    }

    private void editSelected() {
        Skin skin = list.getSelectedValue();
        try {
            openEditor(skin, library.getImage(skin), false);
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't open the skin " + skin.name, e);
        }
    }

    /**
     * Opens a copy in the editor. It's only saved once something was painted, because the library never has the same skin
     * twice.
     */
    private void duplicateSelected() {
        Skin skin = list.getSelectedValue();
        Skin copy = Gsons.DEFAULT.fromJson(Gsons.DEFAULT.toJson(skin), Skin.class);
        copy.id = null;
        copy.added = null;
        copy.name = GetText.tr("{0} Copy", skin.name);
        try {
            openEditor(copy, library.getImage(skin), true);
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't open the skin " + skin.name, e);
        }
    }

    private void openEditor(Skin skin, BufferedImage image, boolean isCopy) {
        Skin saved = new SkinEditor(getWindow(), library, skin, image, isCopy).edit();
        if (saved != null) {
            list.clearSelection();
            showSkins(java.util.Collections.singletonList(saved));
        }
    }

    private void wearSelected() {
        Skin skin = list.getSelectedValue();
        MicrosoftAccount account = getAccount();
        if (change(() -> Wardrobe.wearSkin(account, library, skin))) {
            account.updateSkin();
            wornId = findWornId();
            // the one from before may be new in the library
            showSkins(java.util.Collections.singletonList(skin));
        }
    }

    private void wearCape() {
        Object chosen = ((ComboItem<Object>) cape.getSelectedItem()).getValue();
        MicrosoftAccount account = getAccount();
        change(() -> Wardrobe.wearCape(account, chosen == null ? null : ((Cape) chosen).id));
    }

    /**
     * @param change asks Minecraft's server and says if it worked
     */
    private boolean change(java.util.function.BooleanSupplier change) {
        ProgressDialog<Boolean> progress = new ProgressDialog<>(GetText.tr("Changing Your Look"), 0,
            GetText.tr("Asking Minecraft's server"), getWindow());
        progress.addThread(new Thread(() -> {
            progress.setReturnValue(change.getAsBoolean());
            progress.close();
        }));
        progress.start();
        boolean isDone = Boolean.TRUE.equals(progress.getReturnValue());
        if (!isDone && !progress.wasClosed) {
            DialogManager.okDialog().setParent(getWindow()).setTitle(GetText.tr("Nothing Changed"))
                .setContent(GetText.tr("Minecraft's server didn't accept it. Try again in a minute, or sign in again on the Accounts page."))
                .setType(DialogManager.ERROR).show();
        }
        return isDone;
    }

    private void shareSelected() {
        List<Skin> skins = list.getSelectedValuesList();
        Map<SkinFile.Detail, String> names = new EnumMap<>(SkinFile.Detail.class);
        names.put(SkinFile.Detail.NAME, GetText.tr("Name"));
        names.put(SkinFile.Detail.AUTHOR, GetText.tr("Author"));
        names.put(SkinFile.Detail.TAGS, GetText.tr("Tags"));
        names.put(SkinFile.Detail.NOTES, GetText.tr("Notes"));
        names.put(SkinFile.Detail.SOURCE, GetText.tr("Link it came from"));
        names.put(SkinFile.Detail.ADDED, GetText.tr("Day you added it"));

        Set<SkinFile.Detail> details = EnumSet.of(SkinFile.Detail.NAME, SkinFile.Detail.AUTHOR, SkinFile.Detail.TAGS);
        JPanel question = new JPanel();
        question.setLayout(new javax.swing.BoxLayout(question, javax.swing.BoxLayout.PAGE_AXIS));
        question.add(new JLabel(skins.size() == 1 ? GetText.tr("What may others see besides the skin?")
            : GetText.tr("What may others see besides the {0} skins?", skins.size())));
        question.add(javax.swing.Box.createVerticalStrut(8));
        names.forEach((detail, name) -> {
            JCheckBox box = new JCheckBox(name, details.contains(detail));
            box.addActionListener(e -> {
                if (box.isSelected()) {
                    details.add(detail);
                } else {
                    details.remove(detail);
                }
            });
            question.add(box);
        });
        if (DialogManager.okCancelDialog().setParent(getWindow()).setTitle(GetText.tr("Share Skins"))
            .setContent(question).show() != DialogManager.OK_OPTION) {
            return;
        }

        String name = skins.size() == 1 && details.contains(SkinFile.Detail.NAME)
            ? SkinFile.toFileName(skins.get(0).name) : GetText.tr("Skins");
        save(name, SkinFile.EXTENSION, out -> SkinFile.write(library, skins, details, out));
    }

    private void saveSelectedPicture() {
        Skin skin = list.getSelectedValue();
        save(SkinFile.toFileName(skin.name), ".png", out -> Files.copy(library.getFile(skin), out));
    }

    /**
     * Writes a file or fails
     */
    private interface Writer {
        void write(OutputStream out) throws IOException;
    }

    /**
     * Under another name first, so that a failure doesn't leave half a file or destroy the old one
     */
    private void save(String name, String extension, Writer writer) {
        Path file = FilePicker.save(getWindow(), name, extension);
        if (file == null) {
            return;
        }
        Path temp = file.resolveSibling(file.getFileName() + ".part");
        try {
            try (OutputStream out = Files.newOutputStream(temp)) {
                writer.write(out);
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            OS.openFileExplorer(file, true);
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't save " + file, e);
            DialogManager.okDialog().setParent(getWindow()).setTitle(GetText.tr("File Not Saved"))
                .setContent(GetText.tr("The file couldn't be saved there. Try another folder."))
                .setType(DialogManager.ERROR).show();
        }
    }

    private void deleteSelected() {
        List<Skin> skins = list.getSelectedValuesList();
        int answer = DialogManager.yesNoDialog().setParent(getWindow()).setTitle(GetText.tr("Delete"))
            .setContent(skins.size() == 1 ? GetText.tr("Delete {0} from your skins?", skins.get(0).name)
                : GetText.tr("Delete {0} skins?", skins.size()))
            .setType(DialogManager.WARNING).show();
        if (answer != DialogManager.YES_OPTION) {
            return;
        }
        try {
            library.remove(skins);
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't delete the skins", e);
        }
        showSkins(null);
    }

    /**
     * The capes of the account come from Minecraft, so they are only in the list once its server answered
     */
    private void loadOwnCapes() {
        MicrosoftAccount account = getAccount();
        if (account == null || !MicrosoftAuthAPI.canSignIn()) {
            return;
        }
        inBackground(() -> {
            Profile profile = Wardrobe.getProfile(account);
            SwingUtilities.invokeLater(() -> {
                if (cape != null && profile != null && profile.capes != null) {
                    int index = 1;
                    for (Cape own : profile.capes) {
                        cape.insertItemAt(new ComboItem<>(own, GetText.tr("Yours: {0}", own.alias)), index++);
                    }
                }
            });
        });
    }

    /**
     * Asks the chosen provider, and nobody before one is chosen
     *
     * @param turn to show the back, where the cape is
     */
    private void showCape(boolean turn) {
        Object chosen = ((ComboItem<Object>) cape.getSelectedItem()).getValue();
        int request = ++capeRequest;
        String name = player.getText().trim();
        setCapeInfo("");
        showPlayerField();
        wearCape.setEnabled(chosen == null || chosen instanceof Cape);
        if (chosen == null) {
            view.setCape(null);
            return;
        }
        if (chosen instanceof PlayerTextures.CapeProvider && !name.matches("[A-Za-z0-9_]{2,16}")) {
            view.setCape(null);
            setCapeInfo(GetText.tr("Write a player's name first."));
            player.requestFocusInWindow();
            return;
        }

        setCapeInfo(GetText.tr("Loading"));
        inBackground(() -> {
            BufferedImage image = null;
            String info = "";
            try {
                if (chosen instanceof Cape) {
                    PlayerTextures own = new PlayerTextures();
                    own.capeUrl = ((Cape) chosen).url;
                    image = own.getCape(PlayerTextures.CapeProvider.MINECRAFT);
                } else {
                    image = PlayerTextures.ofPlayer(name).getCape((PlayerTextures.CapeProvider) chosen);
                    info = image == null ? GetText.tr("{0} has no cape there.", name) : "";
                }
            } catch (IOException e) {
                LogManager.debug("No cape: " + e.getMessage());
                info = GetText.tr("The cape couldn't be loaded.");
            }
            BufferedImage loaded = image;
            String text = info;
            SwingUtilities.invokeLater(() -> {
                if (request == capeRequest && view != null) {
                    view.setCape(loaded);
                    setCapeInfo(text);
                    if (loaded != null && turn) {
                        view.showBack();
                    }
                }
            });
        });
    }

    /**
     * Something that needs the internet
     */
    private interface Task {
        void run() throws IOException;
    }

    private static void inBackground(Task task) {
        Thread thread = new Thread(() -> {
            try {
                task.run();
            } catch (IOException e) {
                LogManager.logStackTrace("Couldn't load what the player wears", e);
            }
        }, "skins");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public String getTitle() {
        return GetText.tr("Skins");
    }

    @Override
    public String getAnalyticsScreenViewName() {
        return "Skins";
    }

    @Override
    protected void createViewModel() {
        // the library is all there is
    }

    @Override
    protected void onDestroy() {
        removeAll();
        drawer.shutdownNow();
        drawing.clear();
        chosenAccount = null;
        capeRequest++;
        view = null;
        cape = null;
    }

    private BufferedImage getPicture(Skin skin) {
        String key = skin.id + skin.slim;
        BufferedImage picture = pictures.get(key);
        if (picture == null && drawing.add(key)) {
            drawer.execute(() -> {
                BufferedImage drawn;
                try {
                    // twice as big, for smooth edges and sharp screens
                    drawn = SkinModel.drawPreview(library.getImage(skin), skin.slim, PICTURE_WIDTH * 2,
                        PICTURE_HEIGHT * 2);
                } catch (IOException e) {
                    LogManager.logStackTrace("Couldn't read the skin " + skin.name, e);
                    return;
                }
                SwingUtilities.invokeLater(() -> {
                    pictures.put(key, drawn);
                    drawing.remove(key);
                    list.repaint();
                });
            });
        }
        return picture;
    }

    /**
     * One skin in the list
     */
    private class Tile extends JLabel implements ListCellRenderer<Skin> {
        private Skin skin;
        private boolean isChosen;

        Tile() {
            super("", SwingConstants.CENTER);
            setHorizontalTextPosition(SwingConstants.CENTER);
            setVerticalTextPosition(SwingConstants.BOTTOM);
            // at the right and below is the gap to the next one
            setBorder(BorderFactory.createEmptyBorder(10, 8, 10 + GAP, 8 + GAP));
            setIconTextGap(8);
            setIcon(new Icon() {
                @Override
                public void paintIcon(Component c, Graphics g, int x, int y) {
                    BufferedImage picture = getPicture(skin);
                    if (picture != null) {
                        ((Graphics2D) g).setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                        g.drawImage(picture, x, y, PICTURE_WIDTH, PICTURE_HEIGHT, null);
                    }
                }

                @Override
                public int getIconWidth() {
                    return PICTURE_WIDTH;
                }

                @Override
                public int getIconHeight() {
                    return PICTURE_HEIGHT;
                }
            });
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Skin> list, Skin skin, int index,
            boolean isSelected, boolean hasFocus) {
            this.skin = skin;
            isChosen = isSelected;
            setText(skin.name);
            setFont(list.getFont());
            setBackground(isSelected ? list.getSelectionBackground() : UIManager.getColor("Card.background"));
            setForeground(isSelected ? list.getSelectionForeground() : list.getForeground());
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth() - GAP, getHeight() - GAP);
            if (isChosen) {
                // the background alone can't be seen any more once something else has the focus
                g.setColor(UIManager.getColor("Button.primary.background"));
                g.drawRect(0, 0, getWidth() - GAP - 1, getHeight() - GAP - 1);
                g.drawRect(1, 1, getWidth() - GAP - 3, getHeight() - GAP - 3);
            }
            super.paintComponent(g);
        }
    }

    /**
     * Files, folders and links can be dropped anywhere on the page
     */
    private class Drop extends TransferHandler {
        @Override
        public boolean canImport(TransferSupport support) {
            return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
                || support.isDataFlavorSupported(DataFlavor.stringFlavor);
        }

        @Override
        public boolean importData(TransferSupport support) {
            try {
                if (support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                    List<File> files = (List<File>) support.getTransferable()
                        .getTransferData(DataFlavor.javaFileListFlavor);
                    List<Path> paths = files.stream().map(File::toPath).collect(Collectors.toList());
                    // after the drop is done, or the other program would wait for our windows
                    SwingUtilities.invokeLater(() -> importPaths(paths));
                } else {
                    String text = (String) support.getTransferable().getTransferData(DataFlavor.stringFlavor);
                    SwingUtilities.invokeLater(() -> importSkins(skins -> skins.addLinks(text)));
                }
                return true;
            } catch (IOException | UnsupportedFlavorException e) {
                LogManager.logStackTrace("Couldn't take what was dropped", e);
                return false;
            }
        }
    }
}
