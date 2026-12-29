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
package com.atlauncher.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.atlauncher.managers.SyncManager;

import io.reactivex.rxjava3.disposables.Disposable;

/**
 * Starts, stops and pauses a sync that does nothing until it is told to end.
 */
@Timeout(20)
public class BackgroundSyncTest {
    private final Semaphore started = new Semaphore(0);
    private final Semaphore mayEnd = new Semaphore(0);
    private final List<BackgroundSync.Result> results = new CopyOnWriteArrayList<>();
    private final Semaphore ended = new Semaphore(0);
    private Disposable listener;

    @BeforeEach
    public void setUp() {
        listener = BackgroundSync.getResults().subscribe(result -> {
            results.add(result);
            ended.release();
        });
        BackgroundSync.work = progress -> {
            started.release();
            try {
                while (!progress.isCancelled() && !mayEnd.tryAcquire(5, TimeUnit.MILLISECONDS)) {
                    // still copying
                }
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
            return new SyncRun(null, null, null, progress);
        };
    }

    @AfterEach
    public void tearDown() {
        listener.dispose();
        BackgroundSync.work = SyncManager::sync;
    }

    @Test
    public void testOnlyOneRunsAndItCanBeStopped() throws InterruptedException {
        BackgroundSync.start();
        BackgroundSync.start();
        started.acquire();
        assertTrue(BackgroundSync.isRunning());
        BackgroundSync.stop();
        ended.acquire();
        assertFalse(BackgroundSync.isRunning());
        assertTrue(results.get(0).stopped);
        assertEquals(0, started.availablePermits());
    }

    @Test
    public void testAGamePausesItAndItGoesOnAfterwards() throws InterruptedException {
        BackgroundSync.start();
        started.acquire();
        BackgroundSync.pause(BackgroundSync.GAME);
        assertFalse(BackgroundSync.isRunning(), "nothing may be copied once pause() is back");

        // something else needs the files too, and ends first
        BackgroundSync.pause(this);
        BackgroundSync.resume(this);
        BackgroundSync.start();
        assertFalse(BackgroundSync.isRunning());
        assertTrue(results.isEmpty(), "a pause is not the end");

        BackgroundSync.resume(BackgroundSync.GAME);
        started.acquire();
        mayEnd.release();
        ended.acquire();
        assertEquals(1, results.size());
        assertFalse(results.get(0).stopped);
    }

    @Test
    public void testWithoutASyncNothingStartsAfterTheGame() throws InterruptedException {
        BackgroundSync.pause(BackgroundSync.GAME);
        BackgroundSync.resume(BackgroundSync.GAME);
        BackgroundSync.resume("somebody who never paused it");
        assertFalse(BackgroundSync.isRunning());
        assertEquals(0, started.availablePermits());
    }
}
