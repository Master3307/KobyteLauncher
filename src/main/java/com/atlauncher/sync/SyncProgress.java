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

import java.io.InterruptedIOException;

/**
 * How far a sync is. The sync writes it on its own thread and the window reads it a few times a second, so that many
 * small files don't flood Swing. Both can read and stop it at any time.
 */
public final class SyncProgress {
    public enum Step {
        /**
         * Finds out what has to be copied. The numbers below aren't known yet.
         */
        LOOKING,
        /**
         * Packs and reads one item, which copies nothing.
         */
        PREPARING, UPLOADING, DOWNLOADING
    }

    /**
     * An average over less time than this says little.
     */
    private static final long STEADY_NANOS = 5_000_000_000L;

    private Step step = Step.LOOKING;
    private String key;
    private int number;
    private int count;
    private long total;
    /**
     * The size of all items before this one.
     */
    private long before;
    /**
     * The size of this item. For folders it is only a guess until they are packed.
     */
    private long size;
    private long moved;
    private long startedAt;
    private boolean cancelled;

    /**
     * @param count how many items have to be copied
     * @param total their size in bytes
     */
    synchronized void plan(int count, long total) {
        this.count = count;
        this.total = total;
        startedAt = System.nanoTime();
    }

    /**
     * Goes on to the next item. The one before counts as done, whatever happened to it.
     */
    synchronized void next(String key, long size) {
        before += this.size;
        this.size = size;
        this.key = key;
        moved = 0;
        number++;
        step = Step.PREPARING;
    }

    /**
     * Corrects the size of this item once it is known.
     */
    synchronized void setSize(long size) {
        total += size - this.size;
        this.size = size;
    }

    synchronized void setStep(Step step) {
        this.step = step;
    }

    /**
     * @param moved how much of this item was copied so far. Not how much was added, because the network code may send
     *            something twice.
     * @throws InterruptedIOException if the user stopped the sync, which also ends the upload or download
     */
    synchronized void setMoved(long moved) throws InterruptedIOException {
        this.moved = Math.min(moved, size);
        checkCancelled();
    }

    /**
     * @throws InterruptedIOException if the user stopped the sync
     */
    synchronized void checkCancelled() throws InterruptedIOException {
        if (cancelled) {
            throw new InterruptedIOException("Sync was stopped");
        }
    }

    /**
     * Stops as soon as possible. What is copied already stays, and the next sync goes on from there.
     */
    public synchronized void cancel() {
        cancelled = true;
    }

    public synchronized boolean isCancelled() {
        return cancelled;
    }

    public synchronized Step getStep() {
        return step;
    }

    /**
     * What is copied now, see {@link SyncItem#key}. Null before the first item.
     */
    public synchronized String getKey() {
        return key;
    }

    /**
     * Which item this is, starting with 1.
     */
    public synchronized int getNumber() {
        return number;
    }

    public synchronized int getCount() {
        return count;
    }

    public synchronized long getTotal() {
        return total;
    }

    public synchronized long getDone() {
        return before + moved;
    }

    /**
     * @return -1 while it is too early to tell
     */
    public synchronized long getSecondsLeft() {
        long time = System.nanoTime() - startedAt;
        long done = getDone();
        return count == 0 || done == 0 || time < STEADY_NANOS ? -1
            : Math.round((double) time / done * (total - done) / 1e9);
    }
}
