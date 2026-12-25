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
package com.atlauncher.network;

import com.atlauncher.network.analytics.AnalyticsEvent;

/**
 * This launcher has no usage statistics. The methods stay, and do nothing, so the many files calling them don't differ
 * from ATLauncher's.
 */
public final class Analytics {
    public static void trackEvent(AnalyticsEvent event) {
    }

    public static void sendScreenView(String title) {
    }

    public static void sendOutboundLink(String url) {
    }

    public static void endSession() {
    }
}
