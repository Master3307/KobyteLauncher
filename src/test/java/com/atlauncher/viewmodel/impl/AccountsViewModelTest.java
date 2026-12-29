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
package com.atlauncher.viewmodel.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import com.atlauncher.data.MicrosoftAccount;
import com.atlauncher.managers.AccountManager;

import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.subjects.BehaviorSubject;

/** The Accounts tab has to follow what happens to the accounts, wherever that comes from. */
public class AccountsViewModelTest {
    /**
     * An account that never asks Microsoft for anything.
     */
    private static MicrosoftAccount account(String name) {
        MicrosoftAccount account = mock(MicrosoftAccount.class);
        account.minecraftUsername = name;
        return account;
    }

    @Test
    public void testTheTabFollowsTheAccounts() throws Exception {
        MicrosoftAccount one = account("one");
        MicrosoftAccount two = account("two");
        BehaviorSubject<List<MicrosoftAccount>> accounts = BehaviorSubject
            .createDefault(Collections.singletonList(one));
        List<String> shown = new ArrayList<>();
        List<MicrosoftAccount> selected = new ArrayList<>();
        AccountsViewModel viewModel = new AccountsViewModel();
        viewModel.onAccountSelected(selected::add);

        Disposable disposable;
        try (MockedStatic<AccountManager> manager = mockStatic(AccountManager.class)) {
            manager.when(AccountManager::getAccounts).thenReturn(accounts.getValue());
            manager.when(AccountManager::getAccountsObservable).thenReturn(accounts);
            disposable = viewModel.onAccountsNamesChanged(names -> shown.add(String.join(" ", names)));
        }
        assertEquals("[one]", shown.toString());
        assertNull(viewModel.getSelectedAccount());

        accounts.onNext(Arrays.asList(one, two));
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals("[one, one two]", shown.toString());
        assertSame(two, viewModel.getSelectedAccount());

        viewModel.updateSkin();
        verify(two).updateSkin();
        assertSame(two, selected.get(0));

        accounts.onNext(Collections.singletonList(one));
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals(0, viewModel.getSelectedIndex());

        disposable.dispose();
        accounts.onNext(Collections.emptyList());
        SwingUtilities.invokeAndWait(() -> {});
        assertEquals(3, shown.size());
    }
}
