package com.example.lifesync.ui.analytics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.lifesync.data.Category;
import com.example.lifesync.data.CategoryRef;
import com.example.lifesync.data.Expense;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

public class ReportTest {

    private static Expense e(String id, long amount, String date, String cat) {
        return new Expense(id, id, amount, date == null ? null : LocalDate.parse(date), cat);
    }

    private final List<Expense> data = Arrays.asList(
            e("a", 2500, "2026-11-26", "Food"),
            e("b", 1500, "2026-11-26", "Subscriptions"),
            e("c", 1000, "2026-11-03", "jazz cash"),   // user's own category -> its own slice
            e("d", 300, "2026-10-15", "Food"),         // previous month
            e("e", 999, null, "Food"));                 // undated: ignored

    @Test
    public void monthTotalsAndCategories() {
        Report r = Report.compute(data, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 10000,
                LocalDate.of(2026, 11, 26));
        assertEquals(5000, r.total);
        assertEquals(3, r.count);
        assertEquals(5000 / 26, r.dailyAverage); // only days that have happened
        assertEquals("a", r.biggest.id);
        assertEquals(Long.valueOf(300), r.previousTotal);
        assertEquals(Long.valueOf(10000), r.periodIncome);
        assertEquals(CategoryRef.of(Category.FOOD), r.byCategoryRanked.get(0).category);
        // fixed order: built-ins in Category order, then custom categories (named, never folded)
        assertEquals(CategoryRef.of(Category.FOOD), r.byCategoryFixed.get(0).category);
        assertEquals(CategoryRef.of(Category.SUBSCRIPTIONS), r.byCategoryFixed.get(1).category);
        assertEquals("jazz cash", r.byCategoryFixed.get(2).category.custom);
        assertEquals(3, r.byCategoryFixed.size());
        assertFalse(r.trend.get(0).monthly);
        assertEquals(26, r.trend.size());
        assertEquals(4000, r.trend.get(25).total);
        assertEquals(24, r.noSpendDays);
    }

    @Test
    public void longRangesUseMonthlyBucketsAndProratedIncome() {
        Report r = Report.compute(data, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), 10000,
                LocalDate.of(2026, 11, 26));
        assertTrue(r.trend.get(0).monthly);
        assertEquals(11, r.trend.size()); // Jan–Nov: months after today are not drawn
        assertEquals(5300, r.total);
        assertEquals(Long.valueOf(120_000), r.periodIncome); // whole year × 10,000
    }

    @Test
    public void customCategoriesGroupCaseInsensitively() {
        java.util.List<Expense> d = java.util.Arrays.asList(
                e("x", 100, "2026-11-02", "Pets"), e("y", 50, "2026-11-03", "pets"), e("z", 10, "2026-11-04", ""));
        Report r = Report.compute(d, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 0, LocalDate.of(2026, 11, 26));
        assertEquals(2, r.byCategoryFixed.size());              // "Pets" + Other (empty)
        assertEquals(150, r.byCategoryRanked.get(0).amount);    // Pets + pets together
        assertEquals(CategoryRef.of(Category.OTHER), r.byCategoryRanked.get(1).category);
    }

    @Test
    public void emptyPeriod() {
        Report r = Report.compute(data, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 31), 0,
                LocalDate.of(2026, 11, 26));
        assertEquals(0, r.total);
        assertEquals(0, r.count);
        assertNull(r.biggest);
        assertNull(r.previousTotal);
        assertNotNull(r.trend);
    }
}
