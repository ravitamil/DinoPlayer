package com.brouken.player;

import android.net.Uri;
import androidx.media3.common.C;
import androidx.media3.common.Timeline;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
@Config(sdk=33)
public class LocalPlaybackTest {
    @Test public void fastStartOnlyForLocalMedia() {
        assertTrue(LocalPlayback.supportsFastStart(Uri.parse("content://media/external/video/media/2")));
        assertTrue(LocalPlayback.supportsFastStart(Uri.parse("file:///storage/movie.mp4")));
        assertFalse(LocalPlayback.supportsFastStart(Uri.parse("https://example.org/movie.mp4")));
        assertFalse(LocalPlayback.supportsFastStart(Uri.parse("content://cloud.example.org/movie")));
        assertFalse(LocalPlayback.supportsFastStart(null));
    }

    private boolean ready(DefaultLoadControl control, long bufferedUs, boolean recovering) {
        return control.shouldStartPlayback(Timeline.EMPTY, new MediaPeriodId("movie"), bufferedUs,
                1f, recovering, C.TIME_UNSET);
    }

    @Test public void localSeekCanResumeEarlierWithoutWeakeningUnderrunRecovery() {
        DefaultLoadControl local = LocalPlayback.loadControl();
        DefaultLoadControl standard = new DefaultLoadControl.Builder().build();
        assertFalse(ready(standard,200_000,false));
        assertFalse(ready(local,199_000,false));
        assertTrue(ready(local,200_000,false));
        assertFalse(ready(local,200_000,true));
        assertTrue(ready(local,5_000_000,true));
        assertEquals(5_000_000L,local.getBackBufferDurationUs());
    }
}
