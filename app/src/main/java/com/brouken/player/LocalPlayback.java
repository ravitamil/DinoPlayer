package com.brouken.player;

import android.net.Uri;
import androidx.media3.exoplayer.DefaultLoadControl;

/** Limit fast startup to local files and device media providers. */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
final class LocalPlayback {
    static boolean supportsFastStart(Uri uri) {
        if (uri == null) return false;
        if ("file".equals(uri.getScheme())) return true;
        if (!"content".equals(uri.getScheme())) return false;
        String authority = uri.getAuthority();
        return "media".equals(authority)
                || "com.android.externalstorage.documents".equals(authority)
                || "com.android.providers.media.documents".equals(authority);
    }

    static DefaultLoadControl loadControl() {
        // Reduce the amount needed to start after a seek, without reducing
        // the forward buffer or the recovery threshold after a real underrun.
        return new DefaultLoadControl.Builder()
                .setBufferDurationsMs(DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
                        DefaultLoadControl.DEFAULT_MAX_BUFFER_MS, 200,
                        DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS)
                .setBackBuffer(5000, false)
                .build();
    }
}
