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
package com.atlauncher.gui.tabs.instances;

import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JLabel;
import javax.swing.JPanel;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.gui.card.ATLauncherCard;
import com.atlauncher.gui.card.InstanceCard;
import com.atlauncher.gui.card.NilCard;
import com.atlauncher.gui.components.Page;
import com.atlauncher.gui.components.SectionHeader;
import com.atlauncher.gui.components.TextLines;
import com.atlauncher.gui.dialogs.ATLauncherImportDialog;
import com.atlauncher.gui.panels.HierarchyPanel;
import com.atlauncher.gui.tabs.InstancesTab;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.PerformanceManager;
import com.atlauncher.packs.ATLauncherPacks;
import com.atlauncher.packs.FoundPack;
import com.atlauncher.utils.OS;
import com.atlauncher.viewmodel.base.IInstancesTabViewModel;
import com.google.common.collect.Lists;

public final class InstancesListPanel extends HierarchyPanel {

    private final InstancesTab instancesTab;
    private final IInstancesTabViewModel viewModel;
    /** ATLauncher's instances. Read once each time the page opens, not again for every letter in the search. */
    private volatile List<FoundPack> atLauncherPacks;

    private final NilCard nilCard = new NilCard(
            getNilMessage(),
            new NilCard.Action[] { NilCard.Action.createAddAction() });

    public InstancesListPanel(InstancesTab instancesTab, final IInstancesTabViewModel viewModel) {
        super(new GridBagLayout());
        this.instancesTab = instancesTab;
        this.viewModel = viewModel;
        PerformanceManager.start("Displaying Instances");
    }

    private static String getNilMessage() {
        return new HTMLBuilder()
                .text(GetText.tr("There are no instances yet."))
                .build();
    }

    @Override
    protected void onShow() {
        addDisposable(viewModel.getInstancesList()
                .map(instancesList -> {
                    viewModel.setIsLoading(true);
                    if (atLauncherPacks == null) {
                        atLauncherPacks = ATLauncherPacks.find();
                    }
                    return instancesList.instances.stream().map(instance -> new InstanceCard(
                            instance.instance,
                            instance.hasUpdate,
                            instancesList.instanceTitleFormat)).collect(Collectors.toList());
                }).subscribe(instances -> {
                    final GridBagConstraints gbc = new GridBagConstraints();
                    gbc.gridx = gbc.gridy = 0;
                    gbc.weightx = 1.0;
                    gbc.insets = UIConstants.FIELD_INSETS;
                    gbc.fill = GridBagConstraints.BOTH;

                    removeAll();

                    for (Path directory : InstanceManager.getUnavailableInstances()) {
                        JPanel warning = new JPanel();
                        warning.add(new JLabel(GetText.tr("Could not load instance {0}. Check the logs for details.",
                                directory.getFileName().toString())));
                        JButton open = new JButton(GetText.tr("Open folder"));
                        open.addActionListener(event -> OS.openFileExplorer(directory));
                        warning.add(open);
                        this.add(warning, gbc);
                        gbc.gridy++;
                    }

                    if (instances.isEmpty() && gbc.gridy == 0 && atLauncherPacks.isEmpty()) {
                        this.add(this.nilCard, gbc);
                    } else if (!instances.isEmpty()) {
                        PerformanceManager.start("Render cards");
                        // Portion up into chunks of 10, to make rendering easier
                        Lists.partition(instances, 10).forEach(subInstances -> {
                            subInstances.forEach(instance -> {
                                this.add(
                                        instance,
                                        gbc);
                                gbc.gridy++;
                            });

                            validate();
                            repaint();
                        });
                        PerformanceManager.end("Render cards");
                    }

                    addATLauncherPacks(gbc);

                    revalidate();
                    repaint();
                    viewModel.setIsLoading(false); // Broken, reason above

                    // After repainting is done, let scroll view resume
                    invokeLater(() -> instancesTab.setScroll(viewModel.getScroll()));
                    PerformanceManager.end("Displaying Instances");
                }));
    }

    /**
     * Below our own instances, those of ATLauncher that match the search. Only until we can sign in ourselves.
     */
    private void addATLauncherPacks(GridBagConstraints gbc) {
        String search = viewModel.getSearch() == null ? "" : viewModel.getSearch().toLowerCase(Locale.ROOT);
        List<FoundPack> packs = atLauncherPacks.stream()
                .filter(pack -> pack.name.toLowerCase(Locale.ROOT).contains(search)).collect(Collectors.toList());
        if (packs.isEmpty()) {
            return;
        }
        TextLines hint = new TextLines();
        hint.setText(ATLauncherPacks.areStartedHere()
            ? GetText.tr("These start here, in ATLauncher's folder and with the sign-in it saved.")
            : GetText.tr("You can't sign in here yet, so ATLauncher starts these and signs you in. Nothing in its folder is changed."), Page.MAX_WIDTH - 40);
        this.add(new SectionHeader(GetText.tr("From ATLauncher")), gbc);
        gbc.gridy++;
        this.add(hint, gbc);
        gbc.gridy++;
        JButton importButton = new JButton(GetText.tr("Import from ATLauncher") + "...");
        importButton.addActionListener(e -> ATLauncherImportDialog.open(this));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, UIConstants.SPACING_LARGE));
        buttons.add(importButton);
        this.add(buttons, gbc);
        gbc.gridy++;
        for (FoundPack pack : packs) {
            this.add(new ATLauncherCard(pack), gbc);
            gbc.gridy++;
        }
    }

    @Override
    protected void createViewModel() {}

    @Override
    protected void onDestroy() {
        atLauncherPacks = null;
        removeAll();
    }
}
