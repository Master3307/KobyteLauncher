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

import java.awt.GridBagConstraints;

import javax.swing.JCheckBox;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.gui.components.JLabelWithHover;
import com.atlauncher.network.ErrorReporting;
import com.atlauncher.viewmodel.impl.settings.LoggingSettingsViewModel;

public class LoggingSettingsTab extends AbstractSettingsTab {

    private final LoggingSettingsViewModel viewModel;

    public LoggingSettingsTab(LoggingSettingsViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @Override
    protected void onShow() {
        // Send Crash Reports

        gbc.gridx = 0;
        gbc.gridy++;
        gbc.insets = UIConstants.LABEL_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        String help = ErrorReporting.isAvailable()
            ? GetText.tr(
                "When something goes wrong, the launcher sends the error message, where it happened in the code, and your launcher, Java and operating system versions. Error messages can contain folder names. If this is off, nothing is sent.")
            : GetText.tr("This version of the launcher cannot send crash reports.");
        JLabelWithHover enableErrorReportingLabel = new JLabelWithHover(
            GetText.tr("Send Crash Reports Automatically") + "?", HELP_ICON,
            new HTMLBuilder().center().split(100).text(help).build());
        add(enableErrorReportingLabel, gbc);

        gbc.gridx++;
        gbc.insets = UIConstants.CHECKBOX_FIELD_INSETS;
        gbc.anchor = GridBagConstraints.BASELINE_LEADING;
        JCheckBox enableErrorReporting = new JCheckBox();
        enableErrorReporting.setEnabled(ErrorReporting.isAvailable());
        enableErrorReporting.addActionListener(e ->
            viewModel.setEnableErrorReporting(enableErrorReporting.isSelected())
        );
        addDisposable(viewModel.getEnableErrorReporting().subscribe(enableErrorReporting::setSelected));
        add(enableErrorReporting, gbc);
    }

    @Override
    public String getTitle() {
        return GetText.tr("Logging");
    }

    @Override
    public String getAnalyticsScreenViewName() {
        return "Logging";
    }

    @Override
    protected void createViewModel() {
    }

    @Override
    protected void onDestroy() {
        removeAll();
    }
}
