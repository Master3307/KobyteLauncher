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

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

import com.google.common.base.Suppliers;

/**
 * Finds the newest versions of all mods that work with each other.
 *
 * It starts with the newest version of everything. As long as two mods don't fit, the one that causes it goes back to
 * an older version, in the end to the installed one. Versions are only ever given up, so this always comes to an end,
 * and the result is never worse than what is installed.
 *
 * For another version of Minecraft or the loader the installed file may not work any more. Then a mod can also be left
 * out in the end.
 */
public final class UpdateSolver {
    /**
     * One mod, with the versions it could be updated to
     */
    public static class Row {
        public final String name;
        /**
         * What the installed file contains. Empty if the mod would be new.
         */
        public final List<JarMod> installed;
        /**
         * What the newer files contain, the newest first. Only asked for when needed, because that downloads the
         * file. Null if that fails.
         */
        private final List<? extends Supplier<List<JarMod>>> newer;
        /**
         * Which of the newer ones is used, the number of them for the installed one, and one more if it's left out
         */
        private int chosen = 0;
        /**
         * What this version contains. Null until someone asks, so that all mods can be read at the same time first.
         */
        @Nullable
        private List<JarMod> contents;
        private final boolean canBeLeftOut;
        /**
         * The installed file, only known when looking for another version of Minecraft or the loader
         */
        @Nullable
        Path file;
        /**
         * If Modrinth doesn't know the installed file, and the mod was only found by its name
         */
        public boolean isByName;
        /**
         * Why it isn't the newest version, null if it is
         */
        @Nullable
        public Problem heldBackBy;

        public Row(String name, List<JarMod> installed, List<Supplier<List<JarMod>>> newer) {
            this(name, installed, newer, false);
        }

        public Row(String name, List<JarMod> installed, List<Supplier<List<JarMod>>> newer, boolean canBeLeftOut) {
            this.name = name;
            this.canBeLeftOut = canBeLeftOut;
            this.installed = installed;
            this.newer = newer.stream().map(version -> Suppliers.memoize(version::get)).collect(Collectors.toList());
        }

        /**
         * @return which newer version to use, -1 to leave the mod as it is
         */
        public int getChosen() {
            return isUpdated() ? chosen : -1;
        }

        public boolean isUpdated() {
            getContents();
            return chosen < newer.size();
        }

        /**
         * If no version of the mod fits
         */
        public boolean isLeftOut() {
            getContents();
            return chosen > newer.size();
        }

        private boolean canStepBack() {
            return isUpdated() || (canBeLeftOut && !isLeftOut());
        }

        /**
         * Gets versions ready down to the first one that works, so that they are there when the solver needs them.
         * Changes nothing, because the solver may already be running.
         */
        private void readUntil(Predicate<List<JarMod>> works) {
            for (Supplier<List<JarMod>> version : newer) {
                List<JarMod> read = version.get();
                if (read != null && works.test(read)) {
                    return;
                }
            }
        }

        /**
         * If this version of the file has a mod with this ID
         */
        boolean contains(String id) {
            return has(getContents(), id);
        }

        /**
         * If an older version than the current one, down to the installed one, follows this rule
         */
        private boolean hasOlderFor(JarMod mod, JarMod.Rule rule, Predicate<List<JarMod>> works) {
            for (int i = chosen + 1; i < newer.size(); i++) {
                List<JarMod> older = newer.get(i).get();
                if (older != null && problemWith(mod, rule, older) == null && works.test(older)) {
                    return true;
                }
            }
            return problemWith(mod, rule, installed) == null && works.test(installed);
        }

        private void stepBack(@Nullable Problem reason) {
            chosen++;
            heldBackBy = reason;
            contents = null;
        }

        /**
         * Versions that can't be read are skipped here
         */
        private List<JarMod> getContents() {
            for (; contents == null && chosen < newer.size(); chosen++) {
                contents = newer.get(chosen).get();
                if (contents != null) {
                    return contents;
                }
            }
            if (contents == null) {
                contents = chosen > newer.size() ? Collections.emptyList() : installed;
            }
            return contents;
        }
    }

