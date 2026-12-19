package com.brouken.player;

import android.os.Handler;
import androidx.media3.common.C;
import androidx.media3.common.ForwardingPlayer;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.SeekParameters;

/** Controller-only facade. Internal resume and subtitle adjustments stay on the real player. */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public final class InteractiveSeek extends ForwardingPlayer {
    private final ExoPlayer engine;
    private final Handler playback;
    private final Handler ui;
    private boolean busy, closed;
    private long pending = C.TIME_UNSET;
    private SeekParameters pendingPolicy;
    private MediaItem pendingItem;

    InteractiveSeek(ExoPlayer engine) {
        super(engine);
        this.engine = engine;
        playback = new Handler(engine.getPlaybackLooper());
        ui = new Handler(engine.getApplicationLooper());
    }

    @Override public long getCurrentPosition() {
        return pending != C.TIME_UNSET ? pending : engine.getCurrentPosition();
    }

    @Override public void seekTo(int index, long target) {
        if (closed) return;
        if (index == engine.getCurrentMediaItemIndex()) seekTo(target);
        else {
            pending = C.TIME_UNSET;
            engine.seekTo(index, target);
        }
    }

    @Override public void seekTo(long target) {
        request(target, SeekPolicy.scrub(target, engine.getDuration()));
    }

    public void skipTo(long target) {
        request(target, SeekPolicy.skip(getCurrentPosition(), target, engine.getDuration()));
    }

    private void request(long target, SeekParameters policy) {
        if (closed) return;
        if (busy) {
            pending = target;
            pendingItem = engine.getCurrentMediaItem();
            pendingPolicy = policy;
            return;
        }
        busy = true;
        SeekPolicy.seek(engine, target, policy);
        // This marker runs behind the seek on ExoPlayer's queue. No timer or wait for
        // STATE_READY: a newer target may replace one that is still buffering.
        playback.post(() -> ui.post(this::drain));
    }

    private void drain() {
        busy = false;
        long target = pending;
        pending = C.TIME_UNSET;
        if (!closed && target != C.TIME_UNSET && pendingItem != null
                && pendingItem.equals(engine.getCurrentMediaItem()) && engine.isCurrentMediaItemSeekable()) {
            request(target, pendingPolicy);
        }
        pendingItem = null;
    }

    void detach() {
        closed = true;
        pending = C.TIME_UNSET;
        pendingItem = null;
    }
}
