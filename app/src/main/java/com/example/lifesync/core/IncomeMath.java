package com.example.lifesync.core;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Income is stored as one monthly amount (v1 model). For any date range, the income that "belongs" to
 * it is the monthly amount prorated by how much of each calendar month the range covers:
 * a full month = 1×, three full months = 3×, 1–15 June = 15/30×.
 */
public final class IncomeMath {
    private IncomeMath() {}

    public static long incomeFor(@NonNull LocalDate from, @NonNull LocalDate to, long monthly) {
        if (monthly <= 0 || to.isBefore(from)) return 0;
        double total = 0;
        for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) {
            LocalDate start = from.isAfter(m.atDay(1)) ? from : m.atDay(1);
            LocalDate end = to.isBefore(m.atEndOfMonth()) ? to : m.atEndOfMonth();
            int covered = end.getDayOfMonth() - start.getDayOfMonth() + 1;
            total += monthly * (covered / (double) m.lengthOfMonth());
        }
        return Math.round(total);
    }

    /** True when the range is exactly whole calendar months (so the income is a clean multiple). */
    public static boolean wholeMonths(@NonNull LocalDate from, @NonNull LocalDate to) {
        return from.getDayOfMonth() == 1 && to.equals(YearMonth.from(to).atEndOfMonth());
    }
}
