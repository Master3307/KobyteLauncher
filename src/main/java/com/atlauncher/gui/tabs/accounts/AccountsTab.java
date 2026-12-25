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
package com.atlauncher.gui.tabs.accounts;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.event.ItemEvent;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.event.HyperlinkEvent;

import org.mini2Dx.gettext.GetText;

import com.atlauncher.App;
import com.atlauncher.builders.HTMLBuilder;
import com.atlauncher.constants.UIConstants;
import com.atlauncher.data.MicrosoftAccount;
import com.atlauncher.gui.components.Page;
import com.atlauncher.gui.components.SectionHeader;
import com.atlauncher.gui.components.SettingRow;
import com.atlauncher.gui.dialogs.LoginWithMicrosoftDialog;
import com.atlauncher.gui.dialogs.ProgressDialog;
import com.atlauncher.gui.panels.HierarchyPanel;
import com.atlauncher.gui.tabs.Tab;
import com.atlauncher.managers.DialogManager;
import com.atlauncher.utils.ComboItem;
import com.atlauncher.utils.MicrosoftAuthAPI;
import com.atlauncher.utils.OS;
import com.atlauncher.utils.SkinUtils;
import com.atlauncher.utils.Utils;
import com.atlauncher.viewmodel.base.IAccountsViewModel;
import com.atlauncher.viewmodel.impl.AccountsViewModel;

public class AccountsTab extends HierarchyPanel implements Tab {
    private static final long serialVersionUID = 2493791137600123223L;

    private IAccountsViewModel viewModel;

    private JLabel userSkin;
    private JComboBox<ComboItem<String>> accountsComboBox;
    private JButton loginWithMicrosoftButton;
    private JPanel actions;
    private JPanel refreshRow;

    public AccountsTab() {
        super(new BorderLayout());
    }

