package io.github.joshjm.recalldrop;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.view.OneShotPreDrawListener;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static io.github.joshjm.recalldrop.Trace.Event;
import static io.github.joshjm.recalldrop.Trace.Reason;

final class Review {
    private static final long LOADING = -1;
    private static final int[] GRADE_TEXT = {R.color.again, R.color.hard, R.color.good, R.color.easy};
    private static final int[] GRADE_FILL = {R.color.again_background, R.color.hard_background,
            R.color.good_background, R.color.easy_background};
    private final Ui ui;
    private final Dialog dialog;
    private final boolean automatic;
    private final BooleanSupplier allowed;
    private final Trace.Run run;
    private Reason dismissal = Reason.DISMISSED;
    private boolean outside;
    private long questionShownAt = LOADING;
    private long revealGuardUntil;
    private Card card;
    private final int deck;
    private final TextView source;
    private final ReviewBurst burst;
    private final Settings settings;
    private final CardAudio audio;
    private final ScrollView scroll;
    private final LinearLayout content;
    private final LinearLayout media;
    private final LinearLayout actions;
    private final LinearLayout sheet;
    private final ImageButton replay;
    private final int width;
    private CardWebView web;
    private int generation;
    private final TextView audioStatus;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long started = SystemClock.elapsedRealtime();
    private final Consumer<String> error;
    private boolean graded;

    static boolean useActivity(String host, boolean pauseMedia, Trace.Trigger trigger) {
        return pauseMedia && "com.reddit.frontpage".equals(host)
                && (trigger == Trace.Trigger.SCROLL || trigger == Trace.Trigger.TIMER || trigger == Trace.Trigger.WHEN_DUE);
    }

