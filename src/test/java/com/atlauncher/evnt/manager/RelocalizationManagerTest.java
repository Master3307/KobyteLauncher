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
package com.atlauncher.evnt.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import com.atlauncher.evnt.listener.RelocalizationListener;

/** Windows that were closed must not stay in memory only because they once listened for a new language. */
public class RelocalizationManagerTest {
    private static class Window implements RelocalizationListener {
        private final AtomicInteger calls;

        Window(AtomicInteger calls) {
            this.calls = calls;
        }

        @Override
        public void onRelocalization() {
            calls.incrementAndGet();
        }
    }

    @Test
    public void testOpenWindowsAreToldAndClosedOnesForgotten() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        Window window = new Window(calls);
        RelocalizationManager.addListener(window);
        WeakReference<Window> closed = new WeakReference<>(window);

        RelocalizationManager.post();
        RelocalizationManager.post();
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals(2, calls.get());

        window = null;
        for (int i = 0; i < 50 && closed.get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }
        assertNull(closed.get());

        RelocalizationManager.post();
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals(2, calls.get());
    }
}
