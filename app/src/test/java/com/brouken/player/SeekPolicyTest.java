package com.brouken.player;

import androidx.media3.common.C;
import androidx.media3.exoplayer.SeekParameters;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

@RunWith(AndroidJUnit4.class)
@Config(sdk = 33)
public class SeekPolicyTest {
    @Test public void scrubChoosesNearestSyncFrameButKeepsEndpointsExact() {
        assertSame(SeekParameters.CLOSEST_SYNC, SeekPolicy.scrub(12_000, 60_000));
        assertEquals(10_000_000, SeekPolicy.scrub(11_000, 60_000)
                .resolveSeekPositionUs(11_000_000, 10_000_000, 14_000_000));
        assertSame(SeekParameters.EXACT, SeekPolicy.scrub(0, 60_000));
        assertSame(SeekParameters.EXACT, SeekPolicy.scrub(60_000, 60_000));
        assertSame(SeekParameters.CLOSEST_SYNC, SeekPolicy.scrub(12_000, C.TIME_UNSET));
    }

    @Test public void skipNeverChoosesSyncPointOppositeItsDirection() {
        assertSame(SeekParameters.NEXT_SYNC, SeekPolicy.skip(9_000, 19_000, 60_000));
        assertSame(SeekParameters.PREVIOUS_SYNC, SeekPolicy.skip(19_000, 9_000, 60_000));
        assertSame(SeekParameters.EXACT, SeekPolicy.skip(1_000, 0, 60_000));
        assertSame(SeekParameters.EXACT, SeekPolicy.skip(59_000, 60_000, 60_000));
        assertSame(SeekParameters.EXACT, SeekPolicy.skip(9_000, 9_000, 60_000));
    }
}
