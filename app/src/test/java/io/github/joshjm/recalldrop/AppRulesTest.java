package io.github.joshjm.recalldrop;

import org.junit.Test;

import java.util.Set;

import static org.junit.Assert.*;

public class AppRulesTest {
    @Test public void scrollSnoozeIgnoresOldFlingAndRestoresButAcceptsAFreshBurstWithoutDeltas() {
        AppSnooze.Gesture gesture = new AppSnooze.Gesture();
        gesture.settle(1000);
        for (int time = 1050; time <= 2400; time += 90) assertFalse(gesture.accept(time, time, true));
        assertFalse(gesture.accept(3200, 3900, true));
        assertFalse(gesture.accept(4200, 4210, false));
        gesture.settle(4250);
        assertFalse(gesture.accept(4300, 4302, false));
        assertFalse(gesture.accept(4400, 4401, false));
        assertFalse(gesture.accept(5500, 5505, false));
        assertFalse(gesture.accept(5590, 5592, false));
        assertTrue(gesture.accept(5680, 5685, false));
        for (int time = 5770; time < 8800; time += 90) assertTrue(gesture.accept(time, time, false));
        gesture.settle(9000);
        assertTrue(gesture.accept(10_000, 10_001, true));
    }

    @Test public void switchingModesDoesNotMergeTheLists() {
        Set<String> selected = Set.of("feed", "both");
        Set<String> excluded = Set.of("work", "both");
        AppRules global = new AppRules(false, selected, excluded, Set.of());
        AppRules only = new AppRules(true, selected, excluded, Set.of());
        assertTrue(global.allows("other"));
        assertFalse(global.allows("work"));
        assertFalse(global.allows("both"));
        assertTrue(only.allows("both"));
        assertTrue(only.allows("feed"));
        assertFalse(only.allows("other"));
        assertFalse(global.allows(null));
    }

    @Test public void emptyOrEntirelyQuietSelectionNeverAllowsEveryApp() {
        AppRules empty = new AppRules(true, Set.of(), Set.of(), Set.of());
        assertTrue(empty.emptySelection());
        assertFalse(empty.allows("feed"));
        for (boolean only : new boolean[]{false, true}) {
            AppRules rules = new AppRules(only, Set.of("chat"), Set.of(), Set.of("chat"));
            assertFalse(rules.allows("chat"));
            assertEquals(only, rules.emptySelection());
        }
    }

    @Test public void quietDefaultsCanBeEditedWithoutChangingGlobalExclusions() {
        Set<String> apps = AppRules.defaultQuiet("phone");
        AppRules global = new AppRules(false, Set.of(), Set.of("work"), apps);
        assertFalse(global.allows("com.facebook.orca"));
        assertFalse(global.allows("com.whatsapp"));
        assertFalse(global.allows("phone"));
        apps.remove("com.whatsapp");
        assertTrue(global.allows("com.whatsapp"));
        assertFalse(global.allows("work"));
        assertFalse(AppRules.defaultQuiet(null).contains(null));
    }
}
