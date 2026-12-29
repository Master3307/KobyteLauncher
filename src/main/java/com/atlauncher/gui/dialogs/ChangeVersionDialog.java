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
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Window;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.compat.ModUpdates;
import com.atlauncher.compat.UpdateSolver;
import com.atlauncher.compat.VersionChange;
import com.atlauncher.data.Instance;
import com.atlauncher.data.minecraft.VersionManifestVersion;
import com.atlauncher.data.minecraft.loaders.LoaderVersion;
import com.atlauncher.data.minecraft.loaders.LoaderVersions;
import com.atlauncher.data.modrinth.ModrinthSearchHit;
import com.atlauncher.gui.components.ModRow;
import com.atlauncher.gui.components.SectionHeader;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.InstanceManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.utils.ComboItem;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Utils;
import com.google.common.html.HtmlEscapers;

/**
 * Changes the version of Minecraft or of the loader. Says first which mods work there, and only then changes something.
 */
public class ChangeVersionDialog extends JDialog {
    private final VersionChange change;
    private final Instance instance;
    private final JComboBox<ComboItem<VersionManifestVersion>> minecraft = new JComboBox<>();
    private final JComboBox<ComboItem<LoaderVersion>> loader = new JComboBox<>();
    private final JPanel list = new JPanel();
    private final JButton button = new JButton();
    /**
     * Off at first, because worlds can't go back to an older version
     */
    private final JCheckBox inPlace = new JCheckBox(GetText.tr("Change this instance, without a copy"));
    /**
     * What was found for the chosen versions, null until then
     */
    @Nullable
    private VersionChange.Plan plan;
    private final Map<UpdateSolver.Row, JCheckBox> uncertain = new LinkedHashMap<>();

