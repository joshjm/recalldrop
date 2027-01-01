package io.github.joshjm.recalldrop;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Consumer;

final class Review {
    private final Ui ui;
    private final Dialog dialog;
    private final Card card;
    private final Settings settings;
    private final CardAudio audio;
    private final ScrollView scroll;
    private final LinearLayout content;
    private final LinearLayout actions;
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

        LinearLayout sheet = ui.column(20);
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
            closed.run();
        });
    }

    void show() {
        int width = ui.context.getResources().getDisplayMetrics().widthPixels;
        dialog.getWindow().setLayout(Math.min(width - ui.dp(32), ui.dp(420)), -2);
        dialog.show();
        render(false);
        monitor();
    }

    private void monitor() {
        if (!dialog.isShowing()) return;
        if (settings.interrupted()) dismiss();
        else handler.postDelayed(this::monitor, 500);
    }

    private void render(boolean answer) {
        audio.stop();
        content.removeAllViews();
        actions.removeAllViews();
        Card.Face face = Card.face(answer ? card.back() : card.front());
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
        if (!face.sounds().isEmpty()) {
            ui.add(content, ui.button("Replay", false, () -> audio.play(face.sounds())), 12);
            audioStatus.setVisibility(View.GONE);
            ui.add(content, audioStatus, 4);
            if (settings.autoplay()) audio.play(face.sounds());
        }
        if (answer) {
            for (int i = 0; i < 4; i += 2) {
                LinearLayout pair = ui.row();
                for (int j = i; j < i + 2; j++) {
                    int ease = j + 1;
                    ui.share(pair, ui.button(Card.GRADES[j], ease == 3, () -> submit(ease)));
                }
                actions.addView(pair);
            }
            actions.addView(ui.button("Skip", false, this::dismiss));
            prompt.announceForAccessibility("Answer: " + prompt.getText());
        } else {
            LinearLayout row = ui.row();
            row.addView(ui.button("Skip", false, this::dismiss));
            ui.share(row, ui.button("Show answer", true, () -> render(true)));
            actions.addView(row);
        }
        scroll.scrollTo(0, 0);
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