    @Override
    protected void onShow() {
        accountsComboBox = new JComboBox<>();
        accountsComboBox.setName("accountsTabAccountsComboBox");
        accountsComboBox.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                viewModel.setSelectedAccount(accountsComboBox.getSelectedIndex());
            }
        });

        // everything that needs an account, so it's hidden without one
        actions = new JPanel();
        actions.setLayout(new BoxLayout(actions, BoxLayout.PAGE_AXIS));
        actions.add(createRow(GetText.tr("Skin"),
            GetText.tr("Upload a new skin, or reload it if the launcher still shows the old one."),
            createButton(GetText.tr("Change Skin"), viewModel::changeSkin),
            createButton(GetText.tr("Reload Skin"), viewModel::updateSkin)));
        actions.add(createRow(GetText.tr("Username"),
            GetText.tr("Loads your name again, for after you changed it."),
            createButton(GetText.tr("Update Username"), viewModel::updateUsername)));
        refreshRow = createRow(GetText.tr("Access Token"),
            GetText.tr("Renews your sign-in, for when Minecraft doesn't accept it anymore."),
            createButton(GetText.tr("Refresh Access Token"), this::refreshAccessToken));
        refreshRow.setVisible(MicrosoftAuthAPI.canSignIn());
        actions.add(refreshRow);
        actions.add(createRow(GetText.tr("Remove"),
            GetText.tr("Removes the account from this launcher. Your Minecraft account stays."),
            createButton(GetText.tr("Delete"), this::deleteAccount)));

        JPanel rows = new JPanel();
        rows.setLayout(new BoxLayout(rows, BoxLayout.PAGE_AXIS));
        rows.add(createRow(GetText.tr("Account"),
            GetText.tr("The account to change here. You pick the one to play with at the bottom."), accountsComboBox));
        rows.add(actions);

        userSkin = new JLabel(SkinUtils.getDefaultSkin());
        userSkin.setVerticalAlignment(SwingConstants.TOP);
        userSkin.setBorder(BorderFactory.createEmptyBorder(UIConstants.SPACING_XLARGE, 30, UIConstants.SPACING_XLARGE,
            40));

        JPanel account = new JPanel(new BorderLayout());
        account.add(userSkin, BorderLayout.WEST);
        // at the top, or the rows would share the height of the skin
        JPanel top = new JPanel(new BorderLayout());
        top.add(rows, BorderLayout.NORTH);
        account.add(top, BorderLayout.CENTER);

        JPanel signIn = new JPanel(new BorderLayout(20, 0));
        signIn.setBorder(BorderFactory.createEmptyBorder(UIConstants.SPACING_LARGE, UIConstants.SPACING_LARGE,
            UIConstants.SPACING_XLARGE, UIConstants.SPACING_LARGE));
        signIn.add(createInfo(), BorderLayout.CENTER);
        loginWithMicrosoftButton = new JButton();
        loginWithMicrosoftButton.setBorderPainted(false);
        loginWithMicrosoftButton.setToolTipText(GetText.tr("Sign In with Microsoft"));
        loginWithMicrosoftButton.setIcon(Utils.getIconImage(
            App.THEME.getResourcePath("image/providers", "sign-in-with-microsoft")));
        loginWithMicrosoftButton.addActionListener(e -> {
            LoginWithMicrosoftDialog loginWithMicrosoftDialog = new LoginWithMicrosoftDialog();
            loginWithMicrosoftDialog.setVisible(true);

            // account was added and is selected by now, so get the skin
            if (loginWithMicrosoftDialog.account != null) {
                viewModel.updateSkin();
            }
        });
        loginWithMicrosoftButton.setVisible(MicrosoftAuthAPI.canSignIn());
        JPanel button = new JPanel(new GridBagLayout());
        button.add(loginWithMicrosoftButton);
        signIn.add(button, BorderLayout.EAST);

        Page page = new Page();
        page.add(new SectionHeader(GetText.tr("Your Accounts")));
        page.add(account);
        page.add(new SectionHeader(GetText.tr("Add An Account")));
        page.add(signIn);
        add(page.inScroller(), BorderLayout.CENTER);

        observe();
    }

    /**
     * @param description what the fields on the right are for
     */
    private static JPanel createRow(String title, String description, JComponent... fields) {
        JLabel label = new JLabel(title);
        label.setToolTipText(description);
        SettingRow row = new SettingRow(label);

        JPanel group = new JPanel(new FlowLayout(FlowLayout.TRAILING, UIConstants.SPACING_LARGE, 0));
        for (JComponent field : fields) {
            group.add(field);
        }
        row.addField(group);
        return row;
    }

    private static JButton createButton(String text, Runnable onClick) {
        JButton button = new JButton(text);
        button.addActionListener(e -> onClick.run());
        return button;
    }

    private static JEditorPane createInfo() {
        JEditorPane info = new JEditorPane("text/html", new HTMLBuilder().text(
            !MicrosoftAuthAPI.canSignIn()
            ? GetText.tr("This is a demo. You can't sign in with Microsoft yet, because Kobyte Launcher needs "
                + "Mojang's approval for that first.<br><br>Until then you can't install or play packs, but you can "
                + "look at all of them and set up servers.")
            : GetText.tr(
                "To play with Kobyte Launcher, " +
                    "you must authenticate with your existing " +
                    "Minecraft/Mojang account. You must own and have paid " +
                    "for the Minecraft Java edition " +
                    "(not the Windows 10 edition) and use the same " +
                    "login here.<br><br>If you don't have an existing " +
                    "account, you can get one " +
                    "<a href=\"https://www.minecraft.net/store/minecraft-java-edition\">by buying " +
                    "Minecraft here</a>. Kobyte Launcher doesn't work with cracked" +
                    " accounts."))
            .build());
        info.setEditable(false);
        info.setFocusable(false);
        info.setOpaque(false);
        info.setBorder(BorderFactory.createEmptyBorder());
        info.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                OS.openWebBrowser(e.getURL());
            }
        });
        return info;
    }

    private void deleteAccount() {
        int ret = DialogManager
            .yesNoDialog()
            .setTitle(GetText.tr("Delete"))
            .setContent(GetText.tr("Are you sure you want " +
                "to delete this account?"))
            .setType(DialogManager.WARNING).show();
        if (ret == DialogManager.YES_OPTION) {
            viewModel.deleteAccount();
        }
    }

    /**
     * Refresh the access token, and react to result
     */
    private void refreshAccessToken() {
        MicrosoftAccount account = viewModel.getSelectedAccount();
        if (account == null) {
            return;
        }

        final ProgressDialog<Boolean> dialog = new ProgressDialog<>(
            GetText.tr("Refreshing Access Token For {0}", account.minecraftUsername),
            0,
            GetText.tr("Refreshing Access Token For {0}", account.minecraftUsername),
            "Aborting refreshing access token for " + account.minecraftUsername);

        dialog.addThread(new Thread(() -> {
            boolean success = viewModel.refreshAccessToken();
            dialog.setReturnValue(success);
            dialog.close();
        }));
        dialog.start();

        boolean success = Boolean.TRUE.equals(dialog.getReturnValue());

        if (success) {
            DialogManager
                .okDialog()
                .setTitle(GetText.tr("Access Token Refreshed"))
                .setContent(
                    GetText.tr("Access token refreshed successfully"))
                .setType(DialogManager.INFO)
                .show();
        } else {
            DialogManager
                .okDialog()
                .setTitle(GetText.tr("Failed To Refresh Access Token"))
                .setContent(GetText.tr("Failed to refresh accessToken. Please login again."))
                .setType(DialogManager.ERROR)
                .show();

            LoginWithMicrosoftDialog loginWithMicrosoftDialog = new LoginWithMicrosoftDialog(account);
            loginWithMicrosoftDialog.setVisible(true);
        }
    }

    /**
     * Start observing state changes from view model
     */
    private void observe() {
        viewModel.onAccountSelected(account -> {
            actions.setVisible(account != null);
            userSkin.setIcon(account == null ? SkinUtils.getDefaultSkin() : account.getMinecraftSkin());
        });
        addDisposable(viewModel.onAccountsNamesChanged(accounts -> {
            // filling the list selects its first entry, so remember what was selected
            int selected = viewModel.getSelectedIndex();
            accountsComboBox.removeAllItems();
            accountsComboBox.addItem(new ComboItem<>(null,
                MicrosoftAuthAPI.canSignIn() ? GetText.tr("Add An Account") : GetText.tr("No Account")));
            for (String account : accounts) {
                accountsComboBox.addItem(new ComboItem<>(null, account));
            }
            accountsComboBox.setSelectedIndex(selected);
        }));
    }

    @Override
    public String getTitle() {
        return GetText.tr("Accounts");
    }

    @Override
    public String getAnalyticsScreenViewName() {
        return "Accounts";
    }

    @Override
    protected void createViewModel() {
        viewModel = new AccountsViewModel();
    }

    @Override
    protected void onDestroy() {
        removeAll();
        userSkin = null;
        accountsComboBox = null;
        loginWithMicrosoftButton = null;
        actions = null;
        refreshRow = null;
    }
}