    /**
     * Two mods that don't work together, or one that needs another one that isn't there
     */
    public static final class Problem {
        public final JarMod mod;
        public final JarMod.Rule rule;
        /**
         * The other mod, null if it is missing
         */
        @Nullable
        public final JarMod other;

        Problem(JarMod mod, JarMod.Rule rule, @Nullable JarMod other) {
            this.mod = mod;
            this.rule = rule;
            this.other = other;
        }

        /**
         * The same for a problem that was there before the updates, even if the versions changed
         */
        String key() {
            return mod.id + (rule.breaks ? " breaks " : " needs ") + rule.id;
        }
    }

    /**
     * Mods that are always there: Minecraft and the loader
     */
    private final List<JarMod> builtIn;
    private final List<Row> rows;
    private final Set<String> knownProblems;

    /**
     * @param rows all mods that are used, also those without an update
     */
    public UpdateSolver(List<JarMod> builtIn, List<Row> rows) {
        this(builtIn, builtIn, rows);
    }

    /**
     * @param before Minecraft and the loader as they are now. What doesn't fit with them but is used anyway is not
     *               looked at again.
     */
    public UpdateSolver(List<JarMod> before, List<JarMod> builtIn, List<Row> rows) {
        this.builtIn = builtIn;
        this.rows = new ArrayList<>(rows);
        this.knownProblems = check(before, Collections.emptySet()).stream().map(Problem::key)
            .collect(Collectors.toCollection(ConcurrentHashMap::newKeySet));
    }

    /**
     * @param findMissing looks for a mod that an update needs and that isn't there, by the row of the update and the
     *                    ID of the missing mod. Null if there is none.
     */
    public void solve(BiFunction<Row, String, Row> findMissing) {
        Set<String> searched = new HashSet<>();

        while (true) {
            Problem problem = check(updatedRows()).stream().filter(p -> !knownProblems.contains(p.key())).findFirst()
                .orElse(null);
            if (problem == null) {
                break;
            }

            Row owner = rows.stream().filter(row -> row.getContents().contains(problem.mod)).findFirst().orElse(null);
            Row other = rowWith(problem.rule.id);

            if (problem.other == null && other == null && owner != null && owner.isUpdated()
                && isMissing(problem.rule.id) && searched.add(problem.rule.id)) {
                Row found = findMissing.apply(owner, problem.rule.id);
                if (found != null && found.isUpdated()) {
                    rows.add(found);
                    continue;
                }
            }

            // the other mod went too far if one of its older versions is fine
            if (other != null && other.canStepBack() && other.hasOlderFor(problem.mod, problem.rule, this::worksHere)) {
                other.stepBack(problem);
            } else if (owner != null && owner.canStepBack()) {
                owner.stepBack(problem);
            } else if (other != null && other.canStepBack()) {
                other.stepBack(problem);
            } else {
                // nothing left to change, so don't look at it again
                knownProblems.add(problem.key());
            }
        }

        removeUnneeded();
    }

    /**
     * A mod may have been added for an update that was given up later
     */
    private void removeUnneeded() {
        for (Row row : new ArrayList<>(rows)) {
            if (row.installed.isEmpty() && row.isUpdated()) {
                Set<Row> without = updatedRows();
                without.remove(row);
                if (getProblems(without).isEmpty()) {
                    rows.remove(row);
                }
            }
        }
    }

    /**
     * The mods that these need, and those that they need, and so on
     */
    Set<Row> getNeeded(Collection<? extends Row> start) {
        Set<Row> needed = new LinkedHashSet<>();
        Deque<Row> open = new ArrayDeque<>(start);
        while (!open.isEmpty()) {
            open.pop().getContents().stream().filter(mod -> !mod.nested).flatMap(mod -> mod.rules.stream())
                .filter(rule -> !rule.breaks && !rule.optional && !has(builtIn, rule.id))
                .map(rule -> rowWith(rule.id)).filter(row -> row != null && needed.add(row)).forEach(open::push);
        }
        return needed;
    }