    Review(Context context, Card card, Consumer<Boolean> snooze, int limit, Trace.Run run, BooleanSupplier allowed,
           Runnable closed, Consumer<String> error) {
        this.card = card;
        this.error = error;
        automatic = snooze != null;
        this.run = run;
        this.allowed = allowed;
        settings = new Settings(context);
        deck = settings.source();
        burst = new ReviewBurst(limit, card);
        ui = new Ui(context);
        dialog = new Dialog(context, com.google.android.material.R.style.Theme_Material3_DayNight_Dialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window window = dialog.getWindow();
        if (automatic && !(context instanceof ReviewActivity)) {
            window.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY);
        }
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(0.40f);
        window.setGravity(Gravity.CENTER);
        dialog.setCanceledOnTouchOutside(!automatic);

        width = Math.min(context.getResources().getDisplayMetrics().widthPixels - ui.dp(20), ui.dp(640));
        sheet = ui.column(0);
        sheet.setPadding(ui.dp(10), 0, ui.dp(10), ui.dp(10));
        ui.round(sheet, R.color.reviewer, 18);
        LinearLayout header = ui.row();
        source = ui.text(burst.label(Card.SOURCES[deck]), 15, R.color.secondary_text);
        source.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        source.setPaddingRelative(ui.dp(6), 0, 0, 0);
        source.setMaxLines(1);
        source.setEllipsize(TextUtils.TruncateAt.END);
        ui.share(header, source);
        replay = new ImageButton(context, null, android.R.attr.borderlessButtonStyle);
        replay.setImageResource(R.drawable.replay);
        replay.setContentDescription("Replay");
        replay.setTooltipText("Replay");
        header.addView(replay, ui.dp(48), ui.dp(48));
        if (automatic) {
            ImageButton clock = new ImageButton(context, null, android.R.attr.borderlessButtonStyle);
            clock.setImageResource(R.drawable.snooze);
            clock.setContentDescription("Snooze this app");
            clock.setTooltipText("Snooze this app");
            clock.setOnClickListener(v -> snoozeOptions(snooze));
            header.addView(clock, ui.dp(48), ui.dp(48));
        }
        header.addView(headerAction("Skip", () -> dismiss(Reason.SKIP)));
        if (automatic) header.addView(headerAction("Pause", () -> {
            dismissal = Reason.PAUSE;
            settings.setRunning(false);
            dismiss(Reason.PAUSE);
        }));
        sheet.addView(header);
        scroll = new ScrollView(context);
        scroll.setBackgroundResource(R.color.card_background);
        content = ui.column(16);
        content.setGravity(Gravity.CENTER);
        content.setMinimumHeight(ui.dp(128));
        scroll.addView(content);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1));
        media = ui.column(0);
        sheet.addView(media);
        audioStatus = ui.text("", 14, R.color.error);
        audioStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        audio = new CardAudio(context, allowed, message -> {
            audioStatus.setText(message);
            audioStatus.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
        });
        actions = ui.column(0);
        ui.add(sheet, actions, 10);
        FrameLayout panel = new FrameLayout(context);
        panel.addView(sheet, -1, -2);
        dialog.setContentView(panel);
        if (automatic || Diagnostics.trace().active()) guardOutsideTaps(window);
        dialog.setOnCancelListener(d -> dismissal = outside ? Reason.OUTSIDE : Reason.BACK);
        dialog.setOnDismissListener(d -> {
            markReviewed(false);
            run.dismissed(dismissal);
            generation++;
            handler.removeCallbacksAndMessages(null);
            audio.close();
            destroyWebView();
            closed.run();
        });
    }

    private void snoozeOptions(Consumer<Boolean> snooze) {
        audio.stopClip();
        FrameLayout panel = (FrameLayout) sheet.getParent();
        ScrollView options = new ScrollView(ui.context);
        LinearLayout menu = ui.column(16);
        ui.round(menu, R.color.reviewer, 18);
        menu.addView(ui.heading("Snooze this app"));
        ui.add(menu, ui.text("Other apps keep their settings. Android doesn’t tell RecallDrop when a video ends.",
                15, R.color.secondary_text), 4);
        ui.add(menu, ui.button("30 minutes", false, () -> {
            snooze.accept(false);
            dismiss(Reason.APP_SNOOZE);
        }), 16);
        ui.add(menu, ui.button("Until I scroll again", false, () -> {
            snooze.accept(true);
            dismiss(Reason.APP_SNOOZE);
        }), 8);
        ui.add(menu, headerAction("Cancel", () -> {
            panel.removeView(options);
            sheet.setVisibility(View.VISIBLE);
        }), 8);
        options.addView(menu);
        sheet.setVisibility(View.GONE);
        panel.addView(options, -1, -2);
        menu.announceForAccessibility("Snooze this app");
    }

    @SuppressLint("ClickableViewAccessibility") // Filters unhandled touches, not a click target.
    private void guardOutsideTaps(Window window) {
        ViewConfiguration config = ViewConfiguration.get(ui.context);
        int margin = config.getScaledWindowTouchSlop();
        OutsideTap tap = new OutsideTap(config.getScaledTouchSlop());
        window.getDecorView().setOnTouchListener((view, event) -> {
            int action = event.getActionMasked();
            float x = event.getX(), y = event.getY();
            boolean beyond = x < -margin || x > view.getWidth() + margin || y < -margin || y > view.getHeight() + margin;
            if (!automatic) {
                outside = beyond;
                return false;
            }
            boolean blocked = blockOutsideTap(questionShownAt, event.getDownTime())
                    || event.getDownTime() < revealGuardUntil;
            if (action == MotionEvent.ACTION_DOWN) {
                tap.start(x, y, beyond);
                if (beyond && blocked) run.event(Event.OUTSIDE_IGNORED);
            } else if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
                tap.cancel();
            } else {
                for (int i = 0; i < event.getHistorySize(); i++) {
                    tap.move(event.getHistoricalX(i), event.getHistoricalY(i));
                }
                tap.move(x, y);
                if (action == MotionEvent.ACTION_UP && !blocked) {
                    if (tap.isTap() && beyond) {
                        outside = true;
                        dialog.cancel();
                    } else if (tap.startedOutside()) run.event(Event.DRAG_IGNORED);
                }
            }
            return tap.startedOutside();
        });
    }

    static boolean blockOutsideTap(long shownAt, long downTime) {
        return shownAt == LOADING || downTime - shownAt < 1_000;
    }

    private MaterialButton headerAction(String label, Runnable action) {
        MaterialButton button = ui.button(label, false, action);
        button.setStrokeWidth(0);
        button.setMinWidth(ui.dp(48));
        button.setMinHeight(ui.dp(48));
        button.setPaddingRelative(ui.dp(10), 0, ui.dp(10), 0);
        button.setTextColor(ui.context.getColor(R.color.primary));
        return button;
    }

    void show() {
        dialog.getWindow().setLayout(width, -2);
        dialog.show();
        markReviewed(true);
        run.show(card);
        audio.beginReview();
        render(false);
        monitor();
    }

    private void markReviewed(boolean opening) {
        if (settings.whenDue() || settings.onUnlock()) new Reminders(ui.context).reviewed(opening);
    }

    private void monitor() {
        if (!dialog.isShowing()) return;
        if (!allowed.getAsBoolean()) dismiss(Reason.INTERRUPTED);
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
        if (answer) {
            revealGuardUntil = SystemClock.uptimeMillis() + ViewConfiguration.getDoubleTapTimeout();
            run.event(Event.REVEAL);
        }
        int request = ++generation;
        audio.stopClip();
        content.removeAllViews();
        media.removeAllViews();
        replay.setVisibility(View.GONE);
        replay.setOnClickListener(null);
        actions.removeAllViews();
        actions.setVisibility(View.VISIBLE);
        String raw = answer ? card.back() : card.front();
        if (card.ordinal() >= 0) {
            destroyWebView();
            scroll.setVisibility(View.VISIBLE);
            ui.add(content, ui.text("Loading card…", 16, R.color.secondary_text), 12);
            boolean night = (ui.context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            Decks.run(ui.context, db -> CardHtml.prepare(raw, card.css(), card.ordinal(), night,
                    answer ? card.front() : null), html -> {
                if (request != generation || !dialog.isShowing()) return;
                loadMedia(request, html, html.sounds(), answer);
            }, message -> {
                if (request == generation && dialog.isShowing()) {
                    dismiss(Reason.RENDER_FAILED);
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
                reminder.setEllipsize(TextUtils.TruncateAt.END);
                reminder.setGravity(Gravity.CENTER);
                ui.add(content, reminder, 12);
            }
            ui.divider(content);
        }
        TextView prompt = ui.text(face.text().isEmpty() ? (face.sounds().isEmpty()
                ? "No text on this side" : "Listen to the audio") : face.text(), 23, R.color.card_text);
        prompt.setGravity(Gravity.CENTER);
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
        if (names.isEmpty()) {
            present(request, html, sounds, answer, Collections.emptyMap(), null);
            return;
        }
        Decks.run(ui.context, db -> MediaFolder.find(ui.context, tree, names),
                result -> present(request, html, sounds, answer, result.files(), result.problem()),
                message -> present(request, html, sounds, answer, Collections.emptyMap(), "Cannot read media. Check your files."));
    }

    private void present(int request, CardHtml html, List<String> sounds, boolean answer,
                         Map<String, Uri> files, String problem) {
        if (request != generation || !dialog.isShowing()) return;
        if (html != null) {
            if (WebView.getCurrentWebViewPackage() == null) {
                dismiss(Reason.RENDER_FAILED);
                error.accept("Enable Android System WebView to display AnkiDroid cards.");
                return;
            }
            scroll.setVisibility(View.GONE);
            web = new CardWebView(ui.context);
            web.setMinimumHeight(ui.dp(112));
            sheet.addView(web, 1, new LinearLayout.LayoutParams(-1, ui.dp(150), 1));
            web.show(html, files, () -> {
                if (request == generation && dialog.isShowing()) enableFace(sounds, files, answer, problem);
            }, () -> {
                if (request == generation && dialog.isShowing()) linkMedia("Cannot display an image. Check the file and folder.");
            });
            return;
        }
        enableFace(sounds, files, answer, problem);
    }

    private void enableFace(List<String> sounds, Map<String, Uri> files, boolean answer, String problem) {
        if (!allowed.getAsBoolean()) {
            dismiss(Reason.INTERRUPTED);
            return;
        }
        List<String> available = new ArrayList<>(sounds);
        available.retainAll(files.keySet());
        if (!available.isEmpty()) {
            replay.setOnClickListener(v -> {
                run.event(Event.REPLAY);
                audio.play(available, files, true);
            });
            replay.setVisibility(View.VISIBLE);
            audioStatus.setVisibility(View.GONE);
            ui.add(media, audioStatus, 4);
            if (settings.autoplay() && sheet.getVisibility() == View.VISIBLE) audio.play(available, files, false);
        }
        if (problem != null) linkMedia(problem);
        if (answer) {
            showGrades();
            if (Diagnostics.trace().active()) OneShotPreDrawListener.add(actions, () -> run.event(Event.ANSWER_READY));
        } else {
            MaterialButton reveal = reviewButton("Show answer", R.color.ink, R.color.reveal, () -> render(true));
            actions.addView(reveal);
            if (automatic || Diagnostics.trace().active()) {
                OneShotPreDrawListener.add(reveal, () -> {
                    questionShownAt = SystemClock.uptimeMillis();
                    run.event(Event.QUESTION_READY);
                });
            }
        }
    }

    private MaterialButton reviewButton(String label, int text, int background, Runnable action) {
        MaterialButton button = ui.button(label, true, action);
        button.setCornerRadius(ui.dp(8));
        button.setBackgroundTintList(ColorStateList.valueOf(ui.context.getColor(background)));
        button.setTextColor(ui.context.getColor(text));
        button.setStateListAnimator(null);
        button.setElevation(0);
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(ui.dp(60));
        button.setPadding(ui.dp(4), ui.dp(7), ui.dp(4), ui.dp(7));
        button.setTextSize(15);
        button.setLetterSpacing(0);
        return button;
    }

    private void showGrades() {
        MaterialButton[] buttons = new MaterialButton[Card.GRADES.length];
        int widest = ui.dp(48);
        for (int i = 0; i < buttons.length; i++) {
            int ease = i + 1;
            String interval = card.nextReview(ease);
            String label = Card.GRADES[i];
            MaterialButton button = reviewButton(label, GRADE_TEXT[i], GRADE_FILL[i], () -> submit(ease));
            guardGrade(button);
            SpannableString lines = new SpannableString(interval + "\n" + label);
            lines.setSpan(new RelativeSizeSpan(0.88f), 0, interval.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            button.setText(lines);
            button.setContentDescription(label + ", " + interval);
            button.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
            widest = Math.max(widest, button.getMeasuredWidth());
            buttons[i] = button;
        }
        int available = width - sheet.getPaddingLeft() - sheet.getPaddingRight();
        int columns = widest * 4 + ui.dp(24) <= available ? 4 : 2;
        for (int i = 0; i < buttons.length; i += columns) {
            LinearLayout row = ui.row();
            for (int j = i; j < i + columns; j++) ui.share(row, buttons[j]);
            ui.add(actions, row, i == 0 ? 0 : 8);
        }
    }

    @SuppressLint("ClickableViewAccessibility") // Only suppress the second touch. Keep accessibility clicks intact.
    private void guardGrade(MaterialButton button) {
        button.setOnTouchListener((view, event) -> {
            if (event.getDownTime() >= revealGuardUntil) return false;
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) run.event(Event.GRADE_TOUCH_IGNORED);
            return true;
        });
    }

    private void linkMedia(String reason) {
        if (media.findViewWithTag(MediaActivity.class) != null) return;
        TextView hint = ui.text(reason, 14, R.color.secondary_text);
        hint.setMaxLines(2);
        hint.setEllipsize(TextUtils.TruncateAt.END);
        hint.setTag(MediaActivity.class);
        ui.add(media, hint, 8);
        ui.add(media, ui.button("Find folder or copy from .apkg", false, () -> {
            dismiss(Reason.MEDIA_SETTINGS);
            ui.context.startActivity(new Intent(ui.context, MediaActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        }), 4);
    }

    private void submit(int ease) {
        if (graded || !dialog.isShowing() || !allowed.getAsBoolean()) return;
        graded = true;
        run.event(Event.GRADE_SUBMITTED);
        Card submitted = card;
        long tapped = SystemClock.elapsedRealtime();
        long elapsed = tapped - started;
        boolean advance = burst.hasRoom();
        int request = ++generation;
        Decks.run(ui.context, db -> db.grade(submitted, ease, elapsed), saved -> {
            StudyNotification.afterGrade(ui.context);
            run.event(saved ? Event.GRADE_ACKNOWLEDGED : Event.GRADE_REJECTED);
            if (!saved) {
                dismiss(Reason.GRADE_REJECTED);
                error.accept("Rating not saved. Check the current deck and try again.");
            } else if (advance && current(request)) {
                loadNext(request, tapped);
            }
        }, message -> {
            run.event(Event.GRADE_FAILED);
            StudyNotification.refresh(ui.context);
            dismiss(Reason.GRADE_FAILED);
            error.accept("Rating not saved. " + message);
        });
        if (advance) {
            questionShownAt = LOADING;
            audio.stopClip();
            replay.setVisibility(View.INVISIBLE);
            actions.setVisibility(View.INVISIBLE);
        } else dismiss(Reason.GRADED);
    }

    private void loadNext(int request, long tapped) {
        run.event(Event.NEXT_LOADING);
        Decks.run(ui.context, db -> db.next(deck), next -> {
            if (!current(request)) return;
            if (!burst.advance(next)) {
                dismiss(next == null ? Reason.EMPTY : Reason.DUPLICATE);
                return;
            }
            run.event(Event.NEXT_DUE);
            // Don't let a second tap on the last grade reveal the new answer.
            long wait = ViewConfiguration.getDoubleTapTimeout() - (SystemClock.elapsedRealtime() - tapped);
            handler.postDelayed(() -> {
                if (!current(request)) return;
                card = next;
                source.setText(burst.label(Card.SOURCES[deck]));
                started = SystemClock.elapsedRealtime();
                graded = false;
                run.show(card);
                render(false);
            }, Math.max(0, wait));
        }, message -> {
            if (!current(request)) return;
            dismiss(Reason.LOAD_FAILED);
            error.accept("Could not open the next card. " + message);
        });
    }

    private boolean current(int request) {
        if (request != generation || !dialog.isShowing()) return false;
        if (!allowed.getAsBoolean() || settings.source() != deck) {
            dismiss(Reason.INTERRUPTED);
            return false;
        }
        return true;
    }

    boolean focused() {
        return dialog.isShowing() && dialog.getWindow().getDecorView().hasWindowFocus();
    }

    void dismiss(Reason reason) {
        if (reason == Reason.INTERRUPTED && Diagnostics.trace().active()) {
            Reason interruption = settings.interruption();
            if (interruption != Reason.ELIGIBLE) reason = interruption;
        }
        if (dismissal == Reason.DISMISSED) dismissal = reason;
        generation++;
        audio.close();
        dialog.dismiss();
    }
}
