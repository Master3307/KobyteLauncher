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

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.skins.SkinEffects;
import com.atlauncher.skins.SkinImage;
import com.atlauncher.skins.SkinModel;

/**
 * A player that can be turned with the mouse or the arrow keys. It only draws again when something moves, and nothing
 * moves while the window is in the background.
 */
public class SkinView extends JComponent {
    private static final int BLINK_EVERY = 4000;

    private final SkinModel model = new SkinModel();
    private final Timer timer = new Timer(40, e -> tick());
    private final long start = System.currentTimeMillis();
    private BufferedImage skin;
    private List<BufferedImage> blinking = new ArrayList<>();
    private BufferedImage shown;
    private Point last;
    private boolean isPainting;
    private Consumer<Point> painter;

    public SkinView() {
        setPreferredSize(new Dimension(260, 400));
        setMinimumSize(new Dimension(160, 240));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFocusable(true);
        setToolTipText(GetText.tr("Drag to turn"));
        getAccessibleContext().setAccessibleName(GetText.tr("Skin"));

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                last = e.getPoint();
                Point place = getPlace(last);
                isPainting = painter != null && place != null && SwingUtilities.isLeftMouseButton(e);
                if (isPainting) {
                    painter.accept(place);
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (isPainting) {
                    Point place = getPlace(e.getPoint());
                    if (place != null) {
                        painter.accept(place);
                    }
                } else if (last != null) {
                    turn((e.getX() - last.x) * 0.012, (e.getY() - last.y) * 0.012);
                }
                last = e.getPoint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (isPainting) {
                    painter.accept(null);
                }
                isPainting = false;
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int code = e.getKeyCode();
                double x = code == KeyEvent.VK_LEFT ? -0.15 : code == KeyEvent.VK_RIGHT ? 0.15 : 0;
                double y = code == KeyEvent.VK_UP ? -0.15 : code == KeyEvent.VK_DOWN ? 0.15 : 0;
                if (x != 0 || y != 0) {
                    turn(x, y);
                    e.consume();
                }
            }
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                updateTimer();
            }
        });
    }

    /**
     * @param painter gets each pixel of the skin the user paints on, and null when the mouse is released
     */
    public void setPainter(Consumer<Point> painter) {
        this.painter = painter;
        setToolTipText(null);
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
    }

    public void setSkin(BufferedImage image, boolean isSlim) {
        skin = SkinImage.toModern(image);
        blinking = SkinEffects.getBlinking(skin);
        model.isSlim = isSlim;
        shown = null;
        updateTimer();
        tick();
    }

    public void setCape(BufferedImage cape) {
        model.setCape(cape);
        repaint();
    }

    public void setAnimation(SkinModel.Animation animation) {
        model.animation = animation;
        updateTimer();
        repaint();
    }

    public void setOuterLayer(boolean isShown) {
        model.hasOuterLayer = isShown;
        repaint();
    }

    public void setNight(boolean isNight) {
        model.isNight = isNight;
        repaint();
    }

    /**
     * Capes are on the back
     */
    public void showBack() {
        model.yaw = Math.PI + 0.5;
        repaint();
    }

    private void turn(double x, double y) {
        model.yaw += x;
        model.pitch = Math.max(-1.4, Math.min(1.4, model.pitch + y));
        repaint();
    }

    private void updateTimer() {
        if (isShowing() && (model.animation != SkinModel.Animation.STANDING || !blinking.isEmpty())) {
            timer.start();
        } else {
            timer.stop();
            model.time = 0;
        }
    }

    private void tick() {
        if (skin == null) {
            return;
        }
        // Linux keeps finished pictures back until something else happens, like a move of the mouse
        Toolkit.getDefaultToolkit().sync();
        long now = System.currentTimeMillis() - start;
        BufferedImage frame = getFrame(now % BLINK_EVERY);
        if (frame != shown) {
            shown = frame;
            model.setSkin(frame, SkinEffects.getGlowing(skin));
            repaint();
        }

        Window window = SwingUtilities.getWindowAncestor(this);
        if (model.animation != SkinModel.Animation.STANDING && window != null && window.isActive()) {
            model.time = now / 1000.0;
            repaint();
        }
    }

    private BufferedImage getFrame(long time) {
        if (blinking.isEmpty() || time > 280) {
            return skin;
        }
        boolean isHalf = blinking.size() > 1 && (time < 80 || time > 200);
        return blinking.get(isHalf ? 0 : blinking.size() - 1);
    }

    private Point getPlace(Point mouse) {
        double scale = getScale((Graphics2D) getGraphics());
        int place = model.getPlace((int) (mouse.x * scale), (int) (mouse.y * scale));
        return place == -1 ? null : new Point(place % 64, place / 64);
    }

    /**
     * How many pixels the screen has for each of ours
     */
    private static double getScale(Graphics2D g) {
        return g == null ? 1 : g.getTransform().getScaleX();
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                @Override
                public AccessibleRole getAccessibleRole() {
                    return AccessibleRole.CANVAS;
                }
            };
        }
        return accessibleContext;
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (skin == null || getWidth() == 0 || getHeight() == 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g;
        double scale = getScale(g2);
        BufferedImage image = model.draw((int) Math.ceil(getWidth() * scale), (int) Math.ceil(getHeight() * scale));
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g2.drawImage(image, 0, 0, getWidth(), getHeight(), null);
    }
}
