package io.github.joshjm.recalldrop;

import org.junit.Test;

import static io.github.joshjm.recalldrop.Trace.Trigger.UNLOCK;
import static io.github.joshjm.recalldrop.Trace.Trigger.WHEN_DUE;
import static org.junit.Assert.*;

public class RemindersTest {
    @Test public void existingTriggersWorkAloneAndTheLastTriggerCanBeTurnedOff() {
        assertTrue(Settings.hasTriggers(600, 0, false, false));
        assertTrue(Settings.hasTriggers(0, 5, false, false));
        assertTrue(Settings.hasTriggers(0, 0, true, false));
        assertTrue(Settings.hasTriggers(0, 0, false, true));
        assertFalse(Settings.hasTriggers(0, 0, false, false));
    }

    @Test public void simultaneousTriggersPickOneAndABacklogDoesNotPromptOnEveryCheck() {
        long now = 1_800_000_000_000L;
        var both = new Reminders.Prompt(true, 30_000, 0, 1);
        assertEquals(UNLOCK, both.trigger(200, false, now, 3000));
        var skipped = new Reminders.Prompt(false, 0, now + Reminders.COOLDOWN, 1);
        assertNull(skipped.trigger(200, false, now + 60_000, 63_000));
        assertNull(skipped.trigger(200, false, now + 3_600_000, 3_603_000));
        var unlockedAgain = new Reminders.Prompt(false, 30_000, skipped.nextPrompt(), 1);
        assertNull(unlockedAgain.trigger(200, false, now + 899_999, 3000));
        assertEquals(UNLOCK, unlockedAgain.trigger(200, false, now + 900_000, 3000));
        assertNull(unlockedAgain.trigger(200, false, now + 900_000, 30_000));
    }

    @Test public void aNewBatchStillRespectsQuietTimeAndTheSharedCooldown() {
        var due = new Reminders.Prompt(true, 0, 900_000, 5);
        assertNull(due.trigger(0, false, 900_000, 0));
        assertNull(due.trigger(4, false, 900_000, 0));
        assertNull(due.trigger(5, true, 900_000, 0));
        assertNull(due.trigger(5, false, 899_999, 0));
        assertEquals(WHEN_DUE, due.trigger(5, false, 900_000, 0));
        assertNull(new Reminders.Prompt(false, 1000, 0, 1).trigger(200, true, 1, 1));
    }

    @Test public void quietHoursIncludeStartAndExcludeEndAcrossMidnight() {
        assertFalse(Reminders.quiet(21 * 60 + 59, 22 * 60, 7 * 60));
        assertTrue(Reminders.quiet(22 * 60, 22 * 60, 7 * 60));
        assertTrue(Reminders.quiet(0, 22 * 60, 7 * 60));
        assertFalse(Reminders.quiet(7 * 60, 22 * 60, 7 * 60));
        assertTrue(Reminders.quiet(12 * 60, 9 * 60, 13 * 60));
        assertFalse(Reminders.quiet(13 * 60, 9 * 60, 13 * 60));
    }

    @Test public void ankiCountsSeparateNewLearningAndReviewsAndRejectInconsistentResults() {
        assertEquals(new StudyQueue(15, 2, 2, 11, 0), StudyQueue.anki("[2,2,11]", true, 1, 90, 100_000));
        assertEquals(0, StudyQueue.anki("[0,0,0]", false, 0, 0, 0).ready());
        for (String raw : new String[]{"[null]", "[0,-1,2]", "[0,0]", "[1,2.5,0]", "[0,0,\"4\"]", "not counts"}) {
            assertThrows(IllegalStateException.class, () -> StudyQueue.anki(raw, true, 2, 1, 0));
        }
        assertThrows(IllegalStateException.class, () -> StudyQueue.anki("[1,2,3]", false, 0, 0, 0));
        assertThrows(IllegalStateException.class, () -> StudyQueue.anki("[0,0,0]", true, 0, 9, 0));
    }

    @Test public void onlyIntradayLearningUsesEpochSecondsAndNeverPromptsEarly() {
        long now = 1_800_000_000_000L;
        long future = now / 1000 + 60;
        assertEquals(StudyQueue.local(0, now + 60_000), StudyQueue.anki("[1,0,0]", true, 1, future, now));
        assertEquals(1, StudyQueue.anki("[1,0,0]", true, 1, future, now + 60_000).ready());
        for (int queue : new int[]{0, 2, 3}) {
            assertEquals(1, StudyQueue.anki("[0,1,0]", true, queue, future, now).ready());
        }
    }
}