    public List<Row> getRows() {
        return rows;
    }

    /**
     * What would no longer work if only these mods were updated. Problems that are there anyway are left out.
     */
    public List<Problem> getProblems(Set<Row> updated) {
        return check(updated).stream().filter(problem -> !knownProblems.contains(problem.key()))
            .collect(Collectors.toList());
    }

    private Set<Row> updatedRows() {
        return rows.stream().filter(row -> row.isUpdated() || row.isLeftOut()).collect(Collectors.toSet());
    }

    private List<Problem> check(Set<Row> updated) {
        return check(builtIn, updated);
    }

    private List<Problem> check(List<JarMod> builtIn, Set<Row> updated) {
        List<JarMod> all = new ArrayList<>(builtIn);
        rows.forEach(row -> all.addAll(updated.contains(row) ? row.getContents() : row.installed));

        // Parts that are packed into a mod are left out by the loader if they don't fit, so only the mods themselves
        // have to
        List<Problem> problems = new ArrayList<>();
        all.stream().filter(mod -> !mod.nested).forEach(mod -> mod.rules.forEach(rule -> {
            Problem problem = problemWith(mod, rule, all);
            if (problem != null) {
                problems.add(problem);
            }
        }));
        return problems;
    }

    /**
     * What doesn't fit together as it is installed now
     */
    List<Problem> getInstalledProblems() {
        return check(Collections.emptySet());
    }

    /**
     * Gets the versions of a mod ready down to the newest one for this Minecraft and loader
     */
    void readAhead(Row row) {
        row.readUntil(this::worksHere);
    }

    /**
     * If these mods accept this version of Minecraft and of the loader
     */
    private boolean worksHere(List<JarMod> mods) {
        return mods.stream().filter(mod -> !mod.nested).allMatch(mod -> mod.rules.stream()
            .filter(rule -> has(builtIn, rule.id)).map(rule -> problemWith(mod, rule, builtIn))
            .allMatch(problem -> problem == null || knownProblems.contains(problem.key())));
    }

    @Nullable
    private static Problem problemWith(JarMod mod, JarMod.Rule rule, List<JarMod> all) {
        List<JarMod> found = all.stream().filter(other -> other.id.equals(rule.id)).collect(Collectors.toList());
        if (found.isEmpty()) {
            return rule.breaks || rule.optional || isUnknownPlatform(rule.id) ? null : new Problem(mod, rule, null);
        }

        // the same part can be packed into several mods, and the loader takes one that fits
        boolean fits = found.stream().anyMatch(other -> rule.contains(other.version) != rule.breaks);
        return fits ? null : new Problem(mod, rule, found.get(0));
    }

    /**
     * Parts of the loader or of Java, which are not in the list of mods and can't be missing
     */
    private static boolean isUnknownPlatform(String id) {
        return id.equals("java") || id.equals("minecraft") || id.equals("forge") || id.equals("neoforge")
            || id.equals("fabricloader") || id.equals("fabric-loader") || id.equals("quilt_loader")
            || id.equals("javafml") || id.equals("mixinextras");
    }

    private boolean isMissing(String id) {
        return rows.stream().noneMatch(row -> has(row.getContents(), id));
    }

    /**
     * The row whose file has this mod, or had it before the update
     */
    @Nullable
    private Row rowWith(String id) {
        return rows.stream().filter(row -> has(row.getContents(), id)).findFirst()
            .orElse(rows.stream().filter(row -> has(row.installed, id)).findFirst().orElse(null));
    }

    private static boolean has(List<JarMod> mods, String id) {
        return mods.stream().anyMatch(mod -> mod.id.equals(id));
    }
}
