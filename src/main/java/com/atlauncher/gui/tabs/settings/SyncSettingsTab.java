/*
 * Kobyte Launcher, a fork of ATLauncher - https://github.com/Master3307/KobyteLauncher
 * Copyright (C) 2026 Kobyte Launcher contributors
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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.FileSystem;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.Constants;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.gui.components.Page;
import com.atlauncher.gui.components.SectionHeader;
import com.atlauncher.gui.components.SyncProfileButton;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.gui.panels.HierarchyPanel;
import com.atlauncher.gui.tabs.Tab;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.managers.SyncManager;
import com.atlauncher.sync.BrowserSignIn;
import com.atlauncher.sync.PackItem;
import com.atlauncher.sync.SyncApi;
import com.atlauncher.sync.SyncItem;
import com.atlauncher.sync.SyncProgress;
import com.atlauncher.sync.SyncRun;
import com.atlauncher.utils.ImportPackUtils;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Utils;

/**
 * Everything about sync. It works right away and doesn't need the save button.
 */
public class SyncSettingsTab extends HierarchyPanel implements Tab {
    /**
     * The server counts like disks are sold, not in steps of 1024.
     */
    private static final long GB = 1_000_000_000;

    /**
     * An entry of a list: what the user reads and what it stands for.
     */
    private static final class Entry<T> {
        final String text;
        final T value;

