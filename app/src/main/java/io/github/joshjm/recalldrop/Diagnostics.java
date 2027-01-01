package io.github.joshjm.recalldrop;

import android.app.Application;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.lifecycle.MutableLiveData;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One process-local recording. File operations are ordered independently of the deck and its preferences. */
final class Diagnostics {
    record State(boolean busy, boolean saved, String message) {}

    private static Diagnostics instance;
    private static Trace trace = Trace.OFF;
    private static boolean connected;

    static Trace trace() { return trace; }

    static void service(boolean bound) {
        connected = bound;
        trace.event(bound ? Trace.Event.SERVICE_CONNECTED : Trace.Event.SERVICE_DISCONNECTED);
    }

    static void settingsChanged(Settings settings) {
        trace.settings(settings, connected);
    }

    static Diagnostics get(Application app) {
        if (instance == null) instance = new Diagnostics(app);
        return instance;
    }

    final MutableLiveData<State> state = new MutableLiveData<>(new State(true, false, "Checking for a log…"));
    private final Application app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Runnable timeout = () -> trace.stop(Trace.Stop.TIME_LIMIT);
    private File file;
    private boolean writeFailed;

    private Diagnostics(Application app) {
        this.app = app;
        io.execute(() -> {
            file = new File(app.getNoBackupFilesDir(), "review-diagnostics.txt");
            status(file.exists() ? "Saved log available. Recording is off." : "No log saved.");
        });
    }

    void start() {
        if (state.getValue().busy() || state.getValue().saved() || trace.active()) return;
        state.setValue(new State(true, false, "Starting…"));
        io.execute(() -> {
            try {
                Files.createFile(file.toPath());
                writeFailed = false;
                main.post(() -> {
                    trace = new Trace(SystemClock::elapsedRealtime, Build.VERSION.SDK_INT, this::append, this::finish);
                    trace.settings(new Settings(app), connected);
                    main.postDelayed(timeout, Trace.DURATION);
                    state.setValue(new State(false, false, "Recording on this device"));
                });
            } catch (IOException | SecurityException e) {
                status("Could not start recording. Check device storage.");
            }
        });
    }

    private void append(String line) {
        io.execute(() -> {
            if (writeFailed) return;
            try {
                Files.write(file.toPath(), line.getBytes(StandardCharsets.US_ASCII), StandardOpenOption.APPEND);
            } catch (IOException | SecurityException e) {
                writeFailed = true;
                main.post(() -> trace.stop(Trace.Stop.USER));
            }
        });
    }

    private void finish(Trace.Stop reason) {
        trace = Trace.OFF;
        main.removeCallbacks(timeout);
        state.setValue(new State(true, false, "Stopping…"));
        io.execute(() -> status(writeFailed ? "Recording stopped. Storage error; the log may be incomplete."
                : switch (reason) {
                    case TIME_LIMIT -> "Stopped after 30 minutes. Log saved.";
                    case SIZE_LIMIT -> "Stopped at the size limit. Log saved.";
                    case USER -> "Recording stopped. Log saved.";
                }));
    }

    void delete() {
        if (state.getValue().busy() || trace.active()) return;
        state.setValue(new State(true, true, "Deleting…"));
        io.execute(() -> {
            try {
                Files.deleteIfExists(file.toPath());
                status("Private log deleted.");
            } catch (IOException | SecurityException e) {
                status("Could not delete the log. Try again.");
            }
        });
    }

    void export(Uri uri) {
        if (trace.active()) return;
        if (uri == null) {
            state.setValue(new State(false, true, "Export canceled. The private log is unchanged."));
            return;
        }
        state.setValue(new State(true, true, "Exporting…"));
        io.execute(() -> {
            try {
                if (file.length() == 0) throw new IOException();
                try (OutputStream out = app.getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) throw new IOException();
                    Files.copy(file.toPath(), out);
                }
                status("Log exported. Review the file before sharing it.");
            } catch (IOException | SecurityException | IllegalStateException | IllegalArgumentException
                     | UnsupportedOperationException e) {
                status("Could not export the log. Choose another location or check storage.");
            }
        });
    }

    private void status(String message) {
        State result = new State(false, file.exists(), message);
        main.post(() -> state.setValue(result));
    }
}
