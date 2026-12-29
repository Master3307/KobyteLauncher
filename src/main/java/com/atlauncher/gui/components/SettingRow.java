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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridBagLayout;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.atlauncher.App;

/**
 * One setting: its name and what it does on the left, its field on the right. Fields that need more space, like those
 * for folders, are below the text.
 */
public class SettingRow extends JPanel {
    /**
     * Wider fields would leave too little space for the text beside them
     */
    private static final int MAX_FIELD_WIDTH = 380;

    private final JLabel title;
    private final TextLines description = new TextLines();
    private String text = "";
    private JPanel fields;
    private boolean isWide;

    /**
     * @param title a label made for a form, like "Theme:", whose tooltip says what the setting does. The row shows that
     *              text all the time, also when the tooltip is changed later.
     */
    public SettingRow(JLabel title) {
        super(new BorderLayout(20, 6));
        setBorder(BorderFactory.createEmptyBorder(8, 5, 8, 5));

        this.title = title;
        title.setIcon(null);
        title.setFont(App.THEME.getBoldFont().deriveFont(14f));
        title.setText(title.getText().replaceAll("\\s*[:?：？]$", ""));
        title.addPropertyChangeListener(JComponent.TOOL_TIP_TEXT_KEY, e -> takeTooltip());
        title.addPropertyChangeListener("enabled", e -> description.setEnabled(title.isEnabled()));
        takeTooltip();

        JPanel texts = new JPanel(new BorderLayout(0, 2));
        texts.add(title, BorderLayout.NORTH);
        texts.add(description, BorderLayout.CENTER);
        // stays at the top beside a high field, like a list
        JPanel top = new JPanel(new BorderLayout());
        top.add(texts, BorderLayout.NORTH);
        add(top, BorderLayout.CENTER);
    }

    /**
     * Settings that don't apply right now are hidden by their label, so that the row doesn't leave a gap
     */
    @Override
    public boolean isVisible() {
        return super.isVisible() && (title == null || title.isVisible());
    }

    /**
     * The first field decides if there is enough space beside the text. Another one, like the sign that something is
     * being checked, goes in front of it.
     */
    public void addField(Component field) {
        if (fields == null) {
            title.setLabelFor(field);
            isWide = field.getPreferredSize().width > MAX_FIELD_WIDTH;
            // the second layout puts the field into the middle of the row's height
            fields = new JPanel(isWide ? new BorderLayout() : new GridBagLayout());
            add(fields, isWide ? BorderLayout.SOUTH : BorderLayout.EAST);
            showDescription();
        }
        fields.add(field, isWide ? BorderLayout.CENTER : null, 0);
    }

    private void takeTooltip() {
        String tooltip = title.getToolTipText();
        if (tooltip != null) {
            text = toPlainText(tooltip);
            showDescription();
            title.setToolTipText(null);
        }
    }

    private void showDescription() {
        description.setText(text, isWide ? 130 : 95);
    }

    /**
     * Tooltips are centred and have line breaks of their own, which don't fit here
     */
    static String toPlainText(String html) {
        return html.replaceAll("(?i)(<br\\s*/?>|\\s)+", " ").replaceAll("(?i)</?(html|p)\\b[^>]*>", "").trim();
    }
}
