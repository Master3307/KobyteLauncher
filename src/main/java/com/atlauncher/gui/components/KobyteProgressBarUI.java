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
package com.atlauncher.gui.components;

import java.awt.Toolkit;
import java.awt.Window;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.plaf.ComponentUI;

import com.formdev.flatlaf.ui.FlatProgressBarUI;

/**
 * Every progress bar, set in ATLauncherLaf.properties. While it is unknown how long something takes, the bar moves
 * smoothly in the window in use and in fewer steps behind others, where nobody looks at it.
 */
public class KobyteProgressBarUI extends FlatProgressBarUI {
    /**
     * Steps of 15 ms, so about 8 pictures per second
     */
    private static final int BACKGROUND_STEPS = 8;

    private int waiting;

    public static ComponentUI createUI(JComponent c) {
        return new KobyteProgressBarUI();
    }

    @Override
    protected void incrementAnimationIndex() {
        // Linux keeps finished pictures back until something else happens, like a move of the mouse
        Toolkit.getDefaultToolkit().sync();

        Window window = SwingUtilities.getWindowAncestor(progressBar);
        int steps = window != null && window.isActive() ? 1 : BACKGROUND_STEPS;
        if (++waiting < steps) {
            return;
        }
        waiting = 0;
        // all steps at once, so that it is as fast as before
        for (int i = 0; i < steps; i++) {
            super.incrementAnimationIndex();
        }
    }
}
