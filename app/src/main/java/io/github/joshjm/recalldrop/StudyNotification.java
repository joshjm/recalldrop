package io.github.joshjm.recalldrop;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateUtils;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import java.util.function.BooleanSupplier;

public final class StudyNotification extends JobService {
    private static final int ID = 18;
    private static final String STATUS = "study", ALERTS = "study_ready";
    private static final String SNOOZE = "snooze", PAUSE = "pause";
    private static final int FLAGS = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
    private static final long PERIOD = 15 * 60_000L;
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static int generation;
    private static long lastRefresh;
    private static BooleanSupplier alertAllowed;
    private static BroadcastReceiver unlock;

    static void foregroundCheck(BooleanSupplier check) { alertAllowed = check; }

    static boolean available(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(STATUS);
        return manager.areNotificationsEnabled()
                && (channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    static void configure(Context context) {
        Context app = context.getApplicationContext();
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        if (!new Reminders(context).notification() || !available(context)) {
            generation++;
            handler.removeCallbacksAndMessages(null);
            if (unlock != null) {
                app.unregisterReceiver(unlock);
                unlock = null;
            }
            jobs.cancel(ID);
            context.getSystemService(NotificationManager.class).cancel(ID);
            return;
        }
        listenForUnlock(app);
        JobInfo existing = jobs.getPendingJob(ID);
        if (existing == null || !existing.isPersisted()) {
            JobInfo job = new JobInfo.Builder(ID, new ComponentName(context, StudyNotification.class))
                    .setPeriodic(PERIOD).setPersisted(true).build();
            if (jobs.schedule(job) != JobScheduler.RESULT_SUCCESS) {
                Toast.makeText(context, "Background refresh unavailable. Open RecallDrop for updates.",
                        Toast.LENGTH_LONG).show();
            }
        }
        refresh(context);
    }

    private static void listenForUnlock(Context app) {
        if (unlock != null) return;
        unlock = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                refresh(context);
            }
        };
        ContextCompat.registerReceiver(app, unlock, new IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    static void afterGrade(Context context) {
        Settings settings = new Settings(context);
        Reminders reminders = new Reminders(context);
        if (reminders.notification() && available(context)) {
            refresh(context);
        } else if (settings.whenDue() && reminders.dueShown()) {
            int source = settings.source();
            Decks.run(context, db -> db.studyQueue(source), queue -> {
                if (settings.source() == source && queue.ready() < reminders.minimum()) reminders.belowMinimum();
            }, error -> Diagnostics.trace().event(Trace.Event.REMINDER_UNAVAILABLE));
        }
    }

    static void refresh(Context context) {
        refresh(context.getApplicationContext(), () -> {});
    }

    static void refreshIfStale(Context context) {
        if (SystemClock.elapsedRealtime() - lastRefresh >= 60_000) refresh(context);
    }

    private static void refresh(Context app, Runnable done) {
        Reminders reminders = new Reminders(app);
        if (!reminders.notification() || !available(app)) {
            done.run();
            return;
        }
        int request = ++generation;
        lastRefresh = SystemClock.elapsedRealtime();
        Settings settings = new Settings(app);
        int source = settings.source();
        Decks.run(app, db -> db.studyQueue(source), queue -> {
            if (request == generation && settings.source() == source) show(app, settings, reminders, queue);
            done.run();
        }, error -> {
            if (request == generation && settings.source() == source) show(app, settings, reminders, null);
            done.run();
        });
    }

    private static void show(Context app, Settings settings, Reminders reminders, StudyQueue queue) {
        if (!reminders.notification() || !available(app)) return;
        NotificationManager manager = app.getSystemService(NotificationManager.class);
        NotificationChannel status = new NotificationChannel(STATUS, "Study status", NotificationManager.IMPORTANCE_LOW);
        status.setSound(null, null);
        status.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
        manager.createNotificationChannel(status);
        boolean alert = false;
        String title;
        String detail;
        long now = System.currentTimeMillis();
        long refreshAt = now + PERIOD;
        if (queue == null) {
            title = "Study count unavailable";
            detail = "Open RecallDrop to check your deck.";
        } else {
            boolean ready = queue.ready() >= reminders.minimum();
            if (!ready) reminders.belowMinimum();
            boolean edge = reminders.alertEdge(ready);
            alert = edge && reminders.alert() && !reminders.muted() && !reminders.coolingDown()
                    && !settings.interrupted() && (alertAllowed == null || alertAllowed.getAsBoolean());
            title = queue.ready() == 0 ? (queue.nextAt() > now ? "Nothing due yet" : "All caught up")
                    : queue.ready() + (queue.ready() == 1 ? " card ready" : " cards ready");
            detail = Card.SOURCES[settings.source()];
            if (queue.learning() >= 0) {
                detail += " · " + queue.fresh() + " new · " + queue.learning() + " learning · "
                        + queue.reviews() + " review";
            }
            if (queue.nextAt() > now) {
                if (queue.ready() == 0) detail += " · Next review " + time(app, queue.nextAt());
                refreshAt = Math.min(refreshAt, queue.nextAt());
            }
        }
        if (reminders.snoozeUntil() > now) {
            detail += " · Snoozed until " + time(app, reminders.snoozeUntil());
            refreshAt = Math.min(refreshAt, reminders.snoozeUntil());
        }
        if (alert) {
            NotificationChannel ready = new NotificationChannel(ALERTS, "Cards ready", NotificationManager.IMPORTANCE_DEFAULT);
            ready.setLockscreenVisibility(Notification.VISIBILITY_SECRET);
            manager.createNotificationChannel(ready);
            if (manager.getNotificationChannel(ALERTS).getImportance() == NotificationManager.IMPORTANCE_NONE) alert = false;
        }
        Notification.Builder notification = new Notification.Builder(app, alert ? ALERTS : STATUS)
                .setSmallIcon(R.drawable.ic_study).setContentTitle(title).setContentText(detail)
                .setStyle(new Notification.BigTextStyle().bigText(detail))
                .setOngoing(true).setLocalOnly(true).setVisibility(Notification.VISIBILITY_SECRET)
                .setShowWhen(true).setWhen(now).setOnlyAlertOnce(!alert)
                .setContentIntent(PendingIntent.getActivity(app, 0, new Intent(app, RemindersActivity.class), FLAGS));
        if (queue != null && queue.ready() > 0) {
            Intent review = new Intent().setClassName(app, app.getPackageName() + ".ReviewOne")
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            notification.addAction(action("Review", PendingIntent.getActivity(app, 1, review, FLAGS)));
        }
        notification.addAction(action("Snooze", broadcast(app, SNOOZE)));
        notification.addAction(action("Pause", broadcast(app, PAUSE)));
        try {
            manager.notify(ID, notification.build());
        } catch (SecurityException e) {
            // Permission can be withdrawn while a deck lookup is running.
            if (available(app)) throw e;
            configure(app);
            return;
        }
        handler.removeCallbacksAndMessages(null);
        if (refreshAt < now + PERIOD) handler.postDelayed(() -> refresh(app), Math.max(1000, refreshAt - now));
    }

    static String time(Context context, long at) {
        int flags = DateUtils.FORMAT_SHOW_TIME;
        if (!DateUtils.isToday(at)) flags |= DateUtils.FORMAT_SHOW_DATE;
        return DateUtils.formatDateTime(context, at, flags);
    }

    private static Notification.Action action(String title, PendingIntent intent) {
        return new Notification.Action.Builder(null, title, intent).build();
    }

    private static PendingIntent broadcast(Context context, String action) {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, Actions.class).setAction(action), FLAGS);
    }

    public static final class Actions extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            Reminders reminders = new Reminders(context);
            if (!reminders.notification()) return;
            if (SNOOZE.equals(intent.getAction())) {
                reminders.prefs.edit().putLong(Reminders.SNOOZE, System.currentTimeMillis() + Reminders.COOLDOWN).apply();
                Toast.makeText(context, "Due and unlock reminders snoozed for 15 minutes.", Toast.LENGTH_SHORT).show();
            } else if (PAUSE.equals(intent.getAction())) {
                new Settings(context).setRunning(false);
                reminders.prefs.edit().putBoolean(Reminders.ALERT, false).apply();
                Toast.makeText(context, "Automatic reviews paused. Ready alerts off.", Toast.LENGTH_SHORT).show();
            } else return;
            PendingResult pending = goAsync();
            refresh(context.getApplicationContext(), pending::finish);
        }
    }

    @Override public boolean onStartJob(JobParameters params) {
        if (!new Reminders(this).notification() || !available(this)) {
            configure(this);
            return false;
        }
        listenForUnlock(getApplicationContext());
        refresh(getApplicationContext(), () -> jobFinished(params, false));
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return false; }
}