        Entry(String text, T value) {
            this.text = text;
            this.value = value;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    /**
     * Everything the page shows once the server has answered.
     */
    private static final class Overview {
        SyncApi.Account account;
        SyncManager.Profile profile;
        Map<String, SyncRun.Remote> remotes;
    }

    public SyncSettingsTab() {
        setLayout(new BorderLayout());
    }

    @Override
    protected void createViewModel() {
    }

    @Override
    protected void onShow() {
        if (SyncManager.isConnected()) {
            showMessage(GetText.tr("Loading..."));
            load();
        } else {
            showStart();
        }
    }

    @Override
    protected void onDestroy() {
        removeAll();
    }

    @Override
    public String getTitle() {
        return GetText.tr("Sync");
    }

    @Override
    public String getAnalyticsScreenViewName() {
        return "Sync";
    }

    /**
     * The page while sync is off: what it is and the ways to connect.
     */
    private void showStart() {
        Page page = createPage();
        page.add(createText(GetText.tr(
            "Sync keeps your settings, pack lists and skins the same on all your computers, and your worlds, configs and screenshots if you want. It is optional and free up to 3 GB.<br/><br/>You need a name and a password for it, but no email address. Your Minecraft account and sign-in are never synced.<br/><br/>The files are on our own server. They aren't end-to-end encrypted, so whoever runs the server could read them. You can delete everything at any time.")));
        page.add(createButtons(createButton(GetText.tr("Sign In With The Browser"), this::signInWithBrowser)));
        page.add(createText(GetText.tr(
            "This is the easiest way. If you are signed in on the website, you only have to allow it. If not, you can sign in or create an account there.")));
        page.add(createButtons(
            createButton(GetText.tr("Create An Account"), () -> signIn(true)),
            createButton(GetText.tr("Sign In"), () -> signIn(false)),
            createButton(GetText.tr("Use A Code From Another Computer"), this::useCode),
            createButton(GetText.tr("I Forgot My Password"), this::recover)));
        showPage(page);
    }

    /**
     * The page while sync is on.
     */
    private void showOverview(Overview overview) {
        Page page = createPage();

        JPanel profile = createRow();
        profile.add(new JLabel(SyncProfileButton.createIcon(overview.profile, 48)));
        profile.add(new JLabel(overview.profile.name));
        profile.add(createButton(GetText.tr("Name, Password And Picture"),
            () -> OS.openWebBrowser(Constants.getSyncWebsite())));
        page.add(profile);

        page.add(createHeader(GetText.tr("What to sync")));
        JPanel kinds = createRow();
        for (String kind : new String[] { "settings", "packs", "skins", "worlds", "configs", "screenshots" }) {
            JCheckBox box = new JCheckBox(getKindName(kind), SyncManager.getState().kinds.contains(kind));
            box.addActionListener(e -> {
                if (box.isSelected()) {
                    SyncManager.getState().kinds.add(kind);
                } else {
                    SyncManager.getState().kinds.remove(kind);
                }
                saveState();
            });
            kinds.add(box);
        }
        page.add(kinds);

        long lastSync = SyncManager.getState().lastSync;
        JPanel now = createButtons(createButton(GetText.tr("Sync Now"), this::syncNow));
        now.add(new JLabel(lastSync == 0 ? GetText.tr("Not synced yet")
            // #. {0} is a date and time
            : GetText.tr("Last sync: {0}", formatDate(lastSync))));
        page.add(now);

        page.add(createHeader(GetText.tr("On the server")));
        JProgressBar space = new JProgressBar(0, 1000);
        space.setValue(overview.account.quota == 0 ? 0
            : (int) (overview.account.used * 1000 / overview.account.quota));
        space.setStringPainted(true);
        // #. {0} is the used and {1} the available space, like "1.2 of 3 GB used"
        space.setString(overview.account.quota == 0
            // #. {0} is the used space, like "1.2 GB used, no limit"
            ? GetText.tr("{0} used, no limit", formatSize(overview.account.used))
            : GetText.tr("{0} of {1} used", formatSize(overview.account.used), formatSize(overview.account.quota)));
        space.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        space.setAlignmentX(Component.LEFT_ALIGNMENT);
        page.add(space);
        page.add(Box.createVerticalStrut(UIConstants.SPACING_LARGE));

        JList<Entry<SyncRun.Remote>> files = createList();
        for (SyncRun.Remote remote : overview.remotes.values()) {
            List<String> names = SyncItem.decode(remote.key);
            String name = names.size() == 1 ? getKindName(names.get(0))
                : getKindName(names.get(0)) + ": " + String.join(" / ", names.subList(1, names.size()));
            ((DefaultListModel<Entry<SyncRun.Remote>>) files.getModel()).addElement(new Entry<>(
                name + "  (" + formatSize(remote.size) + (SyncManager.isHere(remote.key) ? ")"
                    : ", " + GetText.tr("not on this computer") + ")"),
                remote));
        }
        page.add(createScrollPane(files, 150));

        JButton get = createButton(GetText.tr("Get"), () -> get(files.getSelectedValue().value));
        JButton delete = createButton(GetText.tr("Delete From Server"),
            () -> delete(files.getSelectedValue().value));
        get.setEnabled(false);
        delete.setEnabled(false);
        files.addListSelectionListener(e -> {
            // what is here would only be uploaded again
            boolean selected = files.getSelectedValue() != null
                && !SyncManager.isHere(files.getSelectedValue().value.key);
            get.setEnabled(selected);
            delete.setEnabled(selected);
        });
        page.add(createButtons(get, delete));

        page.add(createHeader(GetText.tr("Connected computers")));
        JList<Entry<SyncApi.Device>> devices = createList();
        for (SyncApi.Device device : overview.account.devices) {
            ((DefaultListModel<Entry<SyncApi.Device>>) devices.getModel()).addElement(new Entry<>(
                device.name + "  (" + (device.current ? GetText.tr("this computer")
                    // #. {0} is a date and time
                    : GetText.tr("last used: {0}", formatDate(device.seen))) + ")",
                device));
        }
        page.add(createScrollPane(devices, 80));

        JButton remove = createButton(GetText.tr("Remove"), () -> removeDevice(devices.getSelectedValue().value));
        remove.setEnabled(false);
        devices.addListSelectionListener(e -> remove
            .setEnabled(devices.getSelectedValue() != null && !devices.getSelectedValue().value.current));
        page.add(createButtons(remove, createButton(GetText.tr("Connect Another Computer"), this::showLinkCode)));

        page.add(createHeader(GetText.tr("Turn off")));
        String current = overview.account.devices.stream().filter(d -> d.current).map(d -> d.id).findFirst()
            .orElse("");
        page.add(createButtons(createButton(GetText.tr("Disconnect This Computer"), () -> disconnect(current)),
            createButton(GetText.tr("Delete Everything"), this::deleteEverything)));

        showPage(page);
    }

    private void load() {
        // without a dialog, because the page opens this way
        new Thread(() -> {
            try {
                Overview overview = new Overview();
                overview.account = SyncManager.loadAccount();
                overview.profile = SyncManager.getProfile().blockingFirst().get();
                overview.remotes = SyncManager.getRemotes();
                invokeLater(() -> showOverview(overview));
            } catch (Exception e) {
                invokeLater(() -> showProblem(e));
            }
        }, "sync-overview").start();
    }

    /**
     * The page when the server can't be reached. If it signed this computer out, sync is turned off here too.
     */
    private void showProblem(Exception e) {
        if (e instanceof SyncApi.SyncException && ((SyncApi.SyncException) e).isSignedOut()) {
            forget();
            return;
        }

        LogManager.logStackTrace("Failed to load the synced files", e, false);
        Page page = createPage();
        page.add(createText(getMessage(e)));
        page.add(createButtons(createButton(GetText.tr("Try Again"), this::reload),
            createButton(GetText.tr("Disconnect This Computer"), () -> disconnect(null))));
        showPage(page);
    }

    private void reload() {
        showMessage(GetText.tr("Loading..."));
        load();
    }

    private void signInWithBrowser() {
        String computer = System.getProperty("os.name");
        // its thread is interrupted when the user closes the dialog
        work(GetText.tr("Waiting for your browser"), () -> {
            try (BrowserSignIn browser = new BrowserSignIn()) {
                OS.openWebBrowser(browser.getAddress(computer));
                SyncApi.Connection connection = browser.await(computer);
                if (connection != null) {
                    SyncManager.connect(connection);
                }
                return connection;
            }
        }, connection -> reload());
    }

    /**
     * @param isNew if an account is made first
     */
    private void signIn(boolean isNew) {
        JTextField name = new JTextField(20);
        JPasswordField password = new JPasswordField(20);
        JPasswordField repeated = new JPasswordField(20);
        JTextField computer = createComputerField();

        if (isNew ? askFor(GetText.tr("Create An Account"), GetText.tr("Name"), name, GetText.tr("Password"), password,
            GetText.tr("Password again"), repeated, GetText.tr("Name of this computer"), computer)
            : askFor(GetText.tr("Sign In"), GetText.tr("Name"), name, GetText.tr("Password"), password,
                GetText.tr("Name of this computer"), computer)) {
            if (isNew && !isSame(password, repeated)) {
                return;
            }
            String secret = new String(password.getPassword());
            connect(() -> isNew ? SyncApi.createAccount(name.getText().trim(), secret, computer.getText())
                : SyncApi.signIn(name.getText().trim(), secret, computer.getText()));
        }
    }

    private void recover() {
        JTextField key = new JTextField(30);
        JPasswordField password = new JPasswordField(20);
        JPasswordField repeated = new JPasswordField(20);
        JTextField computer = createComputerField();

        if (askFor(GetText.tr("I Forgot My Password"), GetText.tr("Recovery key"), key, GetText.tr("New password"),
            password, GetText.tr("Password again"), repeated, GetText.tr("Name of this computer"), computer)
            && isSame(password, repeated)) {
            connect(() -> SyncApi.recover(key.getText().trim(), new String(password.getPassword()),
                computer.getText()));
        }
    }

    private void useCode() {
        JTextField code = new JTextField(12);
        JTextField computer = createComputerField();

        if (askFor(GetText.tr("Use A Code From Another Computer"), GetText.tr("Code from the other computer"), code,
            GetText.tr("Name of this computer"), computer)) {
            connect(() -> SyncApi.useLinkCode(code.getText().trim(), computer.getText()));
        }
    }

    /**
     * Gets the key from the server and turns sync on. Shows the recovery key if there is a new one.
     */
    private void connect(Callable<SyncApi.Connection> connector) {
        work(GetText.tr("Connecting"), () -> {
            SyncApi.Connection connection = connector.call();
            SyncManager.connect(connection);
            return connection;
        }, connection -> {
            if (connection.recoveryKey != null) {
                showCode(GetText.tr("Your recovery key"), GetText.tr(
                    "Write this key down or save it in your password manager. It is only shown now.<br/><br/>With it you can set a new password if you forget yours. Without it nobody can help you, we can't either."),
                    connection.recoveryKey);
            }
            reload();
        });
    }

    private static JTextField createComputerField() {
        return new JTextField(System.getProperty("os.name"), 20);
    }

    /**
     * Tells the user if they mistyped the new password.
     */
    private static boolean isSame(JPasswordField password, JPasswordField repeated) {
        if (Arrays.equals(password.getPassword(), repeated.getPassword())) {
            return true;
        }
        showError(GetText.tr("The two passwords are not the same."));
        return false;
    }

    /**
     * @param labelsAndFields a label and its field, then the next label and field
     */
    private static boolean askFor(String title, Object... labelsAndFields) {
        JPanel form = new JPanel(new GridLayout(0, 2, UIConstants.SPACING_LARGE, UIConstants.SPACING_LARGE));
        for (int i = 0; i < labelsAndFields.length; i += 2) {
            JLabel label = new JLabel(labelsAndFields[i] + ":");
            label.setLabelFor((Component) labelsAndFields[i + 1]);
            form.add(label);
            form.add((Component) labelsAndFields[i + 1]);
        }

        return DialogManager.okCancelDialog().setTitle(title).setContent(form).show() == DialogManager.OK_OPTION;
    }

    /**
     * Syncs while a dialog is shown, then tells what was copied and what wasn't.
     */
    private void syncNow() {
        if (App.launcher.minecraftLaunched) {
            showError(GetText.tr("Please close Minecraft first, because it is still changing its files."));
            return;
        }

        SyncProgress progress = new SyncProgress();
        work(GetText.tr("Syncing"), progress, () -> SyncManager.sync(progress), run -> {
            String text = GetText.tr("Uploaded: {0}, downloaded: {1}", run.uploaded, run.downloaded);
            if (progress.isCancelled()) {
                text = GetText.tr("Stopped. The next sync goes on from here.") + "<br/><br/>" + text;
            }
            if (!run.conflicts.isEmpty()) {
                text += "<br/><br/>" + GetText.tr("Changed on two computers, so both are kept:") + "<br/>"
                    + describe(run.conflicts);
            }
            if (!run.failed.isEmpty()) {
                text += "<br/><br/>" + GetText.tr("Not synced, the console says why:") + "<br/>"
                    + describe(run.failed);
            }
            if (run.downloaded != 0 && SyncManager.getState().kinds.contains("settings")) {
                text += "<br/><br/>" + GetText.tr("Some settings only change after a restart.");
            }
            DialogManager.okDialog().setTitle(GetText.tr("Sync")).setType(DialogManager.INFO)
                .setContent(createHtml(text, 80, true)).show();
            reload();
        });
    }

    /**
     * The names of the first ten items, one in each line.
     */
    private static String describe(List<String> keys) {
        List<String> names = new ArrayList<>();
        for (String key : keys.subList(0, Math.min(10, keys.size()))) {
            names.add(escape(String.join(" / ", SyncItem.decode(key))));
        }
        return String.join("<br/>", names) + (keys.size() > 10 ? "<br/>..." : "");
    }

    /**
     * Gets something that is only on the server. A pack list becomes a new instance, anything else goes into the
     * instance it belongs to.
     */
    private void get(SyncRun.Remote remote) {
        if (!remote.key.startsWith("packs/")) {
            if (!SyncManager.canGet(remote.key)) {
                showError(GetText.tr(
                    "Please install its instance first, and choose this kind of file under \"What to sync\"."));
                return;
            }
            SyncManager.wantAgain(remote.key);
            syncNow();
            return;
        }

        work(GetText.tr("Getting the pack list"), () -> {
            List<String> names = SyncItem.decode(remote.key);
            Path list = FileSystem.TEMP.resolve("sync-pack.json");
            Path pack = FileSystem.TEMP.resolve(names.get(1) + ".mrpack");
            SyncManager.download(remote, list);
            PackItem.createPack(list, pack);
            Files.delete(list);
            return pack.toFile();
        }, this::install);
    }

    /**
     * Installs a pack made from a synced list, like one the user imports.
     */
    private void install(File pack) {
        if (!ImportPackUtils.loadFromFile(pack)) {
            showError(GetText.tr("The pack can't be installed. The console says why."));
        }
        reload();
    }

    private void delete(SyncRun.Remote remote) {
        if (confirm(GetText.tr("Delete From Server"),
            GetText.tr("This can't be undone. Copies on your computers stay. Delete it from the server?"))) {
            work(GetText.tr("Deleting"), () -> {
                SyncRun.delete(SyncManager.getApi(), remote);
                return true;
            }, done -> reload());
        }
    }

    /**
     * Shows the code that connects another computer.
     */
    private void showLinkCode() {
        work(GetText.tr("Creating a code"), () -> SyncManager.getApi().createLinkCode(),
            code -> showCode(GetText.tr("Connect Another Computer"), GetText.tr(
                "On the other computer, open Settings, Sync and choose \"Use A Code From Another Computer\". This code works once, for 10 minutes."),
                code));
    }

    private void removeDevice(SyncApi.Device device) {
        // #. {0} is the name of a computer
        if (confirm(GetText.tr("Remove"), GetText.tr("{0} will no longer sync. Its files stay on it. Remove it?",
            escape(device.name)))) {
            work(GetText.tr("Removing"), () -> {
                SyncManager.getApi().removeDevice(device.id);
                return true;
            }, done -> reload());
        }
    }

    /**
     * @param currentDevice this computer's number on the server, or null if the server can't be reached
     */
    private void disconnect(String currentDevice) {
        if (!confirm(GetText.tr("Disconnect This Computer"), GetText.tr(
            "Your files stay on this computer and on the server. To connect again, you need your name and password. Disconnect?"))) {
            return;
        }

        if (currentDevice == null) {
            // the server can't be reached
            forget();
            return;
        }

        work(GetText.tr("Disconnecting"), () -> {
            SyncManager.getApi().removeDevice(currentDevice);
            return true;
        }, done -> forget());
    }

    private void deleteEverything() {
        if (confirm(GetText.tr("Delete Everything"), GetText.tr(
            "This deletes all synced files from the server at once and turns sync off on all your computers. It can't be undone, there is no backup.<br/><br/>The files on your computers stay. Delete everything on the server?"))) {
            work(GetText.tr("Deleting"), () -> {
                SyncManager.getApi().deleteEverything();
                return true;
            }, done -> forget());
        }
    }

    /**
     * Turns sync off on this computer only.
     */
    private void forget() {
        try {
            SyncManager.disconnect();
        } catch (Exception e) {
            showError(getMessage(e));
        }
        showStart();
    }

    private void saveState() {
        try {
            SyncManager.getState().save();
        } catch (Exception e) {
            LogManager.logStackTrace("Failed to save the sync settings", e);
        }
    }

    /**
     * Does something slow while a dialog is shown.
     */
    private <T> void work(String title, Callable<T> task, Consumer<T> onSuccess) {
        work(title, null, task, onSuccess);
    }

    /**
     * @param progress what the task tells about itself, or null if it doesn't. With it, closing the dialog lets the task
     *            stop at a good point, otherwise its thread is interrupted.
     */
    private <T> void work(String title, SyncProgress progress, Callable<T> task, Consumer<T> onSuccess) {
        ProgressDialog<T> dialog = new ProgressDialog<>(title, 0, title, title + " was cancelled", progress == null);
        Timer timer = progress == null ? null : follow(dialog, progress);
        Exception[] problem = { null };
        dialog.addThread(new Thread(() -> {
            try {
                dialog.setReturnValue(task.call());
            } catch (Exception e) {
                problem[0] = e;
            }
            dialog.close();
        }));
        dialog.start();
        if (timer != null) {
            timer.stop();
        }

        if (problem[0] instanceof SyncApi.SyncException && ((SyncApi.SyncException) problem[0]).isSignedOut()) {
            showError(getMessage(problem[0]));
            forget();
        } else if (problem[0] != null) {
            LogManager.logStackTrace("Sync failed", problem[0], false);
            showError(getMessage(problem[0]));
        } else if (dialog.getReturnValue() != null) {
            onSuccess.accept(dialog.getReturnValue());
        }
    }

    /**
     * Shows in the dialog what a sync does, until the timer is stopped.
     */
    private static Timer follow(ProgressDialog<?> dialog, SyncProgress progress) {
        // the dialog would close at once, while the sync still finishes what it has started
        for (WindowListener listener : dialog.getWindowListeners()) {
            dialog.removeWindowListener(listener);
        }
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                progress.cancel();
                dialog.setLabel(GetText.tr("Stopping..."));
            }
        });
        dialog.setSize(440, 120);
        dialog.setLocationRelativeTo(dialog.getParent());

