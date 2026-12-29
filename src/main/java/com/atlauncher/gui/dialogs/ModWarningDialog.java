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
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.managers.LogManager;
import com.atlauncher.security.ModScanner;
import com.google.common.html.HtmlEscapers;

/**
 * Warns about dangerous mods so that nobody can miss it: it's red, stays on top, and the button to go on anyway only
 * works after a countdown. Closing it, Enter and Escape all choose the safe way.
 */
public class ModWarningDialog extends JDialog {
    private static final int SECONDS = 10;
    private static final Color RED = new Color(0xB3261E);

    /**
     * What the user wants to do
     */
    public enum Choice {
        CANCEL,
        DISABLE,
        TRUST
    }

    private Choice choice = Choice.CANCEL;

    /**
     * @param beforeStart if the game is about to start, otherwise it's only the result of a scan
     */
    private ModWarningDialog(Window parent, List<ModScanner.Result> results, boolean beforeStart) {
        super(parent, GetText.tr("Dangerous Mods"), ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setAlwaysOnTop(true);

        // files from a link or a folder are not the launcher's to move
        boolean isInLibrary = results.stream().allMatch(result -> result.instanceOrServer != null);
        boolean isBlocked = results.stream()
            .anyMatch(result -> isInLibrary ? result.isBlocked() : result.isCertain());
        JLabel title = new JLabel(isBlocked ? GetText.tr("Blocked! This is malware")
            : isInLibrary ? GetText.tr("Stop! These mods may be dangerous")
            : GetText.tr("Stop! This may be dangerous"));
        title.setFont(App.THEME.getBoldFont().deriveFont(22f));
        title.setForeground(Color.WHITE);
        JPanel banner = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 15));
        banner.setBackground(RED);
        banner.add(title);

        JTextPane text = new JTextPane();
        text.setContentType("text/html");
        text.setEditable(false);
        text.setText(new HTMLBuilder().text(describe(results) + (!isInLibrary ? GetText.tr(
            "Don't use this, and delete it if you have it. If you ever started it, change your passwords on another device, starting with your email and Microsoft account.<br/><br/>A scan can be wrong, and it can't find everything.")
            : isBlocked ? GetText.tr(
            "The game can't start with this. If you ever started it before, change your passwords on another device, starting with your email and Microsoft account.")
            : GetText.tr(
            "A dangerous mod can steal your accounts and files as soon as the game starts. If you don't know exactly why a mod does this, disable it. It is only moved, not deleted.<br/><br/>A scan can be wrong, and it can't find everything.")))
            .build());
        text.setCaretPosition(0);
        text.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));

        JButton disable = new JButton(beforeStart ? GetText.tr("Disable Them and Start")
            : GetText.tr("Disable Them"));
        disable.addActionListener(e -> choose(Choice.DISABLE));
        JButton cancel = new JButton(beforeStart ? GetText.tr("Don't Start") : GetText.tr("Close"));
        cancel.addActionListener(e -> choose(Choice.CANCEL));

        JPanel buttons = new JPanel();
        if (isInLibrary) {
            buttons.add(disable);
        }
        buttons.add(cancel);
        // nobody has a good reason to start it, and those who do can change the setting
        if (!isBlocked && isInLibrary) {
            buttons.add(createTrustButton(beforeStart ? GetText.tr("I Trust Them, Start Anyway")
                : GetText.tr("I Trust Them")));
        }

        add(banner, BorderLayout.NORTH);
        add(new JScrollPane(text), BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(isInLibrary ? disable : cancel);
        getRootPane().setBorder(BorderFactory.createLineBorder(RED, 4));
        setSize(new Dimension(680, 440));
        setLocationRelativeTo(parent);
    }

    private JButton createTrustButton(String label) {
        int[] left = { SECONDS };
        JButton trust = new JButton(label + " (" + SECONDS + ")");
        trust.setEnabled(false);
        trust.addActionListener(e -> choose(Choice.TRUST));

        Timer timer = new Timer(1000, e -> {
            left[0]--;
            trust.setText(left[0] > 0 ? label + " (" + left[0] + ")" : label);
            if (left[0] <= 0) {
                trust.setEnabled(true);
                ((Timer) e.getSource()).stop();
            }
        });
        addWindowListener(new WindowAdapter() {
            // the time only counts while the warning can be seen
            @Override
            public void windowOpened(WindowEvent e) {
                timer.start();
            }

            @Override
            public void windowClosed(WindowEvent e) {
                timer.stop();
            }
        });
        return trust;
    }

    private void choose(Choice chosen) {
        choice = chosen;
        dispose();
    }

    /**
     * Shows the warning and does what the user chose.
     *
     * @return if the game may start now
     */
    public static boolean show(Window parent, List<ModScanner.Result> results, boolean beforeStart) {
        Choice[] choice = { Choice.CANCEL };
        Runnable show = () -> {
            ModWarningDialog dialog = new ModWarningDialog(parent, results, beforeStart);
            dialog.setVisible(true);
            choice[0] = dialog.choice;
        };

        if (SwingUtilities.isEventDispatchThread()) {
            show.run();
        } else {
            try {
                SwingUtilities.invokeAndWait(show);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (InvocationTargetException e) {
                LogManager.logStackTrace("Couldn't show the warning about dangerous mods", e);
            }
        }

        switch (choice[0]) {
            case DISABLE:
                boolean disabled = ModScanner.disable(results);
                if (disabled) {
                    App.TOASTER.pop(GetText.tr("Dangerous mods disabled"));
                } else {
                    App.TOASTER.popError(GetText.tr("Couldn't disable all of them"));
                }
                return disabled;
            case TRUST:
                ModScanner.trust(results);
                return true;
            default:
                return false;
        }
    }

    /**
     * What was found in which file, as HTML
     */
    public static String describe(List<ModScanner.Result> results) {
        return results.stream()
            .map(result -> "<b>" + escape(result.name) + "</b> (" + escape(result.place) + ")<ul>"
                + result.signs.stream().map(sign -> "<li>" + escape(sign.describe()) + "</li>")
                    .collect(Collectors.joining())
                + "</ul>")
            .collect(Collectors.joining());
    }

    private static String escape(String text) {
        return HtmlEscapers.htmlEscaper().escape(text);
    }
}
