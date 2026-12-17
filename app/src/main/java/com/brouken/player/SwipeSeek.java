package com.brouken.player;

final class SwipeSeek {
    // A full-width swipe covers at most two minutes, independent of event rate.
    static long target(long start, long duration, float distance, int width) {
        if (width <= 0) return start;
        long span = duration > 0 ? Math.min(duration, 120_000L) : 120_000L;
        long target = Math.max(0L, start + Math.round((double) distance * span / width));
        return duration > 0 ? Math.min(target, duration) : target;
    }
}