        dialog.setLabel(GetText.tr("Looking for changes..."));
        dialog.setIndeterminate();
        // the item that was prepared at the last look, and since how many looks
        int[] preparing = { 0, 0 };
        Timer timer = new Timer(200, e -> {
            if (progress.isCancelled() || progress.getStep() == SyncProgress.Step.LOOKING
                || progress.getKey() == null) {
                return;
            }

            dialog.setLabel(describe(progress));
            // packing a large world copies nothing for a while, and a bar that stands still looks stuck
            boolean same = progress.getStep() == SyncProgress.Step.PREPARING && preparing[0] == progress.getNumber();
            preparing[0] = progress.getNumber();
            preparing[1] = same ? preparing[1] + 1 : 0;
            if (progress.getTotal() == 0 || preparing[1] > 5) {
                dialog.setIndeterminate();
            } else {
                dialog.setSubProgress(100.0 * progress.getDone() / progress.getTotal(), describeSize(progress));
            }
        });
        timer.start();
        return timer;
    }

    /**
     * What is copied at the moment, like "Uploading 34 of 83: New World".
     */
    private static String describe(SyncProgress progress) {
        List<String> names = SyncItem.decode(progress.getKey());
        String name = names.size() == 1 ? getKindName(names.get(0)) : names.get(names.size() - 1);
        switch (progress.getStep()) {
            case UPLOADING:
                // #. {0} and {1} are numbers, {2} is a name, like "Uploading 34 of 83: New World"
                return GetText.tr("Uploading {0} of {1}: {2}", progress.getNumber(), progress.getCount(), name);
            case DOWNLOADING:
                // #. {0} and {1} are numbers, {2} is a name, like "Downloading 34 of 83: New World"
                return GetText.tr("Downloading {0} of {1}: {2}", progress.getNumber(), progress.getCount(), name);
            default:
                // #. {0} and {1} are numbers, {2} is a name, like "Preparing 34 of 83: New World"
                return GetText.tr("Preparing {0} of {1}: {2}", progress.getNumber(), progress.getCount(), name);
        }
    }

    /**
     * How much is copied and how long the rest takes, like "97.2 MB of 236.8 MB, about 2 minutes left".
     */
    private static String describeSize(SyncProgress progress) {
        // #. {0} and {1} are sizes, like "97.2 MB of 236.8 MB"
        String size = GetText.tr("{0} of {1}", formatSize(progress.getDone()), formatSize(progress.getTotal()));
        long seconds = progress.getSecondsLeft();
        if (seconds < 0) {
            return size;
        }
        long minutes = (seconds + 59) / 60;
        return size + ", " + (seconds < 60 ? GetText.tr("less than a minute left")
            : GetText.trn("about {0} minute left", "about {0} minutes left", (int) minutes, minutes));
    }

    /**
     * Our server's own words, or that it can't be reached.
     */
    private static String getMessage(Exception e) {
        return e instanceof SyncApi.SyncException ? e.getMessage()
            : GetText.tr("The sync server can't be reached at the moment. Please try again later.");
    }

    private static void showError(String text) {
        DialogManager.okDialog().setTitle(GetText.tr("Sync")).setType(DialogManager.ERROR)
            .setContent(createHtml(text, 80, true)).show();
    }

    private static boolean confirm(String title, String text) {
        return DialogManager.yesNoDialog(false).setTitle(title).setType(DialogManager.WARNING)
            .setContent(createHtml(text, 80, true)).show() == DialogManager.YES_OPTION;
    }

    /**
     * Shows a code or key in a field, so that it can be copied.
     */
    private static void showCode(String title, String text, String code) {
        JTextField field = new JTextField(code);
        field.setEditable(false);
        field.setHorizontalAlignment(JTextField.CENTER);

        JPanel panel = new JPanel(new BorderLayout(0, UIConstants.SPACING_LARGE));
        panel.add(new JLabel(createHtml(text, 80, true)), BorderLayout.NORTH);
        panel.add(field, BorderLayout.CENTER);
        panel.add(createButton(GetText.tr("Copy"), () -> OS.copyToClipboard(code)), BorderLayout.EAST);

        DialogManager.okDialog().setTitle(title).setType(DialogManager.INFO).setContent(panel).show();
    }

    /**
     * The name of a kind of file, as the user reads it.
     */
    private static String getKindName(String kind) {
        switch (kind) {
            case "settings":
                return GetText.tr("Settings");
            case "packs":
                return GetText.tr("Pack lists");
            case "skins":
                return GetText.tr("Skins");
            case "worlds":
                return GetText.tr("Worlds");
            case "configs":
                return GetText.tr("Configs");
            case "screenshots":
                return GetText.tr("Screenshots");
            default:
                return kind;
        }
    }

    private static String formatSize(long bytes) {
        if (bytes >= GB) {
            return String.format("%.1f GB", (double) bytes / GB);
        }
        return bytes >= 100_000 ? String.format("%.1f MB", bytes / 1_000_000.0)
            : String.format("%d KB", (bytes + 999) / 1000);
    }

    private static String formatDate(long time) {
        return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(time));
    }

    /**
     * Names come from other computers, so they must not be read as HTML.
     */
    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;");
    }

    // parts of the page

    private void showMessage(String text) {
        Page page = createPage();
        page.add(createText(text));
        showPage(page);
    }

    private void showPage(Page page) {
        removeAll();
        add(page.inScroller(), BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private static Page createPage() {
        Page page = new Page();
        page.setBorder(BorderFactory.createEmptyBorder(UIConstants.SPACING_XLARGE, UIConstants.SPACING_XLARGE,
            UIConstants.SPACING_XLARGE, UIConstants.SPACING_XLARGE));
        return page;
    }

    /**
     * @param width how many letters fit into a line
     */
    private static String createHtml(String text, int width, boolean center) {
        // each paragraph on its own, because the builder counts through line breaks
        String lines = Arrays.stream(text.split("<br/>", -1))
            .map(line -> Utils.splitMultilinedString(line, width, "<br/>")).collect(Collectors.joining("<br/>"));
        HTMLBuilder builder = new HTMLBuilder().text(lines);
        return (center ? builder.center() : builder).build();
    }

    private static JLabel createText(String text) {
        JLabel label = new JLabel(createHtml(text, 110, false));
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, UIConstants.SPACING_LARGE, 0));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private static SectionHeader createHeader(String text) {
        SectionHeader header = new SectionHeader(text);
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        return header;
    }

    private static JPanel createRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, UIConstants.SPACING_SMALL,
            UIConstants.SPACING_SMALL));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        return row;
    }

    private static JPanel createButtons(JButton... buttons) {
        JPanel row = createRow();
        for (JButton button : buttons) {
            row.add(button);
        }
        return row;
    }

    private static JButton createButton(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(e -> action.run());
        return button;
    }

    private static <T> JList<Entry<T>> createList() {
        JList<Entry<T>> list = new JList<>(new DefaultListModel<>());
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        // names come from other computers and must not be shown as HTML
        list.putClientProperty("html.disable", Boolean.TRUE);
        return list;
    }

    private static JComponent createScrollPane(JComponent content, int height) {
        JScrollPane scrollPane = new JScrollPane(content);
        scrollPane.setPreferredSize(new Dimension(0, height));
        scrollPane.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        scrollPane.setAlignmentX(Component.LEFT_ALIGNMENT);
        return scrollPane;
    }
}
