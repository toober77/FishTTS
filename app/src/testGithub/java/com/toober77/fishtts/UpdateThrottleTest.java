package com.toober77.fishtts;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UpdateThrottleTest {
    private static final long DAY = 24L * 60 * 60 * 1000;

    @Test
    public void firstRunAlwaysChecks() {
        assertTrue(UpdateThrottle.shouldCheck(0, 1_800_000_000_000L));
    }

    @Test
    public void within24HoursSkips() {
        long last = 1_800_000_000_000L;
        assertFalse(UpdateThrottle.shouldCheck(last, last + 1000));
        assertFalse(UpdateThrottle.shouldCheck(last, last + DAY - 1));
    }

    @Test
    public void after24HoursChecksAgain() {
        long last = 1_800_000_000_000L;
        assertTrue(UpdateThrottle.shouldCheck(last, last + DAY));
        assertTrue(UpdateThrottle.shouldCheck(last, last + 3 * DAY));
    }

    @Test
    public void clockMovedBackwardsChecks() {
        long last = 1_800_000_000_000L;
        assertTrue(UpdateThrottle.shouldCheck(last, last - DAY));
    }
}
