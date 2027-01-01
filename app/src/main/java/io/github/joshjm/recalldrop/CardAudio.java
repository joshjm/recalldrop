package io.github.joshjm.recalldrop;

import android.content.Context;
import android.database.Cursor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class CardAudio {
    private final Context context;
    private final Settings settings;
    private final AudioManager audio;
    private final Consumer<String> status;
    private final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
    private final AudioFocusRequest focus;
    private MediaPlayer player;
    private int generation;
    private boolean focused;

    CardAudio(Context context, Consumer<String> status) {
        this.context = context;
        this.status = status;
        settings = new Settings(context);
        audio = context.getSystemService(AudioManager.class);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(change -> {
                    if (change < 0) stop();
                }).build();
    }

    private List<Uri> resolve(Uri tree, List<String> names) {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
        String[] columns = {DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_DOCUMENT_ID};
        Map<String, Uri> files = new HashMap<>();
        try (Cursor cursor = context.getContentResolver().query(children, columns, null, null, null)) {
            if (cursor == null) throw new IllegalStateException("Cannot open folder");
            while (cursor.moveToNext()) {
                String name = cursor.getString(0);
                if (names.contains(name)) {
                    files.put(name, DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(1)));
                    if (files.size() == names.size()) break;
                }
            }
        }
        List<Uri> clips = new ArrayList<>();
        for (String name : names) clips.add(files.get(name));
        return clips;
    }

    void play(List<String> names) {
        stop();
        if (names.isEmpty()) return;
        String tree = settings.media();
        if (tree == null) {
            status.accept("Choose an audio folder in RecallDrop to play " + names.get(0));
            return;
        }
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            status.accept("Media volume is off. Turn it up and tap Replay.");
            return;
        }
        int request = generation;
        status.accept("Loading audio…");
        Decks.run(context, db -> resolve(Uri.parse(tree), names), clips -> {
            if (request != generation) return;
            if (settings.interrupted() || audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                status.accept("Audio unavailable right now. Tap Replay to try again.");
                return;
            }
            focused = true;
            status.accept("");
            start(names, clips, 0);
        }, error -> {
            if (request == generation) status.accept("Cannot read audio. Choose the folder again in RecallDrop.");
        });
    }

    private void start(List<String> names, List<Uri> clips, int index) {
        while (index < clips.size() && clips.get(index) == null) {
            status.accept("Missing audio: " + names.get(index++));
        }
        if (index == clips.size()) {
            stop();
            return;
        }
        int current = index;
        player = new MediaPlayer();
        player.setAudioAttributes(attributes);
        player.setOnPreparedListener(p -> {
            if (p == player && !settings.interrupted()) p.start();
            else if (p == player) stop();
        });
        player.setOnCompletionListener(p -> {
            if (p != player) return;
            p.release();
            player = null;
            start(names, clips, current + 1);
        });
        player.setOnErrorListener((p, what, extra) -> {
            if (p == player) failed(names.get(current));
            return true;
        });
        try {
            player.setDataSource(context, clips.get(index));
            player.prepareAsync();
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            failed(names.get(index));
        }
    }

    private void failed(String name) {
        stop();
        status.accept("Cannot play " + name + ". Check the file and audio folder.");
    }

    void stop() {
        generation++;
        if (player != null) {
            player.release();
            player = null;
        }
        if (focused) {
            audio.abandonAudioFocusRequest(focus);
            focused = false;
        }
    }
}
