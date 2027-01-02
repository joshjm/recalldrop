package io.github.joshjm.recalldrop;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A single in-memory baseline, reset whenever the address is not verifiable. */
final class BraveShorts {
    private static final Pattern SHORT = Pattern.compile(
            "(?i:(?:https://)?(?:(?:www|m)\\.)?youtube\\.com)/shorts/([A-Za-z0-9_-]{11})/?(?:[?#][^\\s]*)?");
    private String video;
    private int window;
    private int misses;

    static String identify(CharSequence address) {
        if (address == null) return null;
        Matcher match = SHORT.matcher(address);
        return match.matches() ? match.group(1) : null;
    }

    boolean known() { return video != null; }
    void clear() {
        video = null;
        misses = 0;
    }

    boolean retryMissingBar() { return ++misses <= 2; }
    boolean sameWindow(int window) { return this.window == window; }

    boolean matches(int window, String video) {
        return misses == 0 && this.window == window && video != null && video.equals(this.video);
    }

    boolean changed(int window, String video) {
        boolean transition = known() && this.window == window && video != null && !video.equals(this.video);
        this.video = video;
        this.window = window;
        misses = 0;
        return transition;
    }
}
