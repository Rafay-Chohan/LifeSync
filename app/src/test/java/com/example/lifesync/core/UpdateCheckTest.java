package com.example.lifesync.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UpdateCheckTest {
    @Test
    public void comparesVersions() {
        assertTrue(UpdateCheck.isNewer("2.0", "1.0.0"));
        assertTrue(UpdateCheck.isNewer("1.10", "1.9.0"));
        assertTrue(UpdateCheck.isNewer("2.0.1", "2.0.0"));
        assertFalse(UpdateCheck.isNewer("1.1", "2.0.0")); // today's Version Info vs 2.0
        assertFalse(UpdateCheck.isNewer("2.0", "2.0.0"));
        assertFalse(UpdateCheck.isNewer(null, "2.0.0"));
        assertFalse(UpdateCheck.isNewer("abc", "2.0.0"));
    }
}
