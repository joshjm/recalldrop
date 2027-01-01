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

    void play(List<String> names, Map<String, Uri> files) {
        stop();
        if (names.isEmpty()) return;
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            status.accept("Media volume is off. Turn it up and tap Replay.");
            return;
        }
        if (settings.interrupted() || audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            status.accept("Audio unavailable right now. Tap Replay to try again.");
            return;
        }
        focused = true;
        status.accept("");
        start(names, files, 0);
    }

    private void start(List<String> names, Map<String, Uri> files, int index) {
        if (index == names.size()) {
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
        stop();
        status.accept("Cannot play " + name + ". Check the file and media folder.");
    }

    void stop() {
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
