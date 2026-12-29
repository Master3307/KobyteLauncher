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
package com.atlauncher.compat;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.NonWritableChannelException;
import java.nio.channels.SeekableByteChannel;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import com.atlauncher.Network;

import okhttp3.Request;
import okhttp3.Response;

/**
 * A file on a server of which only the parts that are read get downloaded.
 *
 * What a mod needs is a small text in a large file, so this makes looking for updates many times faster than downloading
 * every mod.
 */
final class RemoteFile implements SeekableByteChannel {
    private static final int BLOCK = 64 * 1024;
    /**
     * At most as many blocks in one request, for parts that are read as a whole
     */
    private static final int MOST_BLOCKS = 8;

    private final String url;
    private final long size;
    private final Map<Long, byte[]> blocks = new HashMap<>();
    private long position;
    /**
     * The block after those of the last request, and how many those were
     */
    private long next = -1;
    private int count = 1;
    private boolean open = true;

    RemoteFile(String url, long size) {
        this.url = url;
        this.size = size;
    }

    @Override
    public int read(ByteBuffer target) throws IOException {
        if (!open) {
            throw new ClosedChannelException();
        }
        if (position >= size) {
            return -1;
        }

        long index = position / BLOCK;
        byte[] block = blocks.get(index);
        if (block == null) {
            // someone who reads on wants more, so ask for more at once
            count = index == next ? Math.min(MOST_BLOCKS, count * 2) : 1;
            next = index + count;
            byte[] part = download(index * BLOCK, Math.min(size, next * BLOCK));
            for (int from = 0; from < part.length; from += BLOCK) {
                blocks.put(index + from / BLOCK, Arrays.copyOfRange(part, from, Math.min(part.length, from + BLOCK)));
            }
            block = blocks.get(index);
        }

        int start = (int) (position % BLOCK);
        int length = Math.min(target.remaining(), block.length - start);
        target.put(block, start, length);
        position += length;
        return length;
    }

    /**
     * @param end the first byte that isn't needed any more
     */
    private byte[] download(long start, long end) throws IOException {
        Request request = new Request.Builder().url(url).header("Range", "bytes=" + start + "-" + (end - 1)).build();
        try (Response response = Network.CLIENT.newCall(request).execute()) {
            // a server that doesn't know this answers with 200 and the whole file
            if (response.code() != 206 || response.body() == null) {
                throw new IOException("No part of " + url + ", but " + response.code());
            }

            byte[] part = response.body().bytes();
            if (part.length != end - start) {
                throw new IOException("Wrong part of " + url);
            }
            return part;
        }
    }

    @Override
    public long position() {
        return position;
    }

    @Override
    public SeekableByteChannel position(long newPosition) {
        position = newPosition;
        return this;
    }

    @Override
    public long size() {
        return size;
    }

    @Override
    public boolean isOpen() {
        return open;
    }

    @Override
    public void close() {
        open = false;
        blocks.clear();
    }

    @Override
    public int write(ByteBuffer source) {
        throw new NonWritableChannelException();
    }

    @Override
    public SeekableByteChannel truncate(long newSize) {
        throw new NonWritableChannelException();
    }
}
