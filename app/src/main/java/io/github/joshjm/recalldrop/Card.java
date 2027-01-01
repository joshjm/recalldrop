package io.github.joshjm.recalldrop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record Card(long id, int ordinal, String front, String back, int interval, String css, List<String> reviewTimes) {
    Card(long id, int ordinal, String front, String back, int interval) {
        this(id, ordinal, front, back, interval, "", Collections.emptyList());
    }

    static final int SAMPLE = 0, PERSONAL = 1, ANKI = 2;
    static final String[] SOURCES = {"Sample deck", "My cards", "AnkiDroid"};
    static final String[] GRADES = {"Again", "Hard", "Good", "Easy"};
    static final long MINUTE = 60_000L;
    private static final int DAY = 1440;
    private static final Pattern SOUND = Pattern.compile("\\[sound:([^\\]\\r\\n]+)]", Pattern.CASE_INSENSITIVE);
    private static final Pattern SEPARATOR = Pattern.compile(
            "(?i)<hr\\b[^>]*\\bid\\s*=\\s*['\"]?answer\\b[^>]*>");

    record Face(String text, List<String> sounds) {}

    static Face face(String raw) {
        List<String> sounds = new ArrayList<>();
        return new Face(stripSounds(raw, sounds).trim(), sounds);
    }

    static String stripSounds(String raw, List<String> sounds) {
        Matcher tags = SOUND.matcher(raw);
        while (tags.find()) sounds.add(tags.group(1));
        return tags.replaceAll("");
    }

    static String answerOnly(String question, String answer) {
        Matcher separator = SEPARATOR.matcher(answer);
        if (separator.find()) return answer.substring(separator.end());
        if (!question.isEmpty() && answer.startsWith(question) && answer.length() > question.length()
                && (answer.charAt(question.length()) == '<' || Character.isWhitespace(answer.charAt(question.length())))) {
            return answer.substring(question.length());
        }
        return answer;
    }

    int nextMinutes(int ease) {
        int minutes = switch (ease) {
            case 1 -> 1;
            case 2 -> Math.max(10, interval * 12 / 10);
            case 3 -> Math.max(DAY, interval * 2);
            case 4 -> Math.max(4 * DAY, interval * 3);
            default -> throw new IllegalArgumentException("Unknown rating");
        };
        return Math.min(minutes, 365 * DAY);
    }

    String nextReview(int ease) {
        if (ordinal >= 0) return reviewTimes.get(ease - 1);
        int minutes = nextMinutes(ease);
        if (minutes % DAY == 0) return minutes / DAY + "d";
        if (minutes % 60 == 0) return minutes / 60 + "h";
        if (minutes < 60) return minutes + "m";
        return minutes / 60 + "h " + minutes % 60 + "m";
    }

    static List<String[]> parse(String input) {
        String[] lines = input.replaceFirst("^\uFEFF", "").split("\\r?\\n");
        List<String[]> cards = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.trim().isEmpty()) continue;
            int cut = line.indexOf('\t');
            if (cut < 0) cut = line.indexOf('|');
            if (cut < 0 || line.substring(0, cut).trim().isEmpty() || line.substring(cut + 1).trim().isEmpty()) {
                throw new IllegalArgumentException("Line " + (i + 1) + " needs a front and back separated by a tab or |.");
            }
            cards.add(new String[]{line.substring(0, cut).trim(), line.substring(cut + 1).trim()});
        }
        if (cards.isEmpty()) throw new IllegalArgumentException("Enter at least one card.");
        return cards;
    }
}
