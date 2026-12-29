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
package ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JComboBox;
import javax.swing.JTabbedPane;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.fixture.JTabbedPaneFixture;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.atlauncher.data.Language;
import com.atlauncher.evnt.listener.RelocalizationListener;
import com.atlauncher.evnt.manager.RelocalizationManager;

/** The page with the setting is built again in the new language, each time and not only the first. */
public class LanguageUiTest extends AbstractUiTest {
    @Test
    @Tag("ui")
    public void testTheLanguageCanBeChangedMoreThanOnce() {
        AtomicInteger changes = new AtomicInteger();
        RelocalizationListener listener = changes::incrementAndGet;
        RelocalizationManager.addListener(listener);

        JTabbedPaneFixture mainTabs = this.frame.tabbedPane("mainTabs");
        mainTabs.selectTab("Settings");
        Pause.pause(1, TimeUnit.SECONDS);
        String firstTitle = settingsTitle();

        int count = 0;
        for (Locale locale : new Locale[] { Locale.GERMANY, Locale.ENGLISH, Locale.GERMANY, Locale.ENGLISH }) {
            this.frame.comboBox(new GenericTypeMatcher<JComboBox>(JComboBox.class, true) {
                @Override
                protected boolean isMatching(JComboBox box) {
                    // the only list that starts with the languages, and it has to show the one that is used
                    return Locale.ENGLISH.getDisplayName().equals(box.getItemAt(0))
                        && Language.selected.equals(box.getSelectedItem());
                }
            }).selectItem(locale.getDisplayName());
            Pause.pause(1, TimeUnit.SECONDS);

            assertEquals(locale.getDisplayName(), Language.selected);
            assertEquals(++count, changes.get());
            if (locale.equals(Locale.ENGLISH)) {
                assertEquals(firstTitle, settingsTitle());
            } else {
                assertNotEquals(firstTitle, settingsTitle());
            }
        }

        // the manager only keeps listeners that something else uses
        listener.hashCode();
    }

    /** The title of the first page in the settings. */
    private String settingsTitle() {
        return robot().finder().find(new GenericTypeMatcher<JTabbedPane>(JTabbedPane.class, true) {
            @Override
            protected boolean isMatching(JTabbedPane pane) {
                return !"mainTabs".equals(pane.getName());
            }
        }).getTitleAt(0);
    }
}
