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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import com.atlauncher.compat.UpdateSolver.Row;

public class UpdateSolverTest {
    private static final List<JarMod> MINECRAFT = Collections
        .singletonList(new JarMod("minecraft", "1.21", "Minecraft", false));

    /**
     * @param rules like "needs sodium <2" or "breaks iris *"
     */
    private static List<JarMod> mod(String id, String version, String... rules) {
        JarMod mod = new JarMod(id, version, id, false);
        for (String rule : rules) {
            String[] parts = rule.split(" ", 3);
            mod.rules.add(new JarMod.Rule(parts[1], Collections.singletonList(parts[2]), parts[0].equals("breaks"),
                false, false));
        }
        return Collections.singletonList(mod);
    }

    @SafeVarargs
    private static Row row(List<JarMod> installed, List<JarMod>... newer) {
        List<Supplier<List<JarMod>>> versions = new ArrayList<>();
        Arrays.asList(newer).forEach(version -> versions.add(() -> version));
        return new Row("row", installed, versions);
    }

    private static UpdateSolver solve(Row... rows) {
        UpdateSolver solver = new UpdateSolver(MINECRAFT, Arrays.asList(rows));
        solver.solve((row, id) -> null);
        return solver;
    }

    @Test
    public void testTakesTheNewestWhenEverythingFits() {
        Row a = row(mod("a", "1"), mod("a", "3"), mod("a", "2"));
        Row b = row(mod("b", "1", "needs a >=1"));
        solve(a, b);
        assertEquals(0, a.getChosen());
        assertEquals(-1, b.getChosen());
        assertNull(a.heldBackBy);
    }

    @Test
    public void testHoldsBackWhatAnotherModCantUseYet() {
        Row sodium = row(mod("sodium", "0.5"), mod("sodium", "0.7"), mod("sodium", "0.6"));
        Row iris = row(mod("iris", "1", "needs sodium 0.5.x"), mod("iris", "2", "needs sodium 0.6.x"));
        UpdateSolver solver = solve(sodium, iris);
        assertEquals(1, sodium.getChosen());
        assertEquals("iris", sodium.heldBackBy.mod.id);
        assertEquals(0, iris.getChosen());
        // choosing only one of them would not work, and that has to be said
        assertEquals(1, solver.getProblems(Collections.singleton(sodium)).size());
        assertEquals(0, solver.getProblems(new HashSet<>(Arrays.asList(sodium, iris))).size());
    }

    @Test
    public void testDoesntUpdateToWhatNeedsANewerGameOrBreaks() {
        Row game = row(mod("a", "1"), mod("a", "2", "needs minecraft >=1.22"));
        Row breaks = row(mod("b", "1"), mod("b", "2", "breaks c *"));
        solve(game, breaks, row(mod("c", "1")));
        assertEquals(-1, game.getChosen());
        assertEquals("minecraft", game.heldBackBy.rule.id);
        assertEquals(-1, breaks.getChosen());
    }

    @Test
    public void testAddsWhatAnUpdateNeedsAndDropsItAgain() {
        Row a = row(mod("a", "1"), mod("a", "2", "needs library >=1"));
        UpdateSolver solver = new UpdateSolver(MINECRAFT, Collections.singletonList(a));
        solver.solve((row, id) -> row(Collections.emptyList(), mod("library", "1")));
        assertEquals(0, a.getChosen());
        assertEquals(2, solver.getRows().size());

        // here the update itself is given up later, so nobody needs the library any more
        Row b = row(mod("b", "1"), mod("b", "2", "needs library >=1", "breaks c *"));
        solver = new UpdateSolver(MINECRAFT, Arrays.asList(b, row(mod("c", "1"))));
        solver.solve((row, id) -> row(Collections.emptyList(), mod("library", "1")));
        assertEquals(-1, b.getChosen());
        assertEquals(2, solver.getRows().size());
    }

    @Test
    public void testOldProblemsAndFailedDownloadsDontStopUpdates() {
        Row broken = row(mod("a", "1", "needs gone *"), mod("a", "2", "needs gone *"));
        Row failing = new Row("row", mod("b", "1"),
            Arrays.asList((Supplier<List<JarMod>>) () -> null, () -> mod("b", "2")));
        assertTrue(solve(broken, failing).getProblems(Collections.singleton(broken)).isEmpty());
        assertEquals(0, broken.getChosen());
        assertEquals(1, failing.getChosen());
    }

    @Test
    public void testLeavesOutWhatDoesNotFitTheNewMinecraft() {
        List<JarMod> before = Collections.singletonList(new JarMod("minecraft", "1.20", "Minecraft", false));
        Row stays = leftOutRow(mod("stays", "1", "needs minecraft >=1.20"));
        Row old = leftOutRow(mod("old", "1", "needs minecraft 1.20"));
        Row addon = leftOutRow(mod("addon", "1", "needs old *"));
        Row ported = leftOutRow(mod("ported", "1", "needs minecraft 1.20"), mod("ported", "2", "needs minecraft 1.21"));
        // didn't fit before either, but the user plays with it
        Row forced = leftOutRow(mod("forced", "1", "needs stays >=2"));

        new UpdateSolver(before, MINECRAFT, Arrays.asList(stays, old, addon, ported, forced))
            .solve((row, id) -> null);

        assertFalse(stays.isLeftOut());
        assertTrue(old.isLeftOut());
        assertTrue(addon.isLeftOut());
        assertEquals(0, ported.getChosen());
        assertFalse(forced.isLeftOut());
    }

    @SafeVarargs
    private static Row leftOutRow(List<JarMod> installed, List<JarMod>... newer) {
        List<Supplier<List<JarMod>>> versions = new ArrayList<>();
        Arrays.asList(newer).forEach(version -> versions.add(() -> version));
        return new Row("row", installed, versions, true);
    }

    @Test
    public void testReadsNothingBeforeItIsNeeded() {
        new Row("row", mod("a", "1"), Collections.singletonList(() -> {
            throw new AssertionError("read too early");
        }));
    }

    @Test
    public void testAModWithoutAVersionDoesNotTakeOthersDown() {
        List<JarMod> before = Collections.singletonList(new JarMod("minecraft", "1.22", "Minecraft", false));
        Row api = leftOutRow(mod("api", "9", "needs minecraft 1.22"), mod("api", "5", "needs minecraft 1.21"),
            mod("api", "4", "needs minecraft 1.21"));
        // has nothing for the older Minecraft and needs the newer API, which only the installed one has
        Row stuck = leftOutRow(mod("stuck", "1", "needs api >=9", "needs minecraft 1.22"));
        Row fine = leftOutRow(mod("fine", "2", "needs minecraft 1.22"), mod("fine", "1", "needs api >=5"));

        new UpdateSolver(before, MINECRAFT, Arrays.asList(stuck, api, fine)).solve((row, id) -> null);

        assertTrue(stuck.isLeftOut());
        assertEquals(0, api.getChosen());
        assertEquals(0, fine.getChosen());
    }
}
