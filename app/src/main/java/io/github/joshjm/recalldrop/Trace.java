package io.github.joshjm.recalldrop;

import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Main-thread session. Only generated labels, relative durations and counters cross the log boundary. */
final class Trace {
    static final int LIMIT = 512 * 1024;
    static final long DURATION = 30 * 60_000L;
    static final Trace OFF = new Trace();

    enum Stop { USER, TIME_LIMIT, SIZE_LIMIT }
    enum Trigger { TIMER, SCROLL, MANUAL, WHEN_DUE, UNLOCK, NOTIFICATION }
    enum Signal { LIST, PAGE, SELECTION, BROWSER }
    enum Event {
        SERVICE_CONNECTED, SERVICE_DISCONNECTED, NAVIGATION, TIMER_CANCELLED,
        BROWSER_ON, BROWSER_OFF, RAMP_RESET, STALE_LOAD,
        LOADING, DUE, EMPTY, LOAD_FAILED, BLOCKED, WINDOW_FAILED, REVIEW_ACTIVITY, OVERLAY_FALLBACK,
        QUESTION_READY, REVEAL,
        ANSWER_READY, REPLAY, OUTSIDE_IGNORED, DRAG_IGNORED, GRADE_TOUCH_IGNORED, GRADE_SUBMITTED, GRADE_ACKNOWLEDGED,
        GRADE_REJECTED, GRADE_FAILED, NEXT_LOADING, NEXT_DUE, PAGE_BASELINE, VOLUME_DIALOG,
        PANE_CHECK, PANE_TRANSIENT, SHADE_OPEN, SHADE_CLOSED, TRIGGER_DEFERRED, SELECTION_MENU,
        KEYBOARD_SHOWN, KEYBOARD_HIDDEN, KEYBOARD_UNCONFIRMED, SYSTEM_PANE, HOST_RESUMED,
        REMINDER_MUTED, REMINDER_COOLDOWN,
        BELOW_MINIMUM, ALREADY_PROMPTED, REMINDER_UNAVAILABLE, UNLOCK_EXPIRED
    }
    enum Reason {
        ELIGIBLE, PAUSED, SERVICE, NO_FOREGROUND, OWN_APP, SYSTEM, SHADE, APP_RULE, PHONE_PERMISSION,
        KEYBOARD, LOCKED, UNLOCK, CALL, AUDIO_MODE, SETTINGS, INTERRUPTED, APP_PAUSE, SKIP, PAUSE, BACK,
        OTHER_WINDOW, LOADING, REVIEW_OPEN, SCROLL_OFF, APP_SNOOZE, UNVERIFIED,
        OUTSIDE, GRADED, GRADE_REJECTED, GRADE_FAILED, EMPTY, DUPLICATE, LOAD_FAILED, RENDER_FAILED,
        MEDIA_SETTINGS, DISMISSED
    }

    private final LongSupplier clock;
    private final Consumer<String> append;
    private final Consumer<Stop> finished;
    private final long start;
    private boolean active;
    private int bytes;
    private int serial;
    private long sampleStart;
    private int suppressed;
    private int samples;
    private long previousId;
    private int previousOrdinal;
    private boolean hasPrevious;

    private Trace() {
        clock = null;
        append = null;
        finished = null;
        start = 0;
    }

    Trace(LongSupplier clock, int api, Consumer<String> append, Consumer<Stop> finished) {
        this.clock = clock;
        this.append = append;
        this.finished = finished;
        start = clock.getAsLong();
        active = true;
        write("RecallDrop " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ") api=" + api
                + " format=1 time=elapsed_ms run=session_local card=group_position");
    }

    boolean active() { return active; }

    void settings(Settings settings, boolean connected) {
        if (!active) return;
        record("SETTINGS service=" + connected + " running=" + settings.running()
                + " source=" + (settings.source() == Card.ANKI ? "provider" : "local")
                + " timer_s=" + settings.interval(true) + " scrolls=" + settings.interval(false)
                + " when_due=" + settings.whenDue() + " unlock=" + settings.onUnlock()
                + " ramp=" + settings.ramp() + " selected_only=" + settings.prefs.getBoolean(Settings.SELECTED_ONLY, false)
                + " browser_fallback=" + settings.bravePages() + " autoplay=" + settings.autoplay()
                + " pause_media=" + settings.pauseMedia());
    }

