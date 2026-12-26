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
package com.atlauncher.gui.tabs;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.event.HyperlinkEvent;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.Constants;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.Contributor;
import com.atlauncher.gui.components.Page;
import com.atlauncher.gui.components.SectionHeader;
import com.atlauncher.gui.panels.HierarchyPanel;
import com.atlauncher.managers.LogManager;
import com.atlauncher.themes.Cube;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.Utils;
import com.atlauncher.viewmodel.base.IAboutTabViewModel;
import com.atlauncher.viewmodel.impl.AboutTabViewModel;
import com.formdev.flatlaf.FlatClientProperties;

/**
 * The about tab displays to the user some basic information in regard to the current state of the launcher, and some
 * other basic diagnostic information to let users more easily report errors.
 */
public class AboutTab extends HierarchyPanel implements Tab {
    private static final int CONTRIBUTORS_PER_ROW = 6;

    private JPanel contributorsPanel;

    private IAboutTabViewModel viewModel;

    public AboutTab() {
        super();
        setLayout(new BoxLayout(this, BoxLayout.LINE_AXIS));
    }

    @Override
    public String getTitle() {
        return GetText.tr("About");
    }

    @Override
    public String getAnalyticsScreenViewName() {
        return "About";
    }

    @Override
    protected void createViewModel() {
        viewModel = new AboutTabViewModel();
    }

    @Override
    protected void onShow() {
        JPanel page = new JPanel();
        page.setLayout(new BoxLayout(page, BoxLayout.PAGE_AXIS));
        // the texts at the end take all the height that is left
        page.setMaximumSize(new Dimension(Page.MAX_WIDTH, Integer.MAX_VALUE));
        page.setAlignmentY(TOP_ALIGNMENT);

        page.add(createHeader());

        page.add(new SectionHeader(GetText.tr("Who makes it")));
        JPanel makers = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        makers.add(createPerson("MrKoby07", "https://github.com/Master3307", "mrkoby07"));
        makers.add(createPerson("Claude AI", "https://claude.com/claude-code", "claude"));
        makers.setMaximumSize(new Dimension(Integer.MAX_VALUE, makers.getPreferredSize().height));
        page.add(makers);

        page.add(new SectionHeader(GetText.tr("ATLauncher contributors")));
        contributorsPanel = new JPanel(new GridLayout(0, CONTRIBUTORS_PER_ROW));
        addDisposable(viewModel.getContributors().subscribe(this::renderAuthors));
        page.add(contributorsPanel);

        page.add(Box.createVerticalStrut(UIConstants.SPACING_XLARGE));

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab(GetText.tr("License"), createTextFile("/LICENSE"));
        // much longer, so it scrolls by itself in the height that the licence needs
        JScrollPane libraries = createScrollPane(createTextFile("/THIRDPARTYLIBRARIES"));
        libraries.setPreferredSize(new Dimension(0, 0));
        tabbedPane.addTab(GetText.tr("Third Party Libraries"), libraries);
        page.add(tabbedPane);

        // fills a large window, and scrolls in a small one, so that the texts always have some height
        JPanel space = new FillingPanel();
        space.setLayout(new BoxLayout(space, BoxLayout.LINE_AXIS));
        space.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        space.add(page);
        JScrollPane scroller = Utils.wrapInVerticalScroller(space, 16);
        scroller.setBorder(BorderFactory.createEmptyBorder());
        add(scroller);
    }

    /**
     * The logo with the version beside it, and the pages of our website that help
     */
    private JPanel createHeader() {
        JLabel name = new JLabel(Constants.LAUNCHER_NAME);
        name.setFont(App.THEME.getTabFont());
        name.setBorder(BorderFactory.createEmptyBorder(0, 3, 0, 0));

        JTextPane info = new JTextPane();
        info.setText(viewModel.getInfo());
        info.setEditable(false);
        info.setFocusable(false);

        JPanel text = new JPanel(new BorderLayout(0, UIConstants.SPACING_SMALL));
        text.add(name, BorderLayout.NORTH);
        text.add(info, BorderLayout.CENTER);

        // this layout puts them into the middle of the row's height
        JPanel buttons = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, UIConstants.SPACING_LARGE, 0, 0);
        buttons.add(createLinkButton(GetText.tr("Documentation"), "/docs"), gbc);
        buttons.add(createLinkButton(GetText.tr("Support"), "/support"), gbc);
        buttons.add(createLinkButton(GetText.tr("Privacy"), "/privacy"), gbc);

        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setBorder(BorderFactory.createEmptyBorder(UIConstants.SPACING_XLARGE, UIConstants.SPACING_LARGE, 0,
            UIConstants.SPACING_LARGE));
        header.add(new JLabel(Cube.getIcon(80)), BorderLayout.WEST);
        header.add(text, BorderLayout.CENTER);
        header.add(buttons, BorderLayout.EAST);
        header.setMaximumSize(new Dimension(Integer.MAX_VALUE, header.getPreferredSize().height));
        return header;
    }

    private static JButton createLinkButton(String text, String path) {
        JButton button = new JButton(text);
        button.addActionListener(e -> OS.openWebBrowser(Constants.LAUNCHER_HOMEPAGE + path));
        return button;
    }

    private static JEditorPane createHtmlPane() {
        JEditorPane pane = new JEditorPane("text/html", "");
        pane.setEditable(false);
        pane.setFocusable(false);
        pane.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                OS.openWebBrowser(e.getURL());
            }
        });
        return pane;
    }

    private static JScrollPane createScrollPane(JEditorPane content) {
        JScrollPane scrollPane = new JScrollPane(content);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        return scrollPane;
    }

    /**
     * @param path of a text file that comes with the launcher
     */
    private static JEditorPane createTextFile(String path) {
        JEditorPane pane = createHtmlPane();
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(App.class.getResourceAsStream(path), StandardCharsets.UTF_8))) {
            pane.setText(new HTMLBuilder().text(reader.lines().collect(Collectors.joining("<br/>"))
                .replace("%YEAR%", new SimpleDateFormat("yyyy").format(new Date()))).build());
        } catch (Exception e) {
            LogManager.logStackTrace(e);
        }
        pane.setCaretPosition(0);
        return pane;
    }

    @Override
    protected void onDestroy() {
        removeAll();

        contributorsPanel = null;
    }

    /**
     * Accepts contributors to render onto the screen.
     *
     * @param contributors contributors to render
     */
    private void renderAuthors(List<Contributor> contributors) {
        contributorsPanel.removeAll();
        for (Contributor contributor : contributors) {
            contributorsPanel.add(createPerson(contributor.name, contributor.url, "contributors/" + contributor.name));
        }
        contributorsPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE,
            contributorsPanel.getPreferredSize().height));
        contributorsPanel.revalidate();
    }

    /**
     * @param picture in the folder of this page. The profile pictures come with the launcher, so that they show at once
     *                and GitHub doesn't learn who opens this page.
     */
    private static JButton createPerson(String name, String url, String picture) {
        JButton button = new JButton(name, Utils.getIconImage("/assets/image/about/" + picture + ".png"));
        button.setHorizontalAlignment(SwingConstants.LEADING);
        button.setIconTextGap(UIConstants.SPACING_XLARGE);
        button.setMargin(new Insets(2, UIConstants.SPACING_LARGE, 2, UIConstants.SPACING_LARGE));
        button.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_BORDERLESS);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(e -> OS.openWebBrowser(url));
        return button;
    }

    private static class FillingPanel extends JPanel implements Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return visible.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent().getHeight() >= getPreferredSize().height;
        }
    }
}
