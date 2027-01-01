package io.github.joshjm.recalldrop;

import android.app.Application;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MediaActivity extends Page {
    private MediaModel model;
    private final ActivityResultLauncher<Uri> folder = registerForActivityResult(
            new ActivityResultContracts.OpenDocumentTree(), uri -> {
                if (uri != null) model.link(uri);
            });
    private final ActivityResultLauncher<String[]> deck = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) model.copy(uri);
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page("Audio and images", true);
        model = new ViewModelProvider(this).get(MediaModel.class);
        model.state.observe(this, this::render);
    }

    @Override protected void onResume() {
        super.onResume();
        model.refresh();
    }

    private void render(State state) {
        body.removeAllViews();
        if (state.busy()) body.addView(new ProgressBar(this));
        if (!state.message().isEmpty()) {
            TextView notice = ui.text(state.message(), 16, state.error() ? R.color.error : R.color.ink);
            notice.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            body.addView(notice);
        }
        if (state.busy()) return;
        ui.add(body, ui.heading("Media folder"), 12);
        ui.add(body, ui.text(state.folder(), 16, R.color.ink), 4);
        ui.add(body, ui.text("AnkiDroid → Settings → Advanced → AnkiDroid directory shows the path. "
                + "Don't change it. /storage/emulated/0 or /sdcard means Internal storage. "
                + "Open the folder shown, then collection.media and tap Use this folder. "
                + "If you choose AnkiDroid, RecallDrop checks inside it for collection.media.", 15, R.color.secondary_text), 10);
        ui.add(body, ui.button("Try default AnkiDroid folder", true, () -> pick(true)), 12);
        ui.add(body, ui.button("Choose another folder", false, () -> pick(false)), 4);
        if (settings.media() != null) ui.add(body, ui.button("Unlink folder", false, () -> model.link(null)), 4);

        ui.add(body, ui.heading("Copy from a deck instead"), 22);
        ui.add(body, ui.text("If the path includes Android/data or the folder is hidden, choose the original "
                + ".apkg or export a deck with media in AnkiDroid. Only sounds and pictures are copied. "
                + "Your cards and schedule stay in AnkiDroid.", 15, R.color.secondary_text), 4);
        ui.add(body, ui.button("Copy media from .apkg", true, () -> {
            try {
                deck.launch(new String[]{"*/*"});
            } catch (ActivityNotFoundException e) {
                message("Enable Android Files to select a deck package.");
            }
        }), 12);
        if (state.hasCopies()) {
            ui.add(body, ui.text("Linked files take priority. For missing files, the most recent copy is used.",
                    14, R.color.secondary_text), 8);
            ui.add(body, ui.button("Clear copied media", false, () -> new MaterialAlertDialogBuilder(this)
                    .setTitle("Clear copied media?")
                    .setMessage("Remove all deck media copied into RecallDrop. Linked folders and AnkiDroid are not changed.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Clear", (d, i) -> model.clear()).show()), 8);
        }
    }

    private void pick(boolean useDefault) {
        try {
            folder.launch(useDefault ? MediaFolder.defaultLocation() : null);
        } catch (ActivityNotFoundException e) {
            message("Enable Android Files to choose a media folder.");
        }
    }

    private record State(boolean busy, String message, boolean error, String folder, boolean hasCopies) {}

    public static final class MediaModel extends AndroidViewModel {
        private final MutableLiveData<State> state = new MutableLiveData<>();
        private final ExecutorService worker = Executors.newSingleThreadExecutor();
        private final Settings settings;
        private final ContentResolver resolver;
        private final File root;

        public MediaModel(Application app) {
            super(app);
            settings = new Settings(app);
            resolver = app.getContentResolver();
            root = app.getNoBackupFilesDir();
        }

        private interface Job { String run() throws IOException; }

        private void run(String progress, Job job) {
            if (state.getValue() != null && state.getValue().busy()) return;
            state.setValue(new State(true, progress, false, "", false));
            worker.execute(() -> {
                boolean error = false;
                String message;
                try {
                    message = job.run();
                } catch (IOException | IllegalStateException | IllegalArgumentException | SecurityException
                         | UnsupportedOperationException | android.database.SQLException e) {
                    error = true;
                    message = "Could not finish. " + (e instanceof IOException && e.getMessage() != null
                            ? e.getMessage() : "Check access and choose the folder or deck again.");
                }
                boolean hasCopies;
                try {
                    hasCopies = MediaCopies.batches(root).length > 0;
                } catch (IllegalStateException e) {
                    state.postValue(new State(false, e.getMessage(), true, "Check device storage.", false));
                    return;
                }
                String label = hasCopies ? "Using copied media. Linking a folder is optional."
                        : "Link a folder or copy media from a deck below.";
                if (settings.media() != null) {
                    try {
                        label = "Linked: " + MediaFolder.resolve(resolver, Uri.parse(settings.media())).label();
                    } catch (IllegalStateException | IllegalArgumentException | SecurityException
                             | UnsupportedOperationException | android.database.SQLException e) {
                        label = hasCopies ? "Folder unavailable. Using copied media."
                                : "Folder unavailable. Select it again or copy media from a deck.";
                    }
                }
                state.postValue(new State(false, message, error, label, hasCopies));
            });
        }

        void refresh() {
            State current = state.getValue();
            if (current == null || current.message().isEmpty()) run("Checking access…", () -> {
                MediaCopies.discardInterrupted(root);
                return "";
            });
        }

        void link(Uri uri) {
            run("Checking folder…", () -> {
                String old = settings.media();
                if (uri != null) {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        MediaFolder.resolve(resolver, uri);
                    } catch (IllegalStateException | IllegalArgumentException | SecurityException
                             | UnsupportedOperationException | android.database.SQLException e) {
                        if (!uri.toString().equals(old)) release(uri);
                        throw e;
                    }
                }
                settings.prefs.edit().putString(Settings.MEDIA, uri == null ? null : uri.toString()).apply();
                if (old != null && !Uri.parse(old).equals(uri)) release(Uri.parse(old));
                return uri == null ? "Folder unlinked." : "Folder linked. You can return to your cards.";
            });
        }

        private void release(Uri uri) {
            for (var permission : resolver.getPersistedUriPermissions()) {
                if (permission.getUri().equals(uri) && permission.isReadPermission()) {
                    resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                }
            }
        }

        void copy(Uri uri) {
            run("Copying audio and images… Keep RecallDrop open.", () -> {
                try (InputStream in = resolver.openInputStream(uri)) {
                    if (in == null) throw new IOException("Cannot open this package.");
                    int count = MediaCopies.copy(root, in);
                    return "Copied " + count + (count == 1 ? " media file." : " media files.");
                }
            });
        }

        void clear() {
            run("Clearing copied files…", () -> {
                MediaCopies.clear(root);
                return "Copied media cleared.";
            });
        }

        @Override protected void onCleared() {
            worker.shutdown();
        }
    }
}
