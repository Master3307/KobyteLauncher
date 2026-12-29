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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.mini2Dx.gettext.GetText;

/**
 * Tells if a version is in a range, by the rules of the mod loaders: Fabric and Quilt write ">=1.2 <2", Forge and
 * NeoForge write "[1.2,2)" like Maven.
 *
 * What can't be understood counts as fitting. A wrong "fits" ends in the loader's own message when the game starts, a
 * wrong "doesn't fit" would hold back updates for no reason.
 */
public final class VersionRange {
    private static final Pattern FABRIC_PART = Pattern.compile("(>=|<=|>|<|=|~|\\^)?(.+)");
    private static final Pattern MAVEN_PART = Pattern.compile("([\\[(])([^\\[\\]()]*)([])])");
    private static final Pattern TOKEN = Pattern.compile("\\d+|[^\\d.\\-_]+");

    /**
     * The words Maven knows, from old to new. The empty one is the release itself, other words come after all of them.
     */
    private static final List<String> QUALIFIERS = Arrays.asList("alpha", "beta", "milestone", "rc", "snapshot", "",
        "sp");

    /**
     * A range in words, like "1.16.5 or newer, older than 1.17". Parts it can't put in words stay as they are.
     */
    public static String describe(String range) {
        List<String> parts = new ArrayList<>();
        Matcher maven = MAVEN_PART.matcher(range);

        while (maven.find()) {
            String[] limits = maven.group(2).split(",", -1);
            String from = limits[0].trim();
            String to = limits[limits.length - 1].trim();
            List<String> words = new ArrayList<>();
            if (limits.length == 1 || (from.equals(to) && !from.isEmpty())) {
                words.add(from);
            } else {
                if (!from.isEmpty()) {
                    words.add(describe(maven.group(1).equals("[") ? ">=" : ">", from));
                }
                if (!to.isEmpty()) {
                    words.add(describe(maven.group(3).equals("]") ? "<=" : "<", to));
                }
            }
            parts.add(words.isEmpty() ? maven.group() : String.join(", ", words));
        }
        if (!parts.isEmpty()) {
            return String.join(GetText.tr(" or "), parts);
        }

        for (String part : range.trim().split("\\s+")) {
            Matcher fabric = FABRIC_PART.matcher(part);
            // Fabric writes "<1.22-" to also leave out the previews of 1.22
            parts.add(fabric.matches() ? describe(fabric.group(1), fabric.group(2).replaceFirst("-$", "")) : part);
        }
        return String.join(", ", parts);
    }

    private static String describe(String operator, String version) {
        switch (operator == null ? "=" : operator) {
            case ">=":
                // #. {0} is a version
                return GetText.tr("{0} or newer", version);
            case ">":
                // #. {0} is a version
                return GetText.tr("newer than {0}", version);
            case "<=":
                // #. {0} is a version
                return GetText.tr("{0} or older", version);
            case "<":
                // #. {0} is a version
                return GetText.tr("older than {0}", version);
            case "=":
                return version;
            default:
                return operator + version;
        }
    }

    /**
     * @param range conditions with spaces between them, all of them have to be true
     */
    public static boolean fabric(String range, String version) {
        Semantic actual = Semantic.parse(version);
        if (actual == null) {
            return true;
        }

        for (String part : range.trim().split("\\s+")) {
            Matcher matcher = FABRIC_PART.matcher(part);
            if (part.equals("*") || !matcher.matches()) {
                continue;
            }

            String operator = matcher.group(1) == null ? "=" : matcher.group(1);
            // "1.2.x" is every version that starts with 1.2
            String wanted = matcher.group(2).replaceFirst("(\\.[xX*])+$", "");
            boolean anyEnding = !wanted.equals(matcher.group(2));
            Semantic limit = Semantic.parse(wanted);
            if (limit != null && !fits(actual, operator, limit, anyEnding)) {
                return false;
            }
        }

        return true;
    }

    private static boolean fits(Semantic actual, String operator, Semantic limit, boolean anyEnding) {
        int compared = actual.compareTo(limit);

        switch (operator) {
            case ">=":
                return compared >= 0;
            case ">":
                return compared > 0;
            case "<=":
                return compared <= 0;
            case "<":
                return compared < 0;
            case "~":
                return compared >= 0 && actual.startsWith(limit, 2);
            case "^":
                return compared >= 0 && actual.startsWith(limit, 1);
            default:
                return anyEnding ? actual.startsWith(limit, limit.numbers.size()) : compared == 0;
        }
    }

