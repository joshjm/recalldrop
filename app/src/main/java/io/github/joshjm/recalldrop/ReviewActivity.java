package io.github.joshjm.recalldrop;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.SystemClock;

import java.util.function.Function;

/** An opaque, single-review task for feeds that stop playback only when no longer visible. */
public final class ReviewActivity extends Activity {
    private static final String REQUEST = "request";
    private static long request;
    private static Function<ReviewActivity, Review> pending;
    private Review review;

    // The service and activity share the main thread. Only a one-use ID crosses
    // the activity boundary, never a card or a reference to the interrupted app.
    static void open(Context context, Handler handler, Function<ReviewActivity, Review> show) {
        long id = SystemClock.elapsedRealtimeNanos();
        request = id;
        pending = show;
        Intent intent = new Intent(context, ReviewActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(REQUEST, id);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            deliver(id, null);
            return;
        }
        // Background activity starts can also be silently denied by Android.
        handler.postDelayed(() -> deliver(id, null), 1500);
    }

    static void cancelPending() { pending = null; }

    private static Review deliver(long id, ReviewActivity activity) {
        if (id != request || pending == null) return null;
        Function<ReviewActivity, Review> show = pending;
        pending = null;
        return show.apply(activity);
    }

    @Override protected void onResume() {
        super.onResume();
        review = deliver(getIntent().getLongExtra(REQUEST, -1), this);
        if (review == null) close();
    }

    @Override protected void onPause() {
        if (review != null) review.dismiss(Trace.Reason.APP_PAUSE);
        close();
        super.onPause();
    }

    void close() {
        review = null;
        if (!isFinishing()) finishAndRemoveTask();
    }
}
