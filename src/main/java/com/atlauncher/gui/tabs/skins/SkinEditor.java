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
package com.atlauncher.gui.tabs.skins;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.stream.Collectors;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.UIManager;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.constants.UIConstants;
import com.atlauncher.gui.components.PrimaryButton;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.managers.LogManager;
import com.atlauncher.skins.Skin;
import com.atlauncher.skins.SkinEffects;
import com.atlauncher.skins.SkinImage;
import com.atlauncher.skins.SkinLibrary;
import com.atlauncher.skins.SkinPainting;
import com.formdev.flatlaf.ui.FlatTextBorder;

/**
 * Changes a skin and what is known about it. It can be painted flat or directly on the player.
 */
public class SkinEditor extends JDialog {
    private enum Tool {
        PENCIL, ERASER, FILL, PICKER, GLOW
    }

    private final SkinLibrary library;
    private final Skin skin;
    private final SkinPainting painting;
    private final SkinView view = new SkinView();
    private final Canvas canvas = new Canvas();
    private final JTextField name = new JTextField(16);
    private final JTextField author = new JTextField(16);
    private final JTextField tags = new JTextField(16);
    private final JTextArea notes = new JTextArea(3, 16);
    private final JCheckBox slim = new JCheckBox(GetText.tr("Slim arms"));
    private final JButton undo = new JButton(GetText.tr("Undo"));
    private final JButton redo = new JButton(GetText.tr("Redo"));
    private final JButton blink = new JButton();
    private final ButtonGroup tools = new ButtonGroup();
    private Tool tool = Tool.PENCIL;
    private Color colour = new Color(0xFF8000);
    private Point last;

    /**
     * Null until it was saved
     */
    private Skin saved;
    private final boolean isCopy;

    /**
     * @param image of the skin, may be 64x32
     * @param isCopy of a skin in the library, so something has to be painted before it can be saved
     */
    public SkinEditor(Window parent, SkinLibrary library, Skin skin, BufferedImage image, boolean isCopy) {
        super(parent, GetText.tr("Edit Skin"), ModalityType.DOCUMENT_MODAL);
        this.library = library;
        this.skin = skin;
        this.isCopy = isCopy;
        painting = new SkinPainting(SkinImage.toModern(image), skin.slim);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        name.setText(skin.name);
        author.setText(skin.author);
        tags.setText(String.join(", ", skin.tags));
        notes.setText(skin.notes);
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);
        slim.setSelected(skin.slim);
        slim.addActionListener(e -> {
            painting.setSlim(slim.isSelected());
            showPainting();
        });

        view.setPainter(this::use);
        view.setPreferredSize(new Dimension(250, 330));
        JPanel left = new JPanel(new BorderLayout(0, 10));
        left.add(view, BorderLayout.CENTER);
        left.add(createDetails(), BorderLayout.SOUTH);

        JPanel right = new JPanel(new BorderLayout(0, 10));
        right.add(createTools(), BorderLayout.NORTH);
        JPanel middle = new JPanel(new GridBagLayout());
        middle.add(canvas);
        right.add(middle, BorderLayout.CENTER);
        right.add(createEffects(), BorderLayout.SOUTH);

