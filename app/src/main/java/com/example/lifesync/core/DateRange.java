package com.example.lifesync.core;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.lifesync.R;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/**
 * A date range with the preset it came from. Shared by Budget (filters the list) and Analytics
 * (same range when it opens), so both screens always agree.
 */
public final class DateRange {

    public enum Preset { THIS_MONTH, LAST_MONTH, THREE_MONTHS, THIS_YEAR, CUSTOM }

    @NonNull public final Preset preset;
    @NonNull public final LocalDate from, to;

    public DateRange(@NonNull Preset preset, @NonNull LocalDate from, @NonNull LocalDate to) {
        this.preset = preset;
        this.from = from.isAfter(to) ? to : from;
        this.to = from.isAfter(to) ? from : to;
    }

    @NonNull
    public static DateRange of(@NonNull Preset p, @NonNull LocalDate today) {
        YearMonth now = YearMonth.from(today);
        switch (p) {
            case LAST_MONTH: {
                YearMonth m = now.minusMonths(1);
                return new DateRange(p, m.atDay(1), m.atEndOfMonth());
            }
            case THREE_MONTHS:
                return new DateRange(p, now.minusMonths(2).atDay(1), now.atEndOfMonth());
            case THIS_YEAR:
                return new DateRange(p, LocalDate.of(today.getYear(), 1, 1), LocalDate.of(today.getYear(), 12, 31));
            case CUSTOM: // a custom range needs explicit dates; fall back to this month
            case THIS_MONTH:
            default:
                return new DateRange(Preset.THIS_MONTH, now.atDay(1), now.atEndOfMonth());
        }
    }

    public static DateRange custom(@NonNull LocalDate from, @NonNull LocalDate to) {
        return new DateRange(Preset.CUSTOM, from, to);
    }

    public boolean contains(@NonNull LocalDate d) {
        return !d.isBefore(from) && !d.isAfter(to);
    }

    /** "1 – 30 Nov", "1 Sep – 30 Nov", "3 Dec 2025 – 5 Jan 2026". */
    @NonNull
    public String label() {
        Locale l = Locale.getDefault();
        boolean thisYear = from.getYear() == to.getYear() && to.getYear() == LocalDate.now().getYear();
        if (!thisYear) {
            DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM yyyy", l);
            return from.format(f) + " – " + to.format(f);
        }
        if (from.getMonth() == to.getMonth()) {
            return from.getDayOfMonth() + " – " + to.format(DateTimeFormatter.ofPattern("d MMM", l));
        }
        DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM", l);
        return from.format(f) + " – " + to.format(f);
    }

    /** Short name used in empty states, e.g. "this month" or the range label. */
    @NonNull
    public String describe(@NonNull Context c) {
        switch (preset) {
            case THIS_MONTH: return c.getString(R.string.range_this_month_lower);
            case LAST_MONTH: return c.getString(R.string.range_last_month_lower);
            case THREE_MONTHS: return c.getString(R.string.range_3_months_lower);
            case THIS_YEAR: return c.getString(R.string.range_this_year_lower);
            default: return label();
        }
    }

    /** Serialises for intents / saved state: "PRESET|yyyy-MM-dd|yyyy-MM-dd". */
    @NonNull
    public String encode() {
        return preset.name() + "|" + from + "|" + to;
    }

    @NonNull
    public static DateRange decode(@NonNull String s, @NonNull LocalDate today) {
        try {
            String[] p = s.split("\\|");
            return new DateRange(Preset.valueOf(p[0]), LocalDate.parse(p[1]), LocalDate.parse(p[2]));
        } catch (RuntimeException e) {
            return of(Preset.THIS_MONTH, today);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof DateRange)) return false;
        DateRange r = (DateRange) o;
        return preset == r.preset && from.equals(r.from) && to.equals(r.to);
    }

    @Override
    public int hashCode() {
        return Objects.hash(preset, from, to);
    }
}
