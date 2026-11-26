package com.example.lifesync.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class LegacyDatesTest {

    @Test
    public void parsesEveryFormatSeenInProduction() {
        assertDeadline("2024-05-12 13:05:00", 2024, 5, 12, LocalTime.of(13, 5));
        assertDeadline("2024-5-12 13:05:00", 2024, 5, 12, LocalTime.of(13, 5));
        assertDeadline("2024-5-9 13:05:00", 2024, 5, 9, LocalTime.of(13, 5));
        assertDeadline("2024-5-12 9:05:00", 2024, 5, 12, LocalTime.of(9, 5));
        assertDeadline("2024-05-9 13:05:00", 2024, 5, 9, LocalTime.of(13, 5));
        assertDeadline("2024-05-12 ", 2024, 5, 12, null);
        assertDeadline("2024-5-12 ", 2024, 5, 12, null);
        assertDeadline("2024-5-9 ", 2024, 5, 9, null);
        assertDeadline("2024-05-9 ", 2024, 5, 9, null);
        assertDeadline("2024-05-12", 2024, 5, 12, null);
    }

    @Test
    public void allDaySentinelRoundTrips() {
        String stored = LegacyDates.formatDeadline(LocalDate.of(2026, 12, 3), null);
        assertEquals("2026-12-03 23:59:59", stored); // full timestamp, so v1's strict parser still works
        LegacyDates.Deadline d = LegacyDates.parseDeadline(stored);
        assertNotNull(d);
        assertFalse(d.hasTime());
        assertEquals("2026-12-03 23:59:00", LegacyDates.formatDeadline(LocalDate.of(2026, 12, 3), LocalTime.of(23, 59)));
        assertTrue(LegacyDates.parseDeadline("2026-12-03 23:59:00").hasTime());
        assertEquals("", LegacyDates.formatDeadline(null, LocalTime.NOON));
    }

    @Test
    public void emptyValuesMeanNoDeadline() {
        assertNull(LegacyDates.parseDeadline(null));
        assertNull(LegacyDates.parseDeadline(""));
        assertNull(LegacyDates.parseDeadline(" "));
        assertNull(LegacyDates.parseDeadline("   "));
    }

    @Test
    public void garbageIsIgnoredNotThrown() {
        assertNull(LegacyDates.parseDeadline("tomorrow"));
        assertNull(LegacyDates.parseDeadline("2024-13-01 10:00:00"));
        assertNull(LegacyDates.parseDeadline("2024-02-30"));
    }

    @Test
    public void writesCanonicalV1Formats() {
        assertEquals("2025-03-14 18:45:12",
                LegacyDates.formatDeadline(LocalDateTime.of(2025, 3, 14, 18, 45, 12, 999)));
        assertEquals("", LegacyDates.formatDeadline(null));
        assertEquals("2026-01-05", LegacyDates.formatDate(LocalDate.of(2026, 1, 5)));
    }

    @Test
    public void roundTripsCanonicalDeadline() {
        LocalDateTime t = LocalDateTime.of(2026, 3, 4, 5, 6, 7);
        LegacyDates.Deadline d = LegacyDates.parseDeadline(LegacyDates.formatDeadline(t));
        assertNotNull(d);
        assertEquals(t, d.effectiveDateTime());
    }

    @Test
    public void dateOnlyDeadlineIsDueAtEndOfDay() {
        LegacyDates.Deadline d = LegacyDates.parseDeadline("2024-05-12 ");
        assertNotNull(d);
        assertFalse(d.hasTime());
        assertEquals(LocalDate.of(2024, 5, 12), d.effectiveDateTime().toLocalDate());
        assertEquals(LocalTime.MAX, d.effectiveDateTime().toLocalTime());
    }

    /** Every date format found in production (made-up sample values, no real data) must parse (or be blank). */
    @Test
    public void allProductionFormatsParse() throws Exception {
        InputStream in = getClass().getClassLoader().getResourceAsStream("date_format_samples.txt");
        assertNotNull("fixture missing", in);
        int checked = 0;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                String value = line.substring(1, line.length() - 1); // JSON string literal, no escapes in data
                if (value.trim().isEmpty()) {
                    assertNull(LegacyDates.parseDeadline(value));
                } else {
                    assertNotNull("Could not parse sample value: '" + value + "'", LegacyDates.parseDeadline(value));
                }
                checked++;
            }
        }
        assertTrue(checked >= 300);
    }

    private static void assertDeadline(String raw, int y, int m, int d, LocalTime time) {
        LegacyDates.Deadline parsed = LegacyDates.parseDeadline(raw);
        assertNotNull("failed to parse '" + raw + "'", parsed);
        assertEquals(LocalDate.of(y, m, d), parsed.date);
        assertEquals(time, parsed.time);
    }
}
