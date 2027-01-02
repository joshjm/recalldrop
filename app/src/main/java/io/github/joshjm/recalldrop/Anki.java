package io.github.joshjm.recalldrop;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

final class Anki {
    static final String PERMISSION = "com.ichi2.anki.permission.READ_WRITE_DATABASE";
    static final String AUTHORITY = "com.ichi2.anki.flashcards";
    private static final String BASE = "content://" + AUTHORITY + "/";
    private final ContentResolver resolver;

    Anki(ContentResolver resolver) {
        this.resolver = resolver;
    }

    private Cursor query(String path, String... columns) {
        Cursor cursor = resolver.query(Uri.parse(BASE + path), columns, null, null, null);
        if (cursor == null) throw new IllegalStateException("Open AnkiDroid and check database access.");
        return cursor;
    }

    Decks.Status status() {
        try (Cursor deck = query("selected_deck", "deck_name");
             Cursor queue = query("schedule", "note_id")) {
            if (!deck.moveToFirst()) throw new IllegalStateException("Select a deck in AnkiDroid.");
            boolean due = queue.moveToFirst();
            return new Decks.Status(due ? "Ready to review" : "All caught up", deck.getString(0), due, false);
        }
    }

    StudyQueue studyQueue() {
        long deckId;
        try (Cursor deck = query("selected_deck", "deck_id")) {
            if (!deck.moveToFirst() || deck.isNull(0)) throw new IllegalStateException("Select a deck in AnkiDroid.");
            deckId = deck.getLong(0);
        }
        try (Cursor deck = query("decks/" + deckId, "deck_count");
             Cursor head = query("schedule", "note_id", "ord")) {
            if (!deck.moveToFirst()) throw new IllegalStateException("Deck unavailable.");
            String counts = deck.getString(0);
            if (!head.moveToFirst()) return StudyQueue.anki(counts, false, 0, 0, System.currentTimeMillis());
            String path = "notes/" + head.getLong(0) + "/cards/" + head.getInt(1);
            try (Cursor card = query(path, "queue", "due")) {
                if (!card.moveToFirst() || card.isNull(0) || card.isNull(1)) {
                    throw new IllegalStateException("Card schedule unavailable.");
                }
                return StudyQueue.anki(counts, true, card.getInt(0), card.getLong(1), System.currentTimeMillis());
            }
        }
    }

    private String styling(long noteId) {
        try (Cursor note = query("notes/" + noteId, "mid")) {
            if (!note.moveToFirst()) throw new IllegalStateException("AnkiDroid note not found.");
            try (Cursor model = query("models/" + note.getLong(0), "css")) {
                if (!model.moveToFirst()) throw new IllegalStateException("AnkiDroid note type not found.");
                return model.isNull(0) ? "" : model.getString(0);
            }
        }
    }

    private static List<String> reviewTimes(String raw) {
        try {
            if (raw == null) throw new JSONException("Missing review intervals");
            JSONArray times = new JSONArray(raw);
            if (times.length() != Card.GRADES.length) throw new JSONException("Expected four intervals");
            List<String> labels = new ArrayList<>();
            for (int i = 0; i < times.length(); i++) {
                if (!(times.get(i) instanceof String label) || label.trim().isEmpty()) {
                    throw new JSONException("Missing review interval");
                }
                labels.add(label.trim());
            }
            return labels;
        } catch (JSONException e) {
            throw new IllegalStateException("AnkiDroid did not provide four review intervals. Reopen the deck.", e);
        }
    }

    Card next() {
        try (Cursor queue = query("schedule", "note_id", "ord", "button_count", "next_review_times")) {
            if (!queue.moveToFirst()) return null;
            if (queue.getInt(2) != 4) throw new IllegalStateException("Update AnkiDroid for four-button reviews.");
            long id = queue.getLong(0);
            int ord = queue.getInt(1);
            try (Cursor card = query("notes/" + id + "/cards/" + ord, "question", "answer")) {
                if (!card.moveToFirst()) throw new IllegalStateException("Card not found. Reopen AnkiDroid.");
                String front = card.getString(0);
                return new Card(id, ord, front, card.getString(1), 0, styling(id),
                        reviewTimes(queue.getString(3)));
            }
        }
    }

    boolean grade(Card card, int ease, long elapsed) {
        // Don't submit an old overlay if the learner has since reviewed or switched decks.
        try (Cursor queue = query("schedule", "note_id", "ord")) {
            if (!queue.moveToFirst() || queue.getLong(0) != card.id() || queue.getInt(1) != card.ordinal()) {
                return false;
            }
        }
        ContentValues values = new ContentValues();
        values.put("note_id", card.id());
        values.put("ord", card.ordinal());
        values.put("answer_ease", ease);
        values.put("time_taken", elapsed);
        return resolver.update(Uri.parse(BASE + "schedule"), values, null, null) == 1;
    }
}