    void event(Event event) {
        if (active && ((event != Event.NAVIGATION && event != Event.PAGE_BASELINE && event != Event.SYSTEM_PANE)
                || sample())) record(event.name());
    }

    void browser(boolean matched, boolean exact, long gap) {
        if (!active || (!matched && !sample())) return;
        record("BROWSER_PAIR matched=" + matched + " gap_ms=" + gap
                + (matched ? "" : exact ? " reason=TIMING" : " reason=TYPE"));
    }

    void reset(Reason reason) {
        if (active && sample()) record("RESET reason=" + reason);
    }

    void foreground(Reason reason) {
        if (active) record("FOREGROUND_CHANGED state=" + reason);
    }

    void timer(int seconds) {
        if (active) record("TIMER_ARMED delay_s=" + seconds);
    }

    void settle(long delay) {
        if (active) record("SCROLL_SETTLE wait_ms=" + delay);
    }

    void ignored(Reason reason) {
        if (active && sample()) record("SCROLL_IGNORED reason=" + reason);
    }

    void swipe(Signal signal, ScrollCounter.Decision decision, int count, int threshold,
               int step, int cards, long lag) {
        if (!active || (decision != ScrollCounter.Decision.COUNTED && !sample())) return;
        record("SCROLL signal=" + signal + " result=" + decision + " count=" + count + "/" + threshold
                + " step=" + step + " group=" + cards + " lag_ms=" + lag);
    }

    // Keep high-rate ignored frames from crowding out card and timer events.
    private boolean sample() {
        long elapsed = elapsed();
        if (elapsed - sampleStart >= 1000) {
            sampleStart = elapsed;
            samples = 0;
        }
        if (++samples <= 4) return true;
        suppressed++;
        return false;
    }

    Run begin(Trigger trigger, int limit) {
        Run run = new Run(active ? ++serial : 0, limit);
        if (active) record("TRIGGER run=" + run.id + " via=" + trigger + " group=" + limit);
        return run;
    }

    final class Run {
        private final int id;
        private final int limit;
        private int position;
        private long shown;
        private long ready = -1;

        private Run(int id, int limit) {
            this.id = id;
            this.limit = limit;
        }

        void show(Card card) {
            if (!active) return;
            position++;
            shown = elapsed();
            ready = -1;
            boolean same = hasPrevious && previousId == card.id() && previousOrdinal == card.ordinal();
            previousId = card.id();
            previousOrdinal = card.ordinal();
            hasPrevious = true;
            record(prefix() + "SHOW same_as_previous=" + same);
        }

        void event(Event event) {
            if (!active) return;
            if (event == Event.QUESTION_READY) ready = elapsed();
            record(prefix() + event);
        }

        void dismissed(Reason reason) {
            if (!active) return;
            long time = elapsed();
            record(prefix() + "DISMISS reason=" + reason + " shown_ms=" + (time - shown)
                    + " visible_ms=" + (ready < 0 ? "not_ready" : time - ready));
        }

        private String prefix() {
            return "run=" + id + (position == 0 ? " " : " card=" + position + "/" + limit + " ");
        }
    }

    private long elapsed() { return clock.getAsLong() - start; }

    void checkTime() {
        if (active && elapsed() >= DURATION) stop(Stop.TIME_LIMIT);
    }

    private void record(String message) {
        checkTime();
        if (!active) return;
        if (bytes + message.length() + 128 > LIMIT) {
            stop(Stop.SIZE_LIMIT);
            return;
        }
        if (suppressed > 0) {
            write("SAMPLED skipped=" + suppressed);
            suppressed = 0;
        }
        write(message);
    }

    private void write(String message) {
        String line = "+" + elapsed() + " " + message + "\n";
        bytes += line.length(); // Generated ASCII only.
        append.accept(line);
    }

    void stop(Stop reason) {
        if (!active) return;
        active = false;
        previousId = previousOrdinal = 0;
        hasPrevious = false;
        write("STOP reason=" + reason + " skipped=" + suppressed);
        finished.accept(reason);
    }
}
