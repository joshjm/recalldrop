package io.github.joshjm.recalldrop;

import java.util.HashSet;
import java.util.Set;

final class ReviewBurst {
    private record Key(long id, int ordinal) {}

    private final Set<Key> seen = new HashSet<>();
    private final int limit;

    ReviewBurst(int limit, Card first) {
        this.limit = limit;
        advance(first);
    }

    boolean hasRoom() {
        return seen.size() < limit;
    }

    boolean advance(Card next) {
        return next != null && hasRoom() && seen.add(new Key(next.id(), next.ordinal()));
    }

    String label(String source) {
        return limit == 1 ? source : seen.size() + " of " + limit;
    }
}
