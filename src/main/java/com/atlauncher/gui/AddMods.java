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
package com.atlauncher.gui;

import java.awt.Window;
import java.util.ArrayList;
import java.util.Locale;

import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.data.Instance;
import com.atlauncher.data.ModManagement;
import com.atlauncher.data.minecraft.loaders.LoaderType;
import com.atlauncher.gui.components.LoaderDropDown;
import com.atlauncher.gui.components.MenuToggle;
import com.atlauncher.gui.dialogs.AddModsDialog;
import com.atlauncher.gui.tabs.PacksBrowserTab;
import com.atlauncher.managers.ConfigManager;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.InstanceManager;

/**
 * The button "Add Mods", which every instance and server has. Without a loader there can't be mods, so it helps to get
 * one first.
 */
public final class AddMods {
    private AddMods() {
    }

    /**
     * @param button a menu can open below it
     * @param onDone called after something may have changed
     */
    public static void open(JComponent button, ModManagement target, Runnable onDone) {
        if (target.getLoaderVersion() != null) {
            show(button, target, onDone);
        } else if (target instanceof Instance) {
            MenuToggle.toggle(button, createLoaderMenu(button, (Instance) target, onDone));
        } else if (DialogManager.yesNoDialog().setTitle(GetText.tr("Add Mods"))
            .setContent(GetText.tr("This server has no loader, so it can't use mods. Do you want to create one that can?"))
            .setType(DialogManager.QUESTION).show() == DialogManager.YES_OPTION) {
            PacksBrowserTab.open();
        }
    }

    private static void show(JComponent button, ModManagement target, Runnable onDone) {
        Window window = SwingUtilities.getWindowAncestor(button);
        SideWindows.open("add", target, () -> new AddModsDialog(window, target), onDone);
    }

    private static JPopupMenu createLoaderMenu(JComponent button, Instance instance, Runnable onDone) {
        JPopupMenu menu = new JPopupMenu();
        for (LoaderType loader : LoaderType.values()) {
            if (canAdd(loader, instance)) {
                // #. {0} is the loader (Forge/Fabric/Quilt)
                JMenuItem item = new JMenuItem(GetText.tr("Add {0}", loader), LoaderDropDown.getLogo(loader));
                item.addActionListener(e -> {
                    instance.addLoader(loader);
                    // it is a new object now, and a window that still had the old one is closed
                    InstanceManager.getInstances().stream()
                        .filter(it -> it.getUUID().equals(instance.getUUID()) && it.getLoaderVersion() != null)
                        .findFirst().ifPresent(changed -> SideWindows.open("add", changed,
                            () -> new AddModsDialog(App.launcher.getParent(), changed), () -> {
                            }));
                });
                menu.add(item);
            }
        }
        menu.addSeparator();
        JMenuItem others = new JMenuItem(GetText.tr("Only Resource Packs And Shaders"), MinecraftIcon.GRASS);
        others.addActionListener(e -> show(button, instance, onDone));
        menu.add(others);
        return menu;
    }

    private static boolean canAdd(LoaderType loader, Instance instance) {
        String key = "loaders." + loader.name().toLowerCase(Locale.ENGLISH).replace("_", "");
        return loader != LoaderType.PAPER && loader != LoaderType.PURPUR // these are only for servers
            && ConfigManager.getConfigItem(key + ".enabled", loader != LoaderType.QUILT)
            && !ConfigManager.getConfigItem(key + ".disabledMinecraftVersions", new ArrayList<String>())
                .contains(instance.id);
    }
}
