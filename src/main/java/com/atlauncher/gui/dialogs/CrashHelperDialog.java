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
package com.atlauncher.gui.dialogs;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.compat.CrashReport;
import com.atlauncher.data.ModManagement;
import com.atlauncher.gui.SideWindows;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.ServerManager;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Utils;
import com.google.common.html.HtmlEscapers;

/**
 * Says in plain words why Minecraft crashed. Opens with the newest crash, older ones can be picked.
 */
public class CrashHelperDialog extends JDialog {
    private static final int MAX_CRASHES = 10;

    private final JLabel explanation = new JLabel();
    private final JComboBox<String> picker = new JComboBox<>();
    private final List<CrashReport> crashes;

    private CrashHelperDialog(Window parent, List<CrashReport> crashes) {
        super(parent, GetText.tr("Crash Helper"), ModalityType.DOCUMENT_MODAL);
        this.crashes = crashes;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        SimpleDateFormat format = new SimpleDateFormat(App.settings.dateFormat + " HH:mm");
        for (CrashReport crash : crashes) {
            picker.addItem(crash.instanceOrServer.getName() + ", "
                + format.format(new Date(crash.file.toFile().lastModified())));
        }
        picker.addActionListener(e -> explain());
        explanation.setVerticalAlignment(SwingConstants.TOP);

        JPanel buttons = new JPanel();
        JButton open = new JButton(GetText.tr("Open Report"));
        open.addActionListener(e -> OS.openFile(getCrash().file));
        JButton share = new JButton(GetText.tr("Upload to mclo.gs"));
        share.setToolTipText(GetText.tr("Anyone with the link can read it. The link is copied."));
        share.addActionListener(e -> share());
        JButton close = new JButton(GetText.tr("Close"));
        close.addActionListener(e -> dispose());
        buttons.add(open);
        buttons.add(share);
        buttons.add(close);

        JPanel page = new JPanel(new BorderLayout(0, 15));
        page.setBorder(BorderFactory.createEmptyBorder(15, 15, 5, 15));
        page.add(picker, BorderLayout.NORTH);
        page.add(explanation, BorderLayout.CENTER);
        page.add(buttons, BorderLayout.SOUTH);
        setContentPane(page);

        explain();
        setSize(new Dimension(620, 420));
        setLocationRelativeTo(parent);
    }

    public static void show(Window parent) {
        List<ModManagement> all = new ArrayList<>(InstanceManager.getInstances());
        all.addAll(ServerManager.getServers());

        ProgressDialog<List<CrashReport>> progress = new ProgressDialog<>(GetText.tr("Crash Helper"), false, parent);
        progress.addThread(new Thread(() -> {
            progress.setReturnValue(CrashReport.find(all, MAX_CRASHES));
            progress.close();
        }));
        progress.start();

        List<CrashReport> crashes = progress.getReturnValue();
        if (crashes == null) {
            return;
        }

        if (crashes.isEmpty()) {
            DialogManager.okDialog().setParent(parent).setTitle(GetText.tr("Crash Helper"))
                .setContent(GetText.tr("No crash found. That's good news.")).setType(DialogManager.INFO).show();
        } else {
            SideWindows.open("crashes", null, () -> new CrashHelperDialog(parent, crashes), () -> {
            });
        }
    }

    private CrashReport getCrash() {
        return crashes.get(picker.getSelectedIndex());
    }

    private void explain() {
        CrashReport crash = getCrash();
        explanation.setText(new HTMLBuilder().text(getExplanation(crash)).build());
    }

    private static String getExplanation(CrashReport crash) {
        switch (crash.cause) {
            case OUT_OF_MEMORY:
                return GetText.tr("Minecraft ran out of memory.<br/><br/>Give it more in the instance's settings, under Java/Minecraft, or remove some mods.");
            case MODS_DONT_FIT:
                return GetText.tr("Some mods don't fit together, or one is missing. The mod loader says:")
                    + list(crash.details)
                    + GetText.tr("Update your mods, add what is missing or remove what doesn't fit.");
            case WRONG_JAVA:
                return GetText.tr("Minecraft or a mod needs a newer Java.<br/><br/>Turn on \"Use Java Provided By Minecraft\" in the instance's settings.");
            case GRAPHICS:
                return GetText.tr("The graphics card's driver had a problem.<br/><br/>Update the driver. If that doesn't help, remove mods that change how the game looks.");
            case MOD:
                return GetText.tr("This was probably caused by:") + list(crash.suspects)
                    + GetText.tr("Look for an update of it, or disable it and try again. This is a guess, so it can be wrong.");
            default:
                return GetText.tr("The report doesn't say which mod caused it.<br/><br/>If you added or updated a mod recently, disable it and try again. You can also upload the report and ask for help with the link.");
        }
    }

    /**
     * The texts are from the report, so they must not be read as HTML
     */
    private static String list(List<String> texts) {
        return "<ul>" + texts.stream().map(text -> "<li>" + HtmlEscapers.htmlEscaper().escape(text) + "</li>")
            .collect(Collectors.joining()) + "</ul>";
    }

    private void share() {
        // the folder in the home directory often has the user's real name
        String text = getCrash().text.replace(System.getProperty("user.home"), "~");

        ProgressDialog<String> progress = new ProgressDialog<>(GetText.tr("Uploading Logs"), false, this);
        progress.addThread(new Thread(() -> {
            progress.setReturnValue(Utils.uploadPaste(text));
            progress.close();
        }));
        progress.start();

        if (progress.getReturnValue() == null) {
            App.TOASTER.popError(GetText.tr("Log failed to upload"));
        } else {
            OS.copyToClipboard(progress.getReturnValue());
            App.TOASTER.pop(GetText.tr("Link copied to clipboard"));
        }
    }
}
