package com.example.lifesync.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;

public class IncomeMathTest {

    private static LocalDate d(String s) { return LocalDate.parse(s); }

    @Test
    public void wholeMonthsAreMultiples() {
        assertEquals(150_000, IncomeMath.incomeFor(d("2026-11-01"), d("2026-11-30"), 150_000));
        assertEquals(450_000, IncomeMath.incomeFor(d("2026-09-01"), d("2026-11-30"), 150_000));
        assertEquals(1_800_000, IncomeMath.incomeFor(d("2026-01-01"), d("2026-12-31"), 150_000));
    }

    @Test
    public void partialMonthsAreProrated() {
        assertEquals(75_000, IncomeMath.incomeFor(d("2026-11-01"), d("2026-11-15"), 150_000)); // 15/30
        // 16–31 Oct (16/31) + 1–15 Nov (15/30)
        assertEquals(Math.round(150_000 * 16 / 31.0 + 75_000),
                IncomeMath.incomeFor(d("2026-10-16"), d("2026-11-15"), 150_000));
    }

    @Test
    public void noIncome() {
        assertEquals(0, IncomeMath.incomeFor(d("2026-11-01"), d("2026-11-30"), 0));
    }

    @Test
    public void wholeMonthDetection() {
        assertTrue(IncomeMath.wholeMonths(d("2026-09-01"), d("2026-11-30")));
        assertFalse(IncomeMath.wholeMonths(d("2026-11-01"), d("2026-11-15")));
        assertTrue(IncomeMath.wholeMonths(d("2024-02-01"), d("2024-02-29")));
    }
}