        JButton save = new PrimaryButton(GetText.tr("Save"));
        save.addActionListener(e -> save());
        JButton cancel = new JButton(GetText.tr("Cancel"));
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 0));
        buttons.add(save);
        buttons.add(cancel);

        JPanel content = new JPanel(new BorderLayout(20, 12));
        content.setBorder(BorderFactory.createEmptyBorder(15, 15, 12, 15));
        content.add(left, BorderLayout.WEST);
        content.add(right, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);

        addShortcut(KeyEvent.VK_Z, undo);
        addShortcut(KeyEvent.VK_Y, redo);
        showPainting();
        pack();
        setResizable(false);
        setLocationRelativeTo(parent);
    }

    /**
     * Waits until the window is closed
     *
     * @return the skin in the library, or null if nothing was saved
     */
    public Skin edit() {
        setVisible(true);
        return saved;
    }

    private JPanel createDetails() {
        JPanel details = new JPanel(new GridBagLayout());
        addDetail(details, 0, GetText.tr("Name"), name);
        addDetail(details, 1, GetText.tr("Author"), author);
        tags.putClientProperty("JTextField.placeholderText", GetText.tr("Winter, knight"));
        addDetail(details, 2, GetText.tr("Tags"), tags);
        addDetail(details, 3, GetText.tr("Notes"), notes);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = 4;
        gbc.anchor = GridBagConstraints.LINE_START;
        details.add(slim, gbc);
        return details;
    }

    private static void addDetail(JPanel details, int row, String text, JComponent field) {
        JLabel label = new JLabel(text);
        label.setLabelFor(field);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = row;
        gbc.insets = new java.awt.Insets(0, 0, 6, 10);
        gbc.anchor = GridBagConstraints.FIRST_LINE_START;
        details.add(label, gbc);
        gbc.insets = new java.awt.Insets(0, 0, 6, 0);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        if (field instanceof JTextArea) {
            JScrollPane scroller = new JScrollPane(field);
            // the theme gives scroll panes none, but here it is a field like the others
            scroller.setBorder(new FlatTextBorder());
            field.setBackground(UIManager.getColor("TextField.background"));
            details.add(scroller, gbc);
        } else {
            details.add(field, gbc);
        }
    }

    private JPanel createTools() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        addTool(row, Tool.PENCIL, GetText.tr("Pencil"), GetText.tr("Paints single pixels, also on the player."));
        addTool(row, Tool.ERASER, GetText.tr("Eraser"), GetText.tr("Makes pixels see-through."));
        addTool(row, Tool.FILL, GetText.tr("Fill"), GetText.tr("Changes everything of the same colour around it."));
        addTool(row, Tool.PICKER, GetText.tr("Pick"), GetText.tr("Takes a colour from the skin."));

        JButton choose = new JButton(GetText.tr("Colour"), new Icon() {
            @Override
            public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
                g.setColor(colour);
                g.fillRect(x, y, 16, 16);
                g.setColor(UIManager.getColor("Component.borderColor"));
                g.drawRect(x, y, 15, 15);
            }

            @Override
            public int getIconWidth() {
                return 16;
            }

            @Override
            public int getIconHeight() {
                return 16;
            }
        });
        choose.addActionListener(e -> {
            Color chosen = JColorChooser.showDialog(this, GetText.tr("Colour"), colour);
            if (chosen != null) {
                colour = chosen;
                repaint();
            }
        });
        row.add(choose);

        undo.addActionListener(e -> {
            painting.undo();
            showPainting();
        });
        redo.addActionListener(e -> {
            painting.redo();
            showPainting();
        });
        row.add(undo);
        row.add(redo);

        JCheckBox outer = new JCheckBox(GetText.tr("Outer layer"), true);
        outer.setToolTipText(GetText.tr("Hats, sleeves and jackets. Hide it to paint what is below."));
        outer.addActionListener(e -> view.setOuterLayer(outer.isSelected()));
        row.add(outer);
        return row;
    }

    private void addTool(JPanel row, Tool one, String text, String tooltip) {
        JToggleButton button = new JToggleButton(text, one == tool);
        button.setToolTipText(tooltip);
        button.addActionListener(e -> tool = one);
        tools.add(button);
        row.add(button);
    }

    /**
     * For the mod that most players with moving eyes have
     */
    private JPanel createEffects() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        JLabel info = new JLabel(GetText.tr("Seen by players with the mod Entity Texture Features:"));
        info.setForeground(UIManager.getColor("Label.disabledForeground"));
        row.add(info);
        addTool(row, Tool.GLOW, GetText.tr("Glow"),
            GetText.tr("Click a pixel, and everything in its colour glows in the dark. Click again to undo it."));
        JCheckBox night = new JCheckBox(GetText.tr("Night"));
        night.setToolTipText(GetText.tr("Shows what glows."));
        night.addActionListener(e -> view.setNight(night.isSelected()));
        blink.addActionListener(e -> changeBlinking());
        row.add(blink);
        row.add(night);
        return row;
    }

    private void changeBlinking() {
        if (!SkinEffects.getBlinking(painting.getImage()).isEmpty()) {
            painting.begin();
            SkinEffects.removeBlinking(painting.getImage());
            showPainting();
            return;
        }

        String[] rows = { "2", "3", "4", "5", "6", "7", "8" };
        javax.swing.JComboBox<String> row = new javax.swing.JComboBox<>(rows);
        row.setSelectedItem("5");
        javax.swing.JComboBox<String> height = new javax.swing.JComboBox<>(new String[] { "1", "2" });
        JPanel question = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = UIConstants.FIELD_INSETS;
        gbc.anchor = GridBagConstraints.LINE_START;
        question.add(new JLabel(GetText.tr("Row of the eyes, from the top of the face")), gbc);
        question.add(row, gbc);
        gbc.gridy = 1;
        question.add(new JLabel(GetText.tr("Height of the eyes in pixels")), gbc);
        question.add(height, gbc);
        if (DialogManager.okCancelDialog().setParent(this).setTitle(GetText.tr("Blinking Eyes")).setContent(question)
            .show() == DialogManager.OK_OPTION) {
            painting.begin();
            SkinEffects.addBlinking(painting.getImage(), row.getSelectedIndex() + 2, height.getSelectedIndex() + 1);
            showPainting();
        }
    }

    private void addShortcut(int key, JButton button) {
        KeyStroke stroke = KeyStroke.getKeyStroke(key, getToolkit().getMenuShortcutKeyMask());
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(stroke, button);
        getRootPane().getActionMap().put(button, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                button.doClick();
            }
        });
    }

    /**
     * @param place of the pixel, or null when the mouse was released
     */
    private void use(Point place) {
        if (place == null) {
            last = null;
            return;
        }
        if (!painting.isUsed(place.x, place.y)) {
            return;
        }

        boolean isNew = last == null;
        int old = painting.getImage().getRGB(place.x, place.y);
        switch (tool) {
            case PICKER:
                if (old >>> 24 != 0) {
                    colour = new Color(old);
                    repaint();
                }
                last = place;
                return;
            case FILL:
                if (isNew) {
                    painting.begin();
                    painting.fill(place.x, place.y, colour.getRGB());
                }
                break;
            case GLOW:
                if (isNew && old >>> 24 != 0) {
                    painting.begin();
                    SkinEffects.toggleGlow(painting.getImage(), old);
                }
                break;
            default:
                if (isNew) {
                    painting.begin();
                }
                painting.setPixel(place.x, place.y, tool == Tool.ERASER ? 0 : colour.getRGB());
        }
        last = place;
        showPainting();
    }

    private void showPainting() {
        view.setSkin(painting.getImage(), slim.isSelected());
        undo.setEnabled(painting.canUndo());
        redo.setEnabled(painting.canRedo());
        blink.setText(SkinEffects.getBlinking(painting.getImage()).isEmpty() ? GetText.tr("Blinking Eyes")
            : GetText.tr("Stop Blinking"));
        canvas.repaint();
    }

    private void save() {
        skin.name = name.getText().trim().isEmpty() ? GetText.tr("Skin") : name.getText().trim();
        skin.author = author.getText().trim().isEmpty() ? null : author.getText().trim();
        skin.notes = notes.getText().trim().isEmpty() ? null : notes.getText().trim();
        skin.tags = Arrays.stream(tags.getText().split(",")).map(String::trim).filter(t -> !t.isEmpty()).distinct()
            .collect(Collectors.toList());
        skin.slim = slim.isSelected();
        try {
            if (skin.id == null) {
                String id = SkinImage.hash(painting.getImage());
                if ((isCopy && !painting.canUndo())
                    || library.getSkins().stream().anyMatch(s -> s.id.equals(id))) {
                    DialogManager.okDialog().setParent(this).setTitle(GetText.tr("Same Skin"))
                        .setContent(GetText.tr("You already have this skin. Paint something on it first."))
                        .setType(DialogManager.INFO).show();
                    return;
                }
                saved = library.add(SkinImage.write(painting.getImage()), skin);
            } else if (painting.canUndo()) {
                saved = library.replace(skin, SkinImage.write(painting.getImage()));
            } else {
                // only the details, so an old skin stays 64x32
                library.save();
                saved = skin;
            }
            dispose();
        } catch (IOException e) {
            LogManager.logStackTrace("Couldn't save the skin", e);
            DialogManager.okDialog().setParent(this).setTitle(GetText.tr("Skin Not Saved"))
                .setContent(GetText.tr("The skin couldn't be saved. Is the disk full?")).setType(DialogManager.ERROR)
                .show();
        }
    }

    /**
     * The skin as it is in the file, 8 times as big
     */
    private class Canvas extends JComponent {
        private static final int ZOOM = 8;

        private Point pointed;

        Canvas() {
            setPreferredSize(new Dimension(64 * ZOOM, 64 * ZOOM));
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.CROSSHAIR_CURSOR));
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    use(toPlace(e));
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    Point from = last;
                    Point to = toPlace(e);
                    if (from != null && (tool == Tool.PENCIL || tool == Tool.ERASER)) {
                        painting.drawLine(from, to, tool == Tool.ERASER ? 0 : colour.getRGB());
                    }
                    use(to);
                    mouseMoved(e);
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    use(null);
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    pointed = toPlace(e);
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    pointed = null;
                    repaint();
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        private Point toPlace(MouseEvent e) {
            return new Point(Math.floorDiv(e.getX(), ZOOM), Math.floorDiv(e.getY(), ZOOM));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g;
            // squares where the skin is see-through, one grey where nothing belongs
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    g2.setColor(!painting.isUsed(x, y) ? UIManager.getColor("Panel.background")
                        : (x + y) % 2 == 0 ? new Color(0x8A8A8A) : new Color(0x767676));
                    g2.fillRect(x * ZOOM, y * ZOOM, ZOOM, ZOOM);
                }
            }
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g2.drawImage(painting.getImage(), 0, 0, getWidth(), getHeight(), null);

            if (pointed != null && painting.isUsed(pointed.x, pointed.y)) {
                g2.setColor(Color.BLACK);
                g2.drawRect(pointed.x * ZOOM - 1, pointed.y * ZOOM - 1, ZOOM + 1, ZOOM + 1);
                g2.setColor(Color.WHITE);
                g2.drawRect(pointed.x * ZOOM, pointed.y * ZOOM, ZOOM - 1, ZOOM - 1);
            }
        }
    }
}
