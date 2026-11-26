package com.example.lifesync.ui.analytics;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lifesync.core.IncomeMath;
import com.example.lifesync.data.Category;
import com.example.lifesync.data.Expense;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Pure computation of everything the Analytics screen shows, for one date range. Unit-testable. */
public final class Report {

    public static final class CategoryShare {
        public final Category category;
        public final long amount;
        public final float share; // 0..1

        CategoryShare(Category category, long amount, float share) {
            this.category = category;
            this.amount = amount;
            this.share = share;
        }
    }

    public static final class Bucket {
        public final LocalDate start; // day, or first day of month
        public final boolean monthly;
        public final long total;

        Bucket(LocalDate start, boolean monthly, long total) {
            this.start = start;
            this.monthly = monthly;
            this.total = total;
        }
    }

    public final LocalDate from, to;
    public final long total;
    public final int count;
    public final long dailyAverage;
    @Nullable public final Expense biggest;
    /** Previous period of the same length; null when there was no spending to compare. */
    @Nullable public final Long previousTotal;
    /** Donut slices: by chart group (small categories folded into Other), in fixed slot order. */
    public final List<CategoryShare> byCategoryFixed;
    /** Every category individually, largest first (breakdown list = legend + table). */
    public final List<CategoryShare> byCategoryRanked;
    public final List<Bucket> trend;
    public final List<Expense> top;
    @Nullable public final DayOfWeek busiestWeekday;
    public final int noSpendDays;
    /** Monthly income prorated to the period (3 months = 3×, half a month = ½×); null if not set. */
    @Nullable public final Long periodIncome;

    private Report(LocalDate from, LocalDate to, long total, int count, long dailyAverage, @Nullable Expense biggest,
                   @Nullable Long previousTotal, List<CategoryShare> fixed, List<CategoryShare> ranked,
                   List<Bucket> trend, List<Expense> top, @Nullable DayOfWeek busiest, int noSpendDays,
                   @Nullable Long periodIncome) {
        this.from = from;
        this.to = to;
        this.total = total;
        this.count = count;
        this.dailyAverage = dailyAverage;
        this.biggest = biggest;
        this.previousTotal = previousTotal;
        this.byCategoryFixed = fixed;
        this.byCategoryRanked = ranked;
        this.trend = trend;
        this.top = top;
        this.busiestWeekday = busiest;
        this.noSpendDays = noSpendDays;
        this.periodIncome = periodIncome;
    }

    @NonNull
    public static Report compute(@NonNull List<Expense> all, @NonNull LocalDate from, @NonNull LocalDate to,
                                 long income, @NonNull LocalDate today) {
        // Days that have actually happened in the range (averages shouldn't count future days).
        LocalDate effectiveTo = to.isAfter(today) ? today : to;
        long days = Math.max(1, ChronoUnit.DAYS.between(from, effectiveTo) + 1);

        List<Expense> in = new ArrayList<>();
        long total = 0;
        Expense biggest = null;
        Map<Category, Long> perCat = new EnumMap<>(Category.class);
        Map<DayOfWeek, Long> perWeekday = new EnumMap<>(DayOfWeek.class);
        java.util.Set<LocalDate> spendDays = new java.util.HashSet<>();
        for (Expense e : all) {
            if (e.date == null || e.date.isBefore(from) || e.date.isAfter(to)) continue;
            in.add(e);
            total += e.amount;
            if (biggest == null || e.amount > biggest.amount) biggest = e;
            perCat.merge(e.category, e.amount, Long::sum);
            perWeekday.merge(e.date.getDayOfWeek(), e.amount, Long::sum);
            spendDays.add(e.date);
        }

        // Previous period of equal length, immediately before.
        long span = ChronoUnit.DAYS.between(from, to) + 1;
        LocalDate prevTo = from.minusDays(1), prevFrom = from.minusDays(span);
        long prev = 0;
        for (Expense e : all) {
            if (e.date != null && !e.date.isBefore(prevFrom) && !e.date.isAfter(prevTo)) prev += e.amount;
        }

        Map<Category, Long> perGroup = new EnumMap<>(Category.class);
        for (Map.Entry<Category, Long> en : perCat.entrySet()) perGroup.merge(en.getKey().chartGroup(), en.getValue(), Long::sum);
        List<CategoryShare> fixed = new ArrayList<>();
        for (Category c : Category.values()) { // enum order = chart slot order
            Long amt = perGroup.get(c);
            if (amt != null && amt > 0) fixed.add(new CategoryShare(c, amt, total == 0 ? 0 : (float) amt / total));
        }
        List<CategoryShare> ranked = new ArrayList<>();
        for (Map.Entry<Category, Long> en : perCat.entrySet()) {
            if (en.getValue() > 0) ranked.add(new CategoryShare(en.getKey(), en.getValue(), total == 0 ? 0 : (float) en.getValue() / total));
        }
        ranked.sort((a, b) -> Long.compare(b.amount, a.amount));

        // Trend: daily up to ~2 months, monthly beyond.
        List<Bucket> trend = new ArrayList<>();
        boolean monthly = span > 62;
        if (monthly) {
            for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(effectiveTo)); m = m.plusMonths(1)) {
                long t = 0;
                for (Expense e : in) if (YearMonth.from(e.date).equals(m)) t += e.amount;
                trend.add(new Bucket(m.atDay(1), true, t));
            }
        } else {
            for (LocalDate d = from; !d.isAfter(effectiveTo); d = d.plusDays(1)) {
                long t = 0;
                for (Expense e : in) if (e.date.equals(d)) t += e.amount;
                trend.add(new Bucket(d, false, t));
            }
        }

        List<Expense> top = new ArrayList<>(in);
        top.sort((a, b) -> Long.compare(b.amount, a.amount));
        if (top.size() > 5) top = new ArrayList<>(top.subList(0, 5));

        DayOfWeek busiest = null;
        if (in.size() >= 5) {
            long best = -1;
            for (Map.Entry<DayOfWeek, Long> en : perWeekday.entrySet()) {
                if (en.getValue() > best) { best = en.getValue(); busiest = en.getKey(); }
            }
        }
        int noSpend = monthly ? 0 : (int) Math.max(0, days - spendDays.stream().filter(d -> !d.isAfter(effectiveTo)).count());

        long forPeriod = IncomeMath.incomeFor(from, to, income);
        Long periodIncome = forPeriod > 0 ? forPeriod : null;

        return new Report(from, to, total, in.size(), total / days, biggest, prev > 0 ? prev : null,
                Collections.unmodifiableList(fixed), Collections.unmodifiableList(ranked),
                Collections.unmodifiableList(trend), Collections.unmodifiableList(top), busiest, noSpend, periodIncome);
    }
}
