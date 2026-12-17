package com.brouken.player;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SwipeSeekTest {
    @Test public void scalesWithWidthAndDuration() {
        assertEquals(90000, SwipeSeek.target(30000, 600000, 500, 1000));
        assertEquals(90000, SwipeSeek.target(30000, 600000, 250, 500));
        assertEquals(5000, SwipeSeek.target(10000, 20000, -250, 1000));
    }

    @Test public void handlesEdgesAndUnknownDuration() {
        assertEquals(0, SwipeSeek.target(5000, 20000, -900, 1000));
        assertEquals(20000, SwipeSeek.target(19000, 20000, 900, 1000));
        assertEquals(65000, SwipeSeek.target(5000, -1, 500, 1000));
        assertEquals(5000, SwipeSeek.target(5000, 20000, 100, 0));
    }
}
