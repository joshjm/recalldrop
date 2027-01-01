package io.github.joshjm.recalldrop;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static io.github.joshjm.recalldrop.Trace.Event.*;
import static org.junit.Assert.*;

public class TraceTest {
    private long now = 987_654_321;
    private final StringBuilder log = new StringBuilder();
    private final List<Trace.Stop> stops = new ArrayList<>();
    private final Trace trace = new Trace(() -> now, 35, log::append, stops::add);

    @Test public void correlatesGroupsAndRepeatsWithoutRecordingIdentityOrContent() {
        Card card = new Card(4587123, 6345, "secret question", "private answer", 0);
        Trace.Run run = trace.begin(Trace.Trigger.SCROLL, 2);
        run.show(card);
        now += 700;
        run.event(QUESTION_READY);
        now += 125;
        run.dismissed(Trace.Reason.SKIP);
        Trace.Run second = trace.begin(Trace.Trigger.SCROLL, 2);
        second.show(card);
        second.event(GRADE_ACKNOWLEDGED);
        second.show(new Card(card.id(), 6346, card.front(), card.back(), 0));
        second.dismissed(Trace.Reason.SYSTEM);
        String text = log.toString();
        assertTrue(text.contains("+825 run=1 card=1/2 DISMISS reason=SKIP shown_ms=825 visible_ms=125"));
        assertTrue(text.contains("run=2 card=1/2 SHOW same_as_previous=true"));
        assertTrue(text.contains("run=2 card=2/2 SHOW same_as_previous=false"));
        assertTrue(text.contains("visible_ms=not_ready"));
        for (String forbidden : new String[]{"4587123", "6345", "6346", "987654321", "secret", "private"}) {
            assertFalse(text.contains(forbidden));
        }
    }

    @Test public void stopsExactlyAtTimeLimitAndLateCallbacksCannotWrite() {
        Trace.Run run = trace.begin(Trace.Trigger.TIMER, 1);
        now += Trace.DURATION;
        run.event(DUE);
        int end = log.length();
        trace.stop(Trace.Stop.USER);
        run.event(GRADE_ACKNOWLEDGED);
        assertEquals(List.of(Trace.Stop.TIME_LIMIT), stops);
        assertEquals(end, log.length());
        assertFalse(log.toString().contains("DUE"));
    }

    @Test public void samplesFrameFloodButKeepsTheTriggerAndCapsEvenCriticalEvents() {
        for (int i = 0; i < 5000; i++) trace.ignored(Trace.Reason.REVIEW_OPEN);
        trace.begin(Trace.Trigger.SCROLL, 1);
        assertTrue(log.length() < 1000);
        assertTrue(log.toString().contains("TRIGGER"));
        for (int i = 0; i < 50_000; i++) trace.event(SERVICE_CONNECTED);
        assertEquals(List.of(Trace.Stop.SIZE_LIMIT), stops);
        assertTrue(log.toString().getBytes(StandardCharsets.UTF_8).length <= Trace.LIMIT);
    }

    @Test public void recordingCannotChangeScrollDecisionsOrWriteAfterStop() {
        ScrollCounter control = new ScrollCounter();
        ScrollCounter observed = new ScrollCounter();
        control.reset(0);
        observed.reset(0);
        for (int time : new int[]{10, 750, 790, 1370, 1400, 1870, 1980}) {
            assertEquals(control.accept(time, 3, -1),
                    observed.accept(time, 3, -1, false, Trace.Signal.LIST, trace, 2));
            assertEquals(control.delay(time), observed.delay(time));
        }
        assertTrue(log.toString().contains("result=COUNTED count=3/3"));
        assertTrue(log.toString().contains("result=SETTLING"));
        trace.stop(Trace.Stop.USER);
        int end = log.length();
        trace.event(SERVICE_DISCONNECTED);
        assertEquals(end, log.length());
    }

    @Test public void distinguishesBrowserTimingMissesFromUnrelatedUpdates() {
        trace.browser(false, true, 201);
        trace.browser(false, false, 183);
        assertTrue(log.toString().contains("matched=false gap_ms=201 reason=TIMING"));
        assertTrue(log.toString().contains("matched=false gap_ms=183 reason=TYPE"));
    }
}
