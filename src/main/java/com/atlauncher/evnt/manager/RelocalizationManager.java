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
package com.atlauncher.evnt.manager;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import com.atlauncher.evnt.listener.RelocalizationListener;

/**
 * Tells everything that shows text when the user picks another language.
 */
public final class RelocalizationManager {
    private static final List<WeakReference<RelocalizationListener>> listeners = new ArrayList<>();

    /**
     * Tells this listener when the language changes, for as long as something else uses it. It never has to be removed,
     * so a listener that only exists for this, like a lambda, would be gone at once.
     */
    public static synchronized void addListener(RelocalizationListener listener) {
        listeners.removeIf(reference -> reference.get() == null);
        listeners.add(new WeakReference<>(listener));
    }

    /**
     * Every listener is called on its own on Swing's thread, so an error in one doesn't stop the others.
     */
    public static synchronized void post() {
        for (WeakReference<RelocalizationListener> reference : listeners) {
            RelocalizationListener listener = reference.get();

            if (listener != null) {
                SwingUtilities.invokeLater(listener::onRelocalization);
            }
        }
    }
}
