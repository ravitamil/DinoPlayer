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

import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Wraps Media3's final TextRenderer to apply a dynamic subtitle timing offset (in ms)
 * to embedded and external subtitle tracks without interfering with video/audio clocks.
 * Positive offset delays subtitles (appear later); negative offset advances them (appear earlier).
 */
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public final class OffsetTextRenderer implements Renderer {

    private final Renderer delegate;
    private final AtomicLong offsetUs;
    private final Timeline.Period period = new Timeline.Period();

    private Timeline timeline = Timeline.EMPTY;
    private long currentStreamOffsetUs = 0L;
    private long currentPeriodDurationUs = C.TIME_UNSET;
    private long lastRawPositionUs = 0L;

    public OffsetTextRenderer(@NonNull Renderer delegate, @NonNull AtomicLong offsetUs) {
        this.delegate = delegate;
        this.offsetUs = offsetUs;
    }

    @Override
    public void handleMessage(int messageType, @Nullable Object message) throws ExoPlaybackException {
        delegate.handleMessage(messageType, message);
    }

    @NonNull
    @Override
    public String getName() {
        return delegate.getName();
    }

    @Override
    public int getTrackType() {
        return delegate.getTrackType();
    }

    @NonNull
    @Override
    public RendererCapabilities getCapabilities() {
        return delegate.getCapabilities();
    }

    @Override
    public void init(int index, @NonNull PlayerId playerId, @NonNull androidx.media3.common.util.Clock clock) {
        delegate.init(index, playerId, clock);
    }

    @Nullable
    @Override
    public MediaClock getMediaClock() {
        return delegate.getMediaClock();
    }

    @Override
    public int getState() {
        return delegate.getState();
    }

    @Override
    public void enable(
            @NonNull RendererConfiguration configuration,
            @NonNull Format[] formats,
            @NonNull SampleStream stream,
            long positionUs,
            boolean joining,
            boolean mayRenderStartOfStream,
            long startPositionUs,
            long offsetUs,
            @NonNull MediaSource.MediaPeriodId mediaPeriodId
    ) throws ExoPlaybackException {
        this.currentStreamOffsetUs = offsetUs;
        updatePeriodDuration(mediaPeriodId);
        this.lastRawPositionUs = positionUs;
        delegate.enable(
                configuration,
                formats,
                stream,
                shiftPositionUs(positionUs),
                joining,
                mayRenderStartOfStream,
                shiftPositionUs(startPositionUs),
                offsetUs,
                mediaPeriodId
        );
    }

    @Override
    public void start() throws ExoPlaybackException {
        delegate.start();
    }

    @Override
    public void replaceStream(
            @NonNull Format[] formats,
            @NonNull SampleStream stream,
            long startPositionUs,
            long offsetUs,
            @NonNull MediaSource.MediaPeriodId mediaPeriodId
    ) throws ExoPlaybackException {
        this.currentStreamOffsetUs = offsetUs;
        updatePeriodDuration(mediaPeriodId);
        delegate.replaceStream(formats, stream, shiftPositionUs(startPositionUs), offsetUs, mediaPeriodId);
    }

    @Nullable
    @Override
    public SampleStream getStream() {
        return delegate.getStream();
    }

    @Override
    public boolean hasReadStreamToEnd() {
        return delegate.hasReadStreamToEnd();
    }

    @Override
    public long getReadingPositionUs() {
        return delegate.getReadingPositionUs();
    }

    @Override
    public void setCurrentStreamFinal() {
        delegate.setCurrentStreamFinal();
    }

    @Override
    public boolean isCurrentStreamFinal() {
        return delegate.isCurrentStreamFinal();
    }

    @Override
    public void maybeThrowStreamError() throws IOException {
        delegate.maybeThrowStreamError();
    }

    @Override
    public void resetPosition(long positionUs) throws ExoPlaybackException {
        this.lastRawPositionUs = positionUs;
        delegate.resetPosition(shiftPositionUs(positionUs));
    }

    @Override
    public void setPlaybackSpeed(float currentPlaybackSpeed, float targetPlaybackSpeed) throws ExoPlaybackException {
        delegate.setPlaybackSpeed(currentPlaybackSpeed, targetPlaybackSpeed);
    }

    @Override
    public void enableMayRenderStartOfStream() {
        delegate.enableMayRenderStartOfStream();
    }

    @Override
    public void setTimeline(@NonNull Timeline timeline) {
        this.timeline = timeline;
        delegate.setTimeline(timeline);
    }

    @Override
    public void render(long positionUs, long elapsedRealtimeUs) throws ExoPlaybackException {
        this.lastRawPositionUs = positionUs;
        delegate.render(shiftPositionUs(positionUs), elapsedRealtimeUs);
    }

    @Override
    public boolean isReady() {
        return delegate.isReady();
    }

    @Override
    public boolean isEnded() {
        if (delegate.isEnded()) {
            return true;
        }
        // If subtitles are delayed (+offset), never hold back overall playback completion once the media ends.
        if (offsetUs.get() > 0 && delegate.hasReadStreamToEnd() && currentPeriodDurationUs != C.TIME_UNSET) {
            return (lastRawPositionUs - currentStreamOffsetUs) >= currentPeriodDurationUs;
        }
        return false;
    }

    @Override
    public void stop() {
        delegate.stop();
    }

    @Override
    public void disable() {
        delegate.disable();
    }

    @Override
    public void reset() {
        delegate.reset();
    }

    @Override
    public void release() {
        delegate.release();
    }

    private long shiftPositionUs(long rawPositionUs) {
        long shift = offsetUs.get();
        if (shift == 0L) return rawPositionUs;
        return Math.max(currentStreamOffsetUs, rawPositionUs - shift);
    }

    private void updatePeriodDuration(@Nullable MediaSource.MediaPeriodId mediaPeriodId) {
        if (mediaPeriodId != null && !timeline.isEmpty() && timeline.getIndexOfPeriod(mediaPeriodId.periodUid) != C.INDEX_UNSET) {
            currentPeriodDurationUs = timeline.getPeriodByUid(mediaPeriodId.periodUid, period).durationUs;
        } else {
            currentPeriodDurationUs = C.TIME_UNSET;
        }
    }
}
