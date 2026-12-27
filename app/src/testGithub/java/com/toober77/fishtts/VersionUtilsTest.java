package com.toober77.fishtts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VersionUtilsTest {
    @Test
    public void comparesWithAndWithoutVPrefix() {
        assertTrue(VersionUtils.isNewer("v1.0.1", "1.0"));
        assertFalse(VersionUtils.isNewer("v1.0.0", "1.0.0"));
        assertEquals(0, VersionUtils.compare("1.0", "v1.0.0"));
        assertTrue(VersionUtils.isNewer("v1.10.0", "1.2.0"));
        assertFalse(VersionUtils.isNewer("v1.2.0", "1.10.0"));
        assertTrue(VersionUtils.compare("1.0.0", "1.0.1") < 0);
        assertTrue(VersionUtils.isNewer("V2", "1.9.9"));
    }

    @Test
    public void invalidTagsNeverCountAsNewer() {
        assertNull(VersionUtils.parse("latest"));
        assertNull(VersionUtils.parse(""));
        assertNull(VersionUtils.parse(null));
        assertNull(VersionUtils.parse("v1.2.x"));
        assertFalse(VersionUtils.isNewer("latest", "1.0.0"));
        assertFalse(VersionUtils.isNewer("v1.0.1", "unknown"));
    }

    @Test
    public void displayStripsPrefix() {
        assertEquals("1.2.0", VersionUtils.display("v1.2.0"));
        assertEquals("1.2.0", VersionUtils.display("1.2.0"));
    }
}
