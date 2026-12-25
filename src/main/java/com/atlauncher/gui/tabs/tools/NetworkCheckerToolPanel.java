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
package com.atlauncher.gui.tabs.tools;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.JLabel;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.managers.DialogManager;

public class NetworkCheckerToolPanel extends AbstractToolPanel implements ActionListener {
    private final ToolsViewModel viewModel;

    public NetworkCheckerToolPanel(ToolsViewModel viewModel) {
        super(GetText.tr("Network Checker"));
        this.viewModel = viewModel;

        JLabel INFO_LABEL = new JLabel(new HTMLBuilder().center().split(70)
            .text(GetText.tr(
                "This tool does various tests on your network and determines any issues that may pop up with "
                    + "connecting to our file servers and to other servers."))
            .build());
        MIDDLE_PANEL.add(INFO_LABEL);
        BOTTOM_PANEL.add(LAUNCH_BUTTON);
        LAUNCH_BUTTON.addActionListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        int ret = DialogManager.yesNoDialog().setTitle(GetText.tr("Network Checker"))
            .setContent(new HTMLBuilder().center().split(75).text(GetText.tr(
                    "This test can take 10 minutes or longer, and you can't use the launcher while it's running. The results are only written to the console, nothing is sent.<br/><br/>Do you want to continue?"))
                .build())
            .setType(DialogManager.INFO).show();

        if (ret == 0) {
            final ProgressDialog<Boolean> dialog = new ProgressDialog<>(GetText.tr("Network Checker"),
                viewModel.hostsLength(), GetText.tr("Network Checker Running. Please Wait!"),
                "Network Checker Tool Cancelled!");
            dialog.addThread(new Thread(() -> {
                viewModel.runNetworkChecker(taskComplete -> dialog.doneTask());
                dialog.setReturnValue(true);
                dialog.close();
            }));
            dialog.start();

            if (Boolean.TRUE.equals(dialog.getReturnValue())) {
                DialogManager.okDialog().setTitle(GetText.tr("Network Checker"))
                    .setContent(new HTMLBuilder().center().text(GetText.tr(
                            "The test is finished and the results are in the console.<br/><br/>If you want to show them to someone, use the Upload Log button there."))
                        .build())
                    .setType(DialogManager.INFO).show();
            }
        }
    }
}
