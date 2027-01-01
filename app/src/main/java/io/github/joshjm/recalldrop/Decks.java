package io.github.joshjm.recalldrop;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;

final class Decks extends SQLiteOpenHelper {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Decks instance;
    private final Anki anki;

    private Decks(Context context) {
        super(context, "decks.db", null, 1);
        anki = new Anki(context.getContentResolver());
    }

    static <T> void run(Context context, Function<Decks, T> job, Consumer<T> done, Consumer<String> error) {
        Context app = context.getApplicationContext();
        IO.execute(() -> {
            try {
                if (instance == null) instance = new Decks(app);
                T result = job.apply(instance);
                MAIN.post(() -> done.accept(result));
            } catch (IllegalArgumentException | IllegalStateException | android.database.SQLException
                     | SecurityException | UnsupportedOperationException e) {
                MAIN.post(() -> error.accept(e.getMessage() == null ? "Could not access the deck." : e.getMessage()));
            }
        });
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE cards (id INTEGER PRIMARY KEY, source INTEGER NOT NULL, " +
                "front TEXT NOT NULL, back TEXT NOT NULL, due INTEGER NOT NULL DEFAULT 0, " +
                "minutes INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX schedule ON cards(source, due)");
        String[][] sample = {
                {"What does “hasta mañana” mean?", "See you tomorrow."},
                {"How do you say “thank you” in Spanish?", "Gracias."},
                {"¿Dónde está la estación?", "Where is the station?"},
                {"How do you say “please” in Spanish?", "Por favor."},
                {"¿Cuánto cuesta?", "How much does it cost?"},
                {"How do you say “good night” in Spanish?", "Buenas noches."}
        };
        for (String[] pair : sample) insert(db, Card.SAMPLE, pair);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Unsupported deck version");
    }

    private static void insert(SQLiteDatabase db, int source, String[] pair) {
        db.execSQL("INSERT INTO cards(source,front,back) VALUES(?,?,?)", new Object[]{source, pair[0], pair[1]});
    }

    int add(List<String[]> cards) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (String[] pair : cards) insert(db, Card.PERSONAL, pair);
            db.setTransactionSuccessful();
            return cards.size();
        } finally {
            db.endTransaction();
        }
    }

    int edit(long id, String front, String back) {
        ContentValues values = new ContentValues();
        values.put("front", front);
        values.put("back", back);
        return getWritableDatabase().update("cards", values, "source=1 AND id=?", new String[]{Long.toString(id)});
    }

    int delete(long id) {
        return getWritableDatabase().delete("cards", "source=1 AND id=?", new String[]{Long.toString(id)});
    }

    private static Card read(Cursor c) {
        return new Card(c.getLong(0), -1, c.getString(1), c.getString(2), c.getInt(3));
    }

    List<Card> personal() {
        List<Card> cards = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,front,back,minutes FROM cards WHERE source=1 ORDER BY id DESC", null)) {
            while (c.moveToNext()) cards.add(read(c));
        }
        return cards;
    }

    record Status(String title, String detail, boolean ready, boolean empty) {}

    Status status(int source) {
        if (source == Card.ANKI) return anki.status();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*),SUM(due<=?),MIN(due) FROM cards WHERE source=?",
                new String[]{Long.toString(System.currentTimeMillis()), Integer.toString(source)})) {
            c.moveToFirst();
            if (c.getInt(0) == 0) return new Status("No cards yet", "Add or import your first card.", false, true);
            int due = c.getInt(1);
            if (due > 0) return new Status(due + (due == 1 ? " card due" : " cards due"), Card.SOURCES[source], true, false);
            long minutes = Math.max(1, (c.getLong(2) - System.currentTimeMillis() + 59999) / Card.MINUTE);
            return new Status("All caught up", "Next review in " + (minutes < 60 ? minutes + " min" :
                    (minutes + 59) / 60 + " hr"), false, false);
        }
    }

    Card next(int source) {
        if (source == Card.ANKI) return anki.next();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,front,back,minutes FROM cards WHERE source=? AND due<=? ORDER BY due,id LIMIT 1",
                new String[]{Integer.toString(source), Long.toString(System.currentTimeMillis())})) {
            return c.moveToFirst() ? read(c) : null;
        }
    }

    boolean grade(Card card, int ease, long elapsed) {
        if (card.ordinal() >= 0) return anki.grade(card, ease, elapsed);
        int minutes = card.nextMinutes(ease);
        ContentValues values = new ContentValues();
        values.put("minutes", minutes);
        values.put("due", System.currentTimeMillis() + minutes * Card.MINUTE);
        return getWritableDatabase().update("cards", values, "id=?", new String[]{Long.toString(card.id())}) == 1;
    }
}
