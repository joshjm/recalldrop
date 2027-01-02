package io.github.joshjm.recalldrop;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

record StudyQueue(int ready, int learning, int reviews, int fresh, long nextAt) {
    static StudyQueue local(int ready, long nextAt) {
        return new StudyQueue(ready, -1, -1, -1, nextAt);
    }

    // Deck-by-ID is [learning, review, new]. selected_deck returns a different shape.
    static StudyQueue anki(String raw, boolean head, int queue, long due, long now) {
        if (raw == null) throw new IllegalStateException("Missing deck counts.");
        try {
            JsonArray counts = JsonParser.parseString(raw).getAsJsonArray();
            if (counts.size() != 3) throw new IllegalStateException("Invalid deck counts.");
            int learning = count(counts.get(0));
            int reviews = count(counts.get(1));
            int fresh = count(counts.get(2));
            int total = Math.addExact(learning, Math.addExact(reviews, fresh));
            if (!head) {
                if (total != 0) throw new IllegalStateException("The deck queue has changed.");
                return local(0, 0);
            }
            // Only intraday learning uses epoch seconds. Other queues use day numbers or positions.
            if (queue == 1 && due > now / 1000) return local(0, Math.multiplyExact(due, 1000));
            if (total == 0 || queue < 0) throw new IllegalStateException("The deck queue has changed.");
            return new StudyQueue(total, learning, reviews, fresh, 0);
        } catch (JsonSyntaxException | ArithmeticException e) {
            throw new IllegalStateException("Invalid deck counts.", e);
        }
    }

    private static int count(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalStateException("Invalid deck count.");
        }
        int n = value.getAsBigDecimal().intValueExact();
        if (n < 0) throw new IllegalStateException("Invalid deck count.");
        return n;
    }
}
