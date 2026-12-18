package com.brouken.player;

import androidx.media3.common.C;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.SeekParameters;

/** Fast interactive seeks land on sync frames; precise internal seeks stay exact. */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public final class SeekPolicy {
    private SeekPolicy() {}

    public static SeekParameters scrub(long targetMs, long durationMs) {
        return atBoundary(targetMs, durationMs) ? SeekParameters.EXACT : SeekParameters.CLOSEST_SYNC;
    }

    public static SeekParameters skip(long currentMs, long targetMs, long durationMs) {
        if (targetMs == currentMs || atBoundary(targetMs, durationMs)) return SeekParameters.EXACT;
        return targetMs > currentMs ? SeekParameters.NEXT_SYNC : SeekParameters.PREVIOUS_SYNC;
    }

    private static boolean atBoundary(long targetMs, long durationMs) {
        return targetMs <= 0 || (durationMs != C.TIME_UNSET && durationMs > 0 && targetMs >= durationMs);
    }

    public static void seek(ExoPlayer player, long targetMs, SeekParameters parameters) {
        SeekParameters previous = player.getSeekParameters();
        player.setSeekParameters(parameters);
        try {
            player.seekTo(targetMs);
        } finally {
            player.setSeekParameters(previous);
        }
    }
}
