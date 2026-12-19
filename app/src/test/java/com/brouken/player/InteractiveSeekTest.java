package com.brouken.player;

import android.os.Looper;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.SeekParameters;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import java.lang.reflect.Proxy;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
@Config(sdk=33)
@LooperMode(LooperMode.Mode.PAUSED)
public class InteractiveSeekTest {
    private final List<Long> requests = new ArrayList<>();
    private MediaItem item = MediaItem.fromUri("file:///video.mp4");
    private SeekParameters policy = SeekParameters.DEFAULT;

    private InteractiveSeek create() {
        ExoPlayer player = (ExoPlayer) Proxy.newProxyInstance(ExoPlayer.class.getClassLoader(),
                new Class[]{ExoPlayer.class}, (obj, method, args) -> {
            switch (method.getName()) {
                case "getPlaybackLooper":
                case "getApplicationLooper": return Looper.getMainLooper();
                case "getCurrentMediaItemIndex": return 0;
                case "getCurrentMediaItem": return item;
                case "isCurrentMediaItemSeekable": return true;
                case "getDuration": return 120000L;
                case "getSeekParameters": return policy;
                case "setSeekParameters": policy = (SeekParameters)args[0]; return null;
                case "seekTo": requests.add((Long)args[0]); return null;
                case "getCurrentPosition": return requests.isEmpty() ? 0L : requests.get(requests.size()-1);
                default: throw new AssertionError(method.getName());
            }
        });
        return new InteractiveSeek(player);
    }

    @Test public void firstIsImmediateAndLatestWinsWithoutLosingTapDistance() {
        InteractiveSeek gestures = create();
        gestures.seekTo(0, 10000L);
        assertEquals(Collections.singletonList(10000L), requests);
        for(int i=0;i<5;i++) gestures.skipTo(gestures.getCurrentPosition()+10000L);
        assertEquals(60000L,gestures.getCurrentPosition());
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(Arrays.asList(10000L,60000L),requests);
        assertSame(SeekParameters.DEFAULT,policy);
        gestures.seekTo(2000L);
        assertEquals(3,requests.size());
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test public void staleTargetsNeverFollowAQueueChangeOrRelease() {
        InteractiveSeek gestures = create();
        gestures.seekTo(10000L);
        gestures.seekTo(30000L);
        item = MediaItem.fromUri("file:///next.mkv");
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        gestures.seekTo(1000L);
        gestures.seekTo(2000L);
        gestures.detach();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(Arrays.asList(10000L,1000L),requests);
    }
}
