package io.github.joshjm.recalldrop;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

final class Review {
    private final Ui ui;
    private final Dialog dialog;
    private final Card card;
    private final Settings settings;
    private final CardAudio audio;
    private final ScrollView scroll;
    private final LinearLayout content;
    private final LinearLayout media;
    private final LinearLayout actions;
    private final LinearLayout sheet;
    private final boolean wide;
    private CardWebView web;
    private int generation;
    private final TextView audioStatus;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long started = SystemClock.elapsedRealtime();
    private final Consumer<String> error;
    private boolean graded;

    Review(Context context, Card card, boolean overlay, Runnable closed, Consumer<String> error) {
        this.card = card;
        this.error = error;
        settings = new Settings(context);
        ui = new Ui(context);
        dialog = new Dialog(context, com.google.android.material.R.style.Theme_Material3_DayNight_Dialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window window = dialog.getWindow();
        if (overlay) window.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(0.40f);
        window.setGravity(Gravity.CENTER);
        dialog.setCanceledOnTouchOutside(true);

        Configuration configuration = context.getResources().getConfiguration();
        wide = configuration.screenHeightDp < 520 && configuration.screenWidthDp >= 560;
        sheet = ui.column(wide ? 12 : 20);
        ui.round(sheet, R.color.surface, 26);
        LinearLayout header = ui.row();
        ui.share(header, ui.heading(Card.SOURCES[settings.source()]));
        if (overlay) header.addView(ui.button("Pause", false, () -> {
            settings.setRunning(false);
            dismiss();
        }));
        sheet.addView(header);
        scroll = new ScrollView(context);
        content = ui.column(0);
        scroll.addView(content);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1));
        media = ui.column(0);
        sheet.addView(media);
        audioStatus = ui.text("", 14, R.color.error);
        audioStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        audio = new CardAudio(context, message -> {
            audioStatus.setText(message);
            audioStatus.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
        });
        actions = ui.column(0);
        ui.add(sheet, actions, 12);
        dialog.setContentView(sheet);
        dialog.setOnDismissListener(d -> {
            handler.removeCallbacksAndMessages(null);
            audio.stop();
            destroyWebView();
            closed.run();
        });
    }

    void show() {
        int width = ui.context.getResources().getDisplayMetrics().widthPixels;
        dialog.getWindow().setLayout(Math.min(width - ui.dp(32), ui.dp(wide ? 600 : 420)), -2);
        dialog.show();
        render(false);
        monitor();
    }

    private void monitor() {
        if (!dialog.isShowing()) return;
        if (settings.interrupted()) dismiss();
        else handler.postDelayed(this::monitor, 500);
    }

    private void destroyWebView() {
        if (web != null) {
            sheet.removeView(web);
            web.destroy();
            web = null;
        }
    }

    private void render(boolean answer) {
        int request = ++generation;
        audio.stop();
        content.removeAllViews();
        media.removeAllViews();
        actions.removeAllViews();
        String raw = answer ? card.back() : card.front();
        if (card.ordinal() >= 0) {
            destroyWebView();
            scroll.setVisibility(View.VISIBLE);
            ui.add(content, ui.text("Loading card…", 16, R.color.secondary_text), 12);
            boolean night = (ui.context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            Decks.run(ui.context, db -> CardHtml.prepare(raw, card.css(), card.ordinal(), night), html -> {
                if (request != generation || !dialog.isShowing()) return;
                loadMedia(request, html, html.sounds(), answer);
            }, message -> {
                if (request == generation && dialog.isShowing()) {
                    dismiss();
                    error.accept("Could not render this AnkiDroid card. " + message);
                }
            });
            return;
        }
        Card.Face face = Card.face(raw);
        if (answer) {
            String question = Card.face(card.front()).text();
            if (!question.isEmpty()) {
                TextView reminder = ui.text(question, 16, R.color.secondary_text);
                reminder.setMaxLines(2);
                reminder.setEllipsize(android.text.TextUtils.TruncateAt.END);
                ui.add(content, reminder, 12);
            }
            ui.add(content, ui.heading("Answer"), 18);
        }
        TextView prompt = ui.text(face.text().isEmpty() ? (face.sounds().isEmpty()
                ? "No text on this side" : "Listen to the audio") : face.text(), 24, R.color.ink);
        prompt.setTextIsSelectable(true);
        ui.add(content, prompt, 12);
        if (answer) prompt.announceForAccessibility("Answer: " + prompt.getText());
        loadMedia(request, null, face.sounds(), answer);
        scroll.scrollTo(0, 0);
    }

    private void loadMedia(int request, CardHtml html, List<String> sounds, boolean answer) {
        Set<String> names = new HashSet<>(sounds);
        if (html != null) names.addAll(html.images().values());
        String tree = settings.media();
        if (tree == null || names.isEmpty()) {
            present(request, html, sounds, answer, Collections.emptyMap(),
                    names.isEmpty() ? null : "Link your media folder for sound and images.");
            return;
        }
        Decks.run(ui.context, db -> MediaFolder.find(ui.context.getContentResolver(), tree, names), files -> {
            names.removeAll(files.keySet());
            present(request, html, sounds, answer, files, names.isEmpty() ? null : "Missing file: " + names.iterator().next());
        }, message -> present(request, html, sounds, answer, Collections.emptyMap(), "Cannot read this media folder."));
    }

    private void present(int request, CardHtml html, List<String> sounds, boolean answer,
                         Map<String, Uri> files, String problem) {
        if (request != generation || !dialog.isShowing()) return;
        if (html != null) {
            if (WebView.getCurrentWebViewPackage() == null) {
                dismiss();
                error.accept("Enable Android System WebView to display AnkiDroid cards.");
                return;
            }
            scroll.setVisibility(View.GONE);
            web = new CardWebView(ui.context);
            web.setMinimumHeight(ui.dp(80));
            sheet.addView(web, 1, new LinearLayout.LayoutParams(-1, ui.dp(150), 1));
            web.show(html, files, () -> {
                if (request == generation && dialog.isShowing()) linkMedia("Cannot display an image. Check the file and folder.");
            });
        }
        List<String> available = new ArrayList<>(sounds);
        available.retainAll(files.keySet());
        if (!available.isEmpty()) {
            ui.add(media, ui.button("Replay", false, () -> audio.play(available, files)), 8);
            audioStatus.setVisibility(View.GONE);
            ui.add(media, audioStatus, 4);
            if (settings.autoplay()) audio.play(available, files);
        }
        if (problem != null) linkMedia(problem);
        if (answer) {
            int columns = wide ? 4 : 2;
            for (int i = 0; i < 4; i += columns) {
                LinearLayout row = ui.row();
                for (int j = i; j < i + columns; j++) {
                    int ease = j + 1;
                    ui.share(row, ui.button(Card.GRADES[j], ease == 3, () -> submit(ease)));
                }
                if (wide) ui.share(row, ui.button("Skip", false, this::dismiss));
                actions.addView(row);
            }
            if (!wide) actions.addView(ui.button("Skip", false, this::dismiss));
        } else {
            LinearLayout row = ui.row();
            row.addView(ui.button("Skip", false, this::dismiss));
            ui.share(row, ui.button("Show answer", true, () -> render(true)));
            actions.addView(row);
        }
    }

    private void linkMedia(String reason) {
        if (media.findViewWithTag(MainActivity.LINK_MEDIA) != null) return;
        TextView hint = ui.text(reason, 14, R.color.secondary_text);
        hint.setMaxLines(2);
        hint.setEllipsize(android.text.TextUtils.TruncateAt.END);
        hint.setTag(MainActivity.LINK_MEDIA);
        ui.add(media, hint, 8);
        ui.add(media, ui.button("Choose media folder", false, () -> {
            dismiss();
            ui.context.startActivity(new Intent(ui.context, MainActivity.class).setAction(MainActivity.LINK_MEDIA)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        }), 4);
    }

    private void submit(int ease) {
        if (graded || !dialog.isShowing()) return;
        graded = true;
        long elapsed = SystemClock.elapsedRealtime() - started;
        Decks.run(ui.context, db -> db.grade(card, ease, elapsed), saved -> {
            if (!saved) error.accept("Rating not saved. Check the current deck and try again.");
        }, message -> error.accept("Rating not saved. " + message));
        dismiss();
    }

    void dismiss() {
        audio.stop();
        dialog.dismiss();
    }
}
