package io.github.joshjm.recalldrop;

enum ReviewInterval {
    SECONDS("second", 1, 86400), MINUTES("minute", 60, 1440), HOURS("hour", 3600, 24),
    SCROLLS("scroll", 1, 10000);

    final String unit;
    final int multiplier;
    final int max;

    ReviewInterval(String unit, int multiplier, int max) {
        this.unit = unit;
        this.multiplier = multiplier;
        this.max = max;
    }

    int parse(String input) {
        int amount;
        try {
            amount = Integer.parseInt(input.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a whole number from 1 to " + max + ".");
        }
        if (amount < 1 || amount > max) {
            throw new IllegalArgumentException("Enter 1 to " + max + " " + unit + "s.");
        }
        return amount * multiplier;
    }

    static ReviewInterval unitFor(boolean timer, int value) {
        if (!timer) return SCROLLS;
        if (value > 0 && value % 3600 == 0) return HOURS;
        if (value > 0 && value % 60 == 0) return MINUTES;
        return SECONDS;
    }

    static String label(boolean timer, int value) {
        if (value == 0) return "Off";
        ReviewInterval unit = unitFor(timer, value);
        int count = value / unit.multiplier;
        return (timer ? "" : "After ") + count + " " + unit.unit + (count == 1 ? "" : "s");
    }
}