    private ChangeVersionDialog(Window parent, VersionChange change) {
        // #. {0} is the name of an instance
        super(parent, GetText.tr("Change Version of {0}", change.instance.getName()), ModalityType.DOCUMENT_MODAL);
        this.change = change;
        this.instance = change.instance;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        int mods = change.countMods();
        for (VersionManifestVersion version : change.getMinecraftVersions()) {
            boolean isPresent = version.id.equals(instance.id);
            String text = isPresent ? GetText.tr("{0} (now)", version.id)
                : mods == 0 ? version.id
                // #. {0} is a version of Minecraft, {1} is how many of the {2} mods exist for it
                : GetText.tr("{0} ({1} of {2} mods)", version.id, change.countModsFor(version.id), mods);
            minecraft.addItem(new ComboItem<>(version, text));
            if (isPresent) {
                minecraft.setSelectedIndex(minecraft.getItemCount() - 1);
            }
        }
        minecraft.addActionListener(e -> minecraftChanged());
        loader.addActionListener(e -> setPlan(null));

        JPanel versions = new JPanel(new FlowLayout(FlowLayout.LEADING, 10, 10));
        versions.add(new JLabel("Minecraft"));
        versions.add(minecraft);
        if (instance.launcher.loaderVersion != null) {
            versions.add(new JLabel(instance.launcher.loaderVersion.getLoaderType().toString()));
            versions.add(loader);
        }

        list.setLayout(new BoxLayout(list, BoxLayout.PAGE_AXIS));
        list.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));
        // keeps the rows at the top instead of spreading them over the window
        JPanel page = new JPanel(new BorderLayout());
        page.add(list, BorderLayout.NORTH);

        button.addActionListener(e -> {
            if (plan == null) {
                check();
            } else {
                start();
            }
        });
        JButton cancel = new JButton(GetText.tr("Cancel"));
        cancel.addActionListener(e -> dispose());
        inPlace.addActionListener(e -> setButtonText());
        JPanel buttons = new JPanel();
        buttons.add(inPlace);
        buttons.add(button);
        buttons.add(cancel);

        add(versions, BorderLayout.NORTH);
        add(Utils.wrapInVerticalScroller(page, 16), BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(button);

        minecraftChanged();
        setSize(new Dimension(700, 540));
        setMinimumSize(new Dimension(560, 340));
        setLocationRelativeTo(parent);
    }

    /**
     * Looks at the mods of the instance, then shows the window
     */
    public static void show(Window parent, Instance instance) {
        ProgressDialog<VersionChange> progress = new ProgressDialog<>(GetText.tr("Change Version"), false, parent);
        progress.addThread(new Thread(() -> {
            progress.setReturnValue(VersionChange.prepare(instance));
            progress.close();
        }));
        progress.start();

        VersionChange change = progress.getReturnValue();
        if (change != null) {
            new ChangeVersionDialog(parent, change).setVisible(true);
        }
    }

    private VersionManifestVersion getMinecraft() {
        return minecraft.getItemAt(minecraft.getSelectedIndex()).getValue();
    }

    @Nullable
    private LoaderVersion getLoader() {
        return loader.getSelectedIndex() < 0 ? null : loader.getItemAt(loader.getSelectedIndex()).getValue();
    }

    /**
     * Every version of Minecraft has its own versions of the loader. Chooses the best one, so people don't have to.
     */
    private void minecraftChanged() {
        loader.removeAllItems();
        setPlan(null);
        if (instance.launcher.loaderVersion == null) {
            return;
        }

        String id = getMinecraft().id;
        loader.setEnabled(false);
        new SwingWorker<List<LoaderVersion>, Void>() {
            @Override
            protected List<LoaderVersion> doInBackground() {
                return LoaderVersions.getChoosable(instance.launcher.loaderVersion.getLoaderType(), id);
            }

            @Override
            protected void done() {
                // the user can have chosen another one in the meantime
                if (!id.equals(getMinecraft().id)) {
                    return;
                }
                try {
                    showLoaders(get());
                } catch (Exception e) {
                    LogManager.logStackTrace("Couldn't get the versions of the loader", e);
                }
            }
        }.execute();
    }

    private void showLoaders(List<LoaderVersion> versions) {
        versions.forEach(version -> loader.addItem(new ComboItem<>(version, version.toStringWithCurrent(instance))));
        loader.setEnabled(!versions.isEmpty());

        boolean isPresent = getMinecraft().id.equals(instance.id);
        for (int i = 0; i < versions.size(); i++) {
            LoaderVersion version = versions.get(i);
            if (isPresent ? version.version.equals(instance.launcher.loaderVersion.version) : version.recommended) {
                loader.setSelectedIndex(i);
                break;
            }
        }
        setPlan(null);
        if (versions.isEmpty()) {
            // #. {0} is the loader (Forge/Fabric/Quilt), {1} is a version of Minecraft
            addText(GetText.tr("{0} isn't available for Minecraft {1}.",
                instance.launcher.loaderVersion.getLoaderType(), getMinecraft().id));
        }
    }

    private void setPlan(@Nullable VersionChange.Plan plan) {
        this.plan = plan;
        list.removeAll();
        uncertain.clear();
        boolean isNewMinecraft = !getMinecraft().id.equals(instance.id);

        if (plan == null) {
            LoaderVersion chosen = getLoader();
            boolean isNewLoader = chosen != null && instance.launcher.loaderVersion != null
                && !chosen.version.equals(instance.launcher.loaderVersion.version);
            button.setText(GetText.tr("Check"));
            button.setEnabled(instance.launcher.loaderVersion == null ? isNewMinecraft
                : chosen != null && (isNewMinecraft || isNewLoader));
            addText(isNewMinecraft
                ? GetText.tr(
                    "You see what happens to your mods before anything changes. Then you can make a copy or change this "
                        + "instance.")
                : GetText.tr("Choose the version you want. You see what happens to your mods before anything changes."));
        } else {
            setButtonText();
            showPlan(plan);
        }
        // worlds that are too new would stay in it and break
        inPlace.setVisible(plan != null && isNewMinecraft && plan.tooNewWorlds.isEmpty());
        list.revalidate();
        list.repaint();
        // the first buttons that appear would otherwise scroll it down to themselves
        SwingUtilities.invokeLater(() -> list.scrollRectToVisible(new Rectangle(0, 0, 1, 1)));
    }

    private void check() {
        String id = getMinecraft().id;
        LoaderVersion chosen = getLoader();
        int mods = change.countMods();
        ProgressDialog<VersionChange.Plan> progress = new ProgressDialog<>(GetText.tr("Checking Mods"), false, this);
        progress.addThread(new Thread(() -> {
            progress.setReturnValue(change.check(id, chosen,
                // #. {0} is how many of the {1} mods were checked so far
                read -> progress.setLabel(GetText.tr("Checked {0} of {1} mods", read, mods))));
            progress.close();
        }));
        progress.start();
        if (progress.getReturnValue() != null) {
            setPlan(progress.getReturnValue());
        }
    }

    private void setButtonText() {
        button.setText(plan.minecraft.equals(instance.id) ? GetText.tr("Change")
            // #. {0} is a version of Minecraft
            : inPlace.isSelected() ? GetText.tr("Back Up and Change to {0}", plan.minecraft)
            // #. {0} is a version of Minecraft
            : GetText.tr("Create Copy for {0}", plan.minecraft));
    }

    private void showPlan(VersionChange.Plan plan) {
        if (plan.unloaded > 0) {
            JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 0));
            // #. {0} is a number of mods
            row.add(new JLabel(GetText.tr("Modrinth didn't answer for {0} mods, so this list isn't complete.",
                plan.unloaded)));
            JButton again = new JButton(GetText.tr("Check Again"));
            again.addActionListener(e -> check());
            row.add(again);
            add(row);
        }

        if (plan.ownVersion != null) {
            JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 0));
            // #. {0} is a version of a modpack, {1} is a version of Minecraft
            row.add(plain(new JLabel(GetText.tr("This pack has its own version for {1}: {0}. It's the better choice.",
                plan.ownVersion.versionNumber, plan.minecraft))));
            JButton own = new JButton(GetText.tr("Use It"));
            own.addActionListener(e -> {
                dispose();
                instance.startReinstall();
            });
            row.add(own);
            add(row);
        }

        if (!plan.missing.isEmpty()) {
            add(new SectionHeader(GetText.tr("Don't work there ({0}), will be disabled", plan.missing.size())));
            plan.missing.forEach(row -> addWithReplacements(plan, row, row.heldBackBy == null ? new ModRow(row.name)
                : new ModRow(row.name).reason(ModUpdates.describe(row.heldBackBy), 0)));
        }

        if (!plan.uncertain.isEmpty()) {
            add(new SectionHeader(GetText.tr("Might still work ({0})", plan.uncertain.size())));
            boolean isSmallStep = VersionChange.isSmallStep(instance.id, plan.minecraft);
            addText(isSmallStep
                ? GetText.tr("Nobody says that these work there, but their files allow it. If the game crashes, "
                    + "disable them first.")
                : GetText.tr("Their files allow it, but over such a big step most of them will crash the game. Only "
                    + "tick those you want to try."));
            for (UpdateSolver.Row row : plan.uncertain) {
                boolean isNeeded = plan.needed.contains(row);
                JCheckBox box = new JCheckBox(row.name, isNeeded || isSmallStep);
                uncertain.put(row, box);
                ModRow about = new ModRow(box);
                addWithReplacements(plan, row, isNeeded ? about.hint(GetText.tr("another mod needs it")) : about);
            }
        }

        if (!plan.tooNewWorlds.isEmpty()) {
            add(new SectionHeader(GetText.tr("Worlds that stay behind ({0})", plan.tooNewWorlds.size())));
            addText(GetText.tr("These were played with a newer Minecraft and would break. They stay in this "
                + "instance, so this only works as a copy."));
            addLines(plan.tooNewWorlds.stream().map(world -> world.getFileName().toString())
                .collect(Collectors.toList()));
        }

        List<ModUpdates.Update> added = plan.fitting.stream().filter(update -> update.installedVersion == null)
            .collect(Collectors.toList());
        if (plan.fitting.size() > added.size()) {
            add(new SectionHeader(GetText.tr("Work there ({0})", plan.fitting.size() - added.size())));
            plan.fitting.stream().filter(update -> update.installedVersion != null)
                .forEach(update -> add(describe(update)));
        }
        if (!added.isEmpty()) {
            add(new SectionHeader(GetText.tr("New, because other mods need them ({0})", added.size())));
            added.forEach(update -> add(describe(update)));
        }
        if (plan.fitting.isEmpty() && plan.missing.isEmpty() && plan.uncertain.isEmpty()) {
            addText(change.countMods() == 0 ? GetText.tr("There are no mods to change.")
                : GetText.tr("All mods work with it as they are."));
        }

        if (!plan.packs.isEmpty()) {
            add(new SectionHeader(GetText.tr("Resource packs and shaders ({0})", plan.packs.size())));
            plan.packs.forEach((file, version) -> add(new ModRow(file.getFileName().toString())
                .versions(null, version.versionNumber)));
        }
    }

    private static ModRow describe(ModUpdates.Update update) {
        ModRow row = new ModRow(update.name).versions(update.installedVersion, update.getVersion().versionNumber);
        // #. Behind a mod that was found by searching for its name, because its file is unknown
        return update.isByName ? row.hint(GetText.tr("found by its name")) : row;
    }

    private void addWithReplacements(VersionChange.Plan plan, UpdateSolver.Row row, ModRow about) {
        List<JButton> buttons = new ArrayList<>();
        for (ModrinthSearchHit hit : plan.replacements.getOrDefault(row, new ArrayList<>())) {
            // long names would push the mod's own name out of the row
            String title = hit.title.length() > 24 ? hit.title.substring(0, 23).trim() + "…" : hit.title;
            // #. {0} is the name of a mod that could replace another one
            JButton look = new JButton(GetText.tr("Look at {0}", title));
            look.setToolTipText(GetText.tr("A mod with a similar name on Modrinth, maybe the same one or an unofficial port"));
            look.addActionListener(e -> OS.openWebBrowser("https://modrinth.com/mod/" + hit.slug));
            buttons.add(look);
        }
        add(about.buttons(buttons));
    }

    private void add(JComponent row) {
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        list.add(row);
    }

    private void addText(String text) {
        JLabel label = new JLabel(new HTMLBuilder().split(100).text(HtmlEscapers.htmlEscaper().escape(text)).build());
        label.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 0));
        add(label);
    }

    private void addLines(List<String> lines) {
        JTextArea text = new JTextArea(String.join("\n", lines));
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setMargin(new Insets(0, 5, 0, 0));
        add(text);
    }

    /**
     * Names of mods come from other people, so they must not be read as HTML
     */
    private static JComponent plain(JComponent component) {
        component.putClientProperty("html.disable", true);
        return component;
    }

    private void start() {
        VersionChange.Plan plan = this.plan;
        boolean isNewMinecraft = !plan.minecraft.equals(instance.id);
        List<UpdateSolver.Row> without = uncertain.entrySet().stream().filter(entry -> !entry.getValue().isSelected())
            .map(Map.Entry::getKey).collect(Collectors.toList());
        boolean isCopy = isNewMinecraft && !(inPlace.isVisible() && inPlace.isSelected());
        dispose();

        Instance target = instance;
        if (isNewMinecraft) {
            ProgressDialog<Instance> copying = new ProgressDialog<>(isCopy ? GetText.tr("Copying Instance")
                // #. {0} is the name of the instance
                : GetText.tr("Backing Up {0}", instance.launcher.name), false,
                App.launcher.getParent());
            copying.addThread(new Thread(() -> {
                copying.setReturnValue(isCopy ? change.createCopy(plan) : change.backUpAndDetach(plan));
                copying.close();
            }));
            copying.start();
            target = copying.getReturnValue();
        }

        if (target == null || !VersionChange.install(target, plan)) {
            if (target != null && isCopy) {
                InstanceManager.removeInstance(target);
            }
            DialogManager.okDialog().setTitle(GetText.tr("Change Version"))
                .setContent(target != null && isNewMinecraft && !isCopy
                    ? GetText.tr("That didn't work. All files from before are in the newest backup of this instance. "
                        + "The console says why.")
                    : GetText.tr("That didn't work, so nothing was changed. The console says why."))
                .setType(DialogManager.ERROR).show();
            return;
        }

        // installing makes a new object for the same instance
        Instance installed = InstanceManager.getInstanceByName(target.launcher.name);
        ProgressDialog<Void> progress = new ProgressDialog<>(GetText.tr("Changing Mods"),
            plan.fitting.size() + plan.packs.size(), GetText.tr("Changing Mods"), App.launcher.getParent());
        progress.addThread(new Thread(() -> {
            change.apply(installed, plan, without, progress);
            progress.close();
        }));
        progress.start();
        // #. {0} is the name of an instance
        App.TOASTER.pop(GetText.tr("{0} is ready", installed.launcher.name));
    }
}
