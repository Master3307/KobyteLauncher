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

import java.io.IOException;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import com.atlauncher.managers.LogManager;
import com.atlauncher.managers.SyncManager;

import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.subjects.BehaviorSubject;
import io.reactivex.rxjava3.subjects.PublishSubject;

/**
 * Runs one sync at a time beside everything else, so that the launcher stays usable. A game or whatever else changes the
 * files of an instance pauses it: a world that is played while it is copied would be broken on the other computer.
 */
public final class BackgroundSync {
    /**
     * How a sync ended.
     */
    public static final class Result {
        /**
         * What was copied and what wasn't, or null if there was a problem.
         */
        public final SyncRun run;
        public final Exception problem;
        /**
         * If the user stopped it before it was done.
         */
        public final boolean stopped;

        Result(SyncRun run, Exception problem, boolean stopped) {
            this.run = run;
            this.problem = problem;
            this.stopped = stopped;
        }
    }

    /**
     * The owner to pause it with while Minecraft runs.
     */
    public static final Object GAME = "game";

    /**
     * How long closing the launcher waits. What is copied in this time is in its place, the rest was only a temporary
     * file.
     */
    private static final long EXIT_SECONDS = 20;

    /**
     * The sync itself, which the test replaces.
     */
    interface Work {
        SyncRun run(SyncProgress progress) throws IOException;
    }

    static Work work = SyncManager::sync;

    private static final BehaviorSubject<Optional<SyncProgress>> RUNNING = BehaviorSubject
        .createDefault(Optional.empty());
    private static final PublishSubject<Result> RESULTS = PublishSubject.create();

    /**
     * Who needs the files to stay as they are at the moment.
     */
    private static final Set<Object> PAUSED_BY = new HashSet<>();
    private static SyncProgress progress;
    /**
     * If a sync was paused, or should have started meanwhile.
     */
    private static boolean waiting;
    private static boolean stopsOnExit;
    private static volatile Result last;

    private BackgroundSync() {
    }

    /**
     * How far the sync is, or nothing while none runs. Comes on any thread.
     */
    public static Observable<Optional<SyncProgress>> getRunning() {
        return RUNNING;
    }

    public static boolean isRunning() {
        return RUNNING.getValue().isPresent();
    }

    /**
     * Every sync that ended, but not those that are only paused. Comes on any thread.
     */
    public static Observable<Result> getResults() {
        return RESULTS;
    }

    /**
     * @return how the last sync since the start of the launcher ended, or null
     */
    public static Result getLast() {
        return last;
    }

    /**
     * Starts a sync, or does nothing if there is one already. While something needs the files, it waits for that.
     */
    public static synchronized void start() {
        if (progress != null) {
            return;
        }
        if (!PAUSED_BY.isEmpty()) {
            waiting = true;
            return;
        }
        if (!stopsOnExit) {
            stopsOnExit = true;
            Runtime.getRuntime().addShutdownHook(new Thread(BackgroundSync::finish, "sync-exit"));
        }

        waiting = false;
        SyncProgress mine = new SyncProgress();
        progress = mine;
        Thread thread = new Thread(() -> run(mine), "sync");
        thread.start();
        RUNNING.onNext(Optional.of(mine));
    }

    private static void run(SyncProgress mine) {
        Result result = null;
        try {
            result = new Result(work.run(mine), null, mine.isCancelled());
        } catch (Exception e) {
            LogManager.logStackTrace("Sync failed", e, false);
            result = new Result(null, e, false);
            forgetIfSignedOut(e);
        } finally {
            boolean isDone;
            synchronized (BackgroundSync.class) {
                isDone = !waiting && result != null;
                last = isDone ? result : last;
                progress = null;
                RUNNING.onNext(Optional.empty());
                BackgroundSync.class.notifyAll();
                // whoever paused it can be done already
                startAgain();
            }
            if (isDone) {
                RESULTS.onNext(result);
            }
        }
    }

    /**
     * Turns sync off here too, if this computer was removed on another one or the account is gone.
     */
    private static void forgetIfSignedOut(Exception problem) {
        if (problem instanceof SyncApi.SyncException && ((SyncApi.SyncException) problem).isSignedOut()) {
            try {
                SyncManager.disconnect();
            } catch (IOException e) {
                LogManager.logStackTrace("Failed to save the sync settings", e);
            }
        }
    }

    /**
     * Stops the sync. The next one goes on from there.
     */
    public static synchronized void stop() {
        waiting = false;
        if (progress != null) {
            progress.cancel();
        }
    }

    /**
     * Stops the sync until {@link #resume} is called, and waits until it doesn't touch any file. Never call it on Swing's
     * thread.
     *
     * @param owner who needs it, the same as for resume
     * @throws InterruptedException if the user didn't want to wait. The sync isn't paused then.
     */
    public static synchronized void pause(Object owner) throws InterruptedException {
        PAUSED_BY.add(owner);
        if (progress == null) {
            return;
        }

        // one that the user has stopped doesn't start again
        waiting |= !progress.isCancelled();
        progress.cancel();
        try {
            while (progress != null) {
                BackgroundSync.class.wait();
            }
        } catch (InterruptedException e) {
            resume(owner);
            throw e;
        }
    }

    /**
     * Goes on with a sync that was paused, once nobody needs the files any more. Does nothing if this owner didn't pause
     * it.
     */
    public static synchronized void resume(Object owner) {
        if (PAUSED_BY.remove(owner)) {
            startAgain();
        }
    }

    private static synchronized void startAgain() {
        if (waiting && PAUSED_BY.isEmpty()) {
            start();
        }
    }

    /**
     * Gives a sync the time to put what it has downloaded in its place, when the launcher closes.
     */
    private static synchronized void finish() {
        stop();
        PAUSED_BY.add(BackgroundSync.class);
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(EXIT_SECONDS);
        try {
            while (progress != null && System.nanoTime() < end) {
                BackgroundSync.class.wait(100);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