    /**
     * @param range one or more ranges, one of them has to fit. A version without brackets is only a recommendation.
     */
    public static boolean maven(String range, String version) {
        Matcher matcher = MAVEN_PART.matcher(range);
        boolean found = false;

        while (matcher.find()) {
            found = true;
            String[] limits = matcher.group(2).split(",", -1);
            String from = limits[0].trim();
            String to = limits[limits.length - 1].trim();
            int toFrom = from.isEmpty() ? 1 : compareMaven(version, from);
            int toEnd = to.isEmpty() ? -1 : compareMaven(version, to);

            if ((toFrom > 0 || (toFrom == 0 && matcher.group(1).equals("[")))
                && (toEnd < 0 || (toEnd == 0 && matcher.group(3).equals("]")))) {
                return true;
            }
        }

        return !found;
    }

    /**
     * shortcut: Maven also nests the parts behind a dash, which only matters for versions that mix both in odd ways.
     */
    public static int compareMaven(String left, String right) {
        List<String> a = tokens(left);
        List<String> b = tokens(right);

        for (int i = 0; i < Math.max(a.size(), b.size()); i++) {
            int compared = compareTokens(i < a.size() ? a.get(i) : null, i < b.size() ? b.get(i) : null);
            if (compared != 0) {
                return compared;
            }
        }

        return 0;
    }

    private static List<String> tokens(String version) {
        List<String> tokens = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(version.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        return tokens;
    }

    /**
     * A missing part counts as 0 next to a number, and as the release next to a word
     */
    private static int compareTokens(String a, String b) {
        boolean aIsNumber = a != null && Character.isDigit(a.charAt(0));
        boolean bIsNumber = b != null && Character.isDigit(b.charAt(0));

        if ((aIsNumber || a == null) && (bIsNumber || b == null)) {
            return compareNumbers(a == null ? "0" : a, b == null ? "0" : b);
        }
        if (aIsNumber || bIsNumber) {
            return aIsNumber ? 1 : -1;
        }
        return Integer.compare(rank(a), rank(b));
    }

    private static int rank(String word) {
        String known = word == null || word.equals("ga") || word.equals("final") || word.equals("release") ? ""
            : word.equals("a") ? "alpha" : word.equals("b") ? "beta" : word.equals("cr") ? "rc" : word;
        int rank = QUALIFIERS.indexOf(known);
        return rank == -1 ? QUALIFIERS.size() : rank;
    }

    /**
     * Numbers of any length, because some mods use the date and time
     */
    private static int compareNumbers(String a, String b) {
        String left = a.replaceFirst("^0+(?=\\d)", "");
        String right = b.replaceFirst("^0+(?=\\d)", "");
        return left.length() != right.length() ? Integer.compare(left.length(), right.length())
            : left.compareTo(right);
    }

    private VersionRange() {
    }

    /**
     * A version like 1.2.3-beta.4+anything, but with as many numbers as wanted. What follows the plus doesn't count.
     */
    private static final class Semantic implements Comparable<Semantic> {
        private final List<String> numbers;
        /**
         * What follows the dash, null without one. "1.2-" is allowed and older than everything else of 1.2.
         */
        private final String preRelease;

        private Semantic(List<String> numbers, String preRelease) {
            this.numbers = numbers;
            this.preRelease = preRelease;
        }

        private static Semantic parse(String version) {
            String[] parts = version.split("\\+", 2)[0].split("-", 2);
            return parts[0].matches("\\d+(\\.\\d+)*")
                ? new Semantic(Arrays.asList(parts[0].split("\\.")), parts.length == 2 ? parts[1] : null)
                : null;
        }

        private String number(int index) {
            return index < numbers.size() ? numbers.get(index) : "0";
        }

        private boolean startsWith(Semantic other, int length) {
            for (int i = 0; i < length; i++) {
                if (compareNumbers(number(i), other.number(i)) != 0) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public int compareTo(Semantic other) {
            for (int i = 0; i < Math.max(numbers.size(), other.numbers.size()); i++) {
                int compared = compareNumbers(number(i), other.number(i));
                if (compared != 0) {
                    return compared;
                }
            }

            if (preRelease == null || other.preRelease == null) {
                return Boolean.compare(preRelease == null, other.preRelease == null);
            }

            String[] a = preRelease.split("\\.");
            String[] b = other.preRelease.split("\\.");
            for (int i = 0; i < Math.min(a.length, b.length); i++) {
                boolean aIsNumber = a[i].matches("\\d+");
                boolean bIsNumber = b[i].matches("\\d+");
                int compared = aIsNumber && bIsNumber ? compareNumbers(a[i], b[i])
                    : aIsNumber != bIsNumber ? (aIsNumber ? -1 : 1) : a[i].compareTo(b[i]);
                if (compared != 0) {
                    return compared;
                }
            }
            return Integer.compare(a.length, b.length);
        }
    }
}
