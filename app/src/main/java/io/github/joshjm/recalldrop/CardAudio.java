package io.github.joshjm.recalldrop;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class CardAudio {
    private final Context context;
    private final BooleanSupplier allowed;
    private final AudioManager audio;
    private final Consumer<String> status;
    private final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
    private final AudioFocusRequest focus;
    private final boolean holdForReview;
    private MediaPlayer player;
    private boolean focused;
    private boolean requested;
    private boolean closed;

    CardAudio(Context context, BooleanSupplier allowed, Consumer<String> status) {
        this.context = context;
        this.status = status;
        this.allowed = allowed;
        audio = context.getSystemService(AudioManager.class);
        holdForReview = new Settings(context).pauseMedia();
        focus = new AudioFocusRequest.Builder(holdForReview ? AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                : AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(this::focusChanged).build();
    }

    void beginReview() {
        if (holdForReview && allowed.getAsBoolean()) requestFocus();
    }

    private void requestFocus() {
        requested = audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        focused = requested;
    }

    private void focusChanged(int change) {
        if (!requested || closed) return;
        focused = change == AudioManager.AUDIOFOCUS_GAIN;
        if (!focused) {
            stopClip();
            if (change == AudioManager.AUDIOFOCUS_LOSS) releaseFocus();
        }
    }

    void play(List<String> names, Map<String, Uri> files, boolean replay) {
        if (closed || names.isEmpty() || !allowed.getAsBoolean()) return;
        stopClip();
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            status.accept("Media volume is off. Turn it up and tap Replay.");
            return;
        }
        // Don't take focus back from another player automatically after a loss.
        if (!requested && (!holdForReview || replay)) requestFocus();
        if (!focused) {
            status.accept("Audio unavailable right now. Tap Replay to try again.");
            return;
        }
        status.accept("");
        start(names, files, 0);
    }

    private void start(List<String> names, Map<String, Uri> files, int index) {
        if (index == names.size()) {
            stopClip();
            return;
        }
        int current = index;
        player = new MediaPlayer();
        player.setAudioAttributes(attributes);
        player.setOnPreparedListener(p -> {
            if (p == player && focused && allowed.getAsBoolean()) p.start();
            else if (p == player) stopClip();
        });
        player.setOnCompletionListener(p -> {
            if (p != player) return;
            p.release();
            player = null;
            start(names, files, current + 1);
        });
        player.setOnErrorListener((p, what, extra) -> {
            if (p == player) failed(names.get(current));
            return true;
        });
        try {
            player.setDataSource(context, files.get(names.get(index)));
            player.prepareAsync();
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            failed(names.get(index));
        }
    }

    private void failed(String name) {
        stopClip();
        status.accept("Cannot play " + name + ". Check the file and media folder.");
    }

    void stopClip() {
        if (player != null) {
            player.release();
            player = null;
        }
        if (!holdForReview) releaseFocus();
    }

    private void releaseFocus() {
        if (requested) {
            requested = false;
            focused = false;
            audio.abandonAudioFocusRequest(focus);
        }
    }

    void close() {
        closed = true;
        stopClip();
        releaseFocus();
    }
}
