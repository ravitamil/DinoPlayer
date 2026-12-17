package com.brouken.player;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.Timeline;
import androidx.media3.exoplayer.ExoPlaybackException;
import androidx.media3.exoplayer.MediaClock;
import androidx.media3.exoplayer.Renderer;
import androidx.media3.exoplayer.RendererCapabilities;
import androidx.media3.exoplayer.RendererConfiguration;
import androidx.media3.exoplayer.analytics.PlayerId;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.SampleStream;
import androidx.media3.common.util.Clock;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
@Config(manifest = Config.NONE)
public class OffsetTextRendererTest {

    private static final class FakeRenderer implements Renderer {
        long lastEnablePosUs = -1;
        long lastEnableStartUs = -1;
        long lastResetPosUs = -1;
        long lastRenderPosUs = -1;
        boolean readToEnd = false;
        boolean ended = false;

        @Override public void handleMessage(int messageType, @Nullable Object message) { }
        @NonNull @Override public String getName() { return "FakeText"; }
        @Override public int getTrackType() { return C.TRACK_TYPE_TEXT; }
        @NonNull @Override public RendererCapabilities getCapabilities() {
            return new RendererCapabilities() {
                @NonNull @Override public String getName() { return "FakeText"; }
                @Override public int getTrackType() { return C.TRACK_TYPE_TEXT; }
                @Override public int supportsFormat(@NonNull Format format) { return C.FORMAT_HANDLED; }
                @Override public int supportsMixedMimeTypeAdaptation() { return ADAPTIVE_NOT_SUPPORTED; }
            };
        }
        @Override public void init(int index, @NonNull PlayerId playerId, @NonNull Clock clock) { }
        @Nullable @Override public MediaClock getMediaClock() { return null; }
        @Override public int getState() { return STATE_STARTED; }
        @Override public void enable(@NonNull RendererConfiguration c, @NonNull Format[] f, @NonNull SampleStream s,
                                     long posUs, boolean joining, boolean mayRenderStartOfStream,
                                     long startPosUs, long offsetUs, @NonNull MediaSource.MediaPeriodId id) {
            lastEnablePosUs = posUs;
            lastEnableStartUs = startPosUs;
        }
        @Override public void start() { }
        @Override public void replaceStream(@NonNull Format[] f, @NonNull SampleStream s, long startPosUs, long offsetUs,
                                            @NonNull MediaSource.MediaPeriodId id) { }
        @Nullable @Override public SampleStream getStream() { return null; }
        @Override public boolean hasReadStreamToEnd() { return readToEnd; }
        @Override public long getReadingPositionUs() { return 0; }
        @Override public void setCurrentStreamFinal() { }
        @Override public boolean isCurrentStreamFinal() { return readToEnd; }
        @Override public void maybeThrowStreamError() { }
        @Override public void resetPosition(long positionUs) { lastResetPosUs = positionUs; }
        @Override public void setPlaybackSpeed(float current, float target) { }
        @Override public void enableMayRenderStartOfStream() { }
        @Override public void setTimeline(@NonNull Timeline timeline) { }
        @Override public void render(long positionUs, long elapsedRealtimeUs) { lastRenderPosUs = positionUs; }
        @Override public boolean isReady() { return true; }
        @Override public boolean isEnded() { return ended; }
        @Override public void stop() { }
        @Override public void disable() { }
        @Override public void reset() { }
        @Override public void release() { }
    }

    @Test
    public void shiftsRenderAndResetPositionsAndClampsAtStreamOffset() throws ExoPlaybackException {
        FakeRenderer delegate = new FakeRenderer();
        AtomicLong offsetUs = new AtomicLong(500_000L); // +500ms delay (subtitles appear later -> lookup earlier time)
        OffsetTextRenderer renderer = new OffsetTextRenderer(delegate, offsetUs);

        renderer.render(10_000_000L, 0L);
        assertEquals(9_500_000L, delegate.lastRenderPosUs);

        // Clamp near stream start
        renderer.render(200_000L, 0L);
        assertEquals(0L, delegate.lastRenderPosUs);

        // Advance subtitles (-500ms -> lookup later time)
        offsetUs.set(-500_000L);
        renderer.resetPosition(4_000_000L);
        assertEquals(4_500_000L, delegate.lastResetPosUs);
    }

    @Test
    public void delayedSubtitlesNeverPreventMediaCompletion() throws ExoPlaybackException {
        FakeRenderer delegate = new FakeRenderer();
        delegate.readToEnd = true;
        delegate.ended = false;

        AtomicLong offsetUs = new AtomicLong(2_000_000L); // +2s delay
        OffsetTextRenderer renderer = new OffsetTextRenderer(delegate, offsetUs);

        final Object uid = new Object();
        final long durationUs = 60_000_000L;
        Timeline timeline = new Timeline() {
            @Override public int getWindowCount() { return 1; }
            @Override public Window getWindow(int w, @NonNull Window window, long defaultPositionProjectionUs) {
                return window.set(uid, null, null, 0, 0, 0, false, false, null, 0, durationUs, 0, 0, 0);
            }
            @Override public int getPeriodCount() { return 1; }
            @Override public Period getPeriod(int p, @NonNull Period period, boolean setIds) {
                return period.set(uid, uid, 0, durationUs, 0);
            }
            @Override public int getIndexOfPeriod(@NonNull Object pUid) { return uid.equals(pUid) ? 0 : C.INDEX_UNSET; }
            @NonNull @Override public Object getUidOfPeriod(int p) { return uid; }
        };

        MediaSource.MediaPeriodId periodId = new MediaSource.MediaPeriodId(uid);
        renderer.setTimeline(timeline);
        renderer.replaceStream(new Format[0], new SampleStream() {
            @Override public boolean isReady() { return true; }
            @Override public void maybeThrowError() { }
            @Override public int readData(androidx.media3.exoplayer.FormatHolder fh, androidx.media3.decoder.DecoderInputBuffer buf, int flags) {
                return C.RESULT_NOTHING_READ;
            }
            @Override public int skipData(long positionUs) { return 0; }
        }, 58_000_000L, 0L, periodId);

        renderer.render(59_000_000L, 0L);
        assertFalse(renderer.isEnded());

        renderer.render(60_000_000L, 0L);
        assertTrue(renderer.isEnded());
    }
}
