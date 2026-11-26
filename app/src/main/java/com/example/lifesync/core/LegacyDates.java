package com.example.lifesync.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads and writes the date strings stored in Firestore by every LifeSync version.
 *
 * <p>Real data (backup 2026-11-26) contains deadlines such as {@code "2024-05-12 13:05:00"},
 * {@code "2024-5-9 13:05:00"}, {@code "2024-5-12 9:05:00"}, {@code "2024-05-12 "} (date only) and
 * both {@code ""} and {@code " "} for "no deadline". Parsing is lenient so none of these break;
 * writing always uses the canonical v1 formats so older app versions can still read new data.
 */
public final class LegacyDates {

    /** Canonical format v1 writes for {@code Tasks.taskDeadline}. */
    public static final DateTimeFormatter DEADLINE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US);
    /** Canonical format for {@code Logs.date} and {@code Expenses.date}. */
    public static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US);

    private static final Pattern LENIENT = Pattern.compile(
            "^(\\d{4})-(\\d{1,2})-(\\d{1,2})(?:[ T]+(\\d{1,2}):(\\d{1,2})(?::(\\d{1,2}))?)?$");

    /**
     * Time written for "all day" deadlines (a date without a time). v1's reminder code can't read
     * date-only strings, so 2.0 always writes a full timestamp and uses this sentinel instead.
     */
    public static final LocalTime ALL_DAY = LocalTime.of(23, 59, 59);

    private LegacyDates() {}

    /** A parsed deadline. {@link #time} is null when only a date was stored. */
    public static final class Deadline {
        @NonNull public final LocalDate date;
        @Nullable public final LocalTime time;

        Deadline(@NonNull LocalDate date, @Nullable LocalTime time) {
            this.date = date;
            this.time = time;
        }

        public boolean hasTime() {
            return time != null;
        }

        /** Date-only deadlines count as due at the end of that day. */
        @NonNull
        public LocalDateTime effectiveDateTime() {
            return time != null ? date.atTime(time) : date.atTime(LocalTime.MAX);
        }
    }

    /** Parses any stored deadline/date string. Returns null for empty, blank or unreadable values. */
    @Nullable
    public static Deadline parseDeadline(@Nullable String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;
        Matcher m = LENIENT.matcher(s);
        if (!m.matches()) return null;
        try {
            LocalDate date = LocalDate.of(
                    Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
            LocalTime time = null;
            if (m.group(4) != null) {
                int sec = m.group(6) != null ? Integer.parseInt(m.group(6)) : 0;
                time = LocalTime.of(Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5)), sec);
                if (time.equals(ALL_DAY)) time = null; // written by 2.0 for "no specific time"
            }
            return new Deadline(date, time);
        } catch (RuntimeException invalidDate) { // e.g. month 13, Feb 30
            return null;
        }
    }

    /** Parses a {@code yyyy-MM-dd}-style date (lenient). Returns null if empty or unreadable. */
    @Nullable
    public static LocalDate parseDate(@Nullable String raw) {
        Deadline d = parseDeadline(raw);
        return d == null ? null : d.date;
    }

    /** Formats a deadline the way v1 stores it. Null becomes {@code ""} (no deadline). */
    @NonNull
    public static String formatDeadline(@Nullable LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.withNano(0).format(DEADLINE_FORMAT);
    }

    /** Deadline from a date and optional time; no time = {@link #ALL_DAY}. Null date = no deadline (""). */
    @NonNull
    public static String formatDeadline(@Nullable LocalDate date, @Nullable LocalTime time) {
        if (date == null) return "";
        LocalTime t = time == null ? ALL_DAY : time.withSecond(0).withNano(0);
        return formatDeadline(date.atTime(t));
    }

    /** Formats a date the way v1 stores {@code Logs.date} / {@code Expenses.date}. */
    @NonNull
    public static String formatDate(@NonNull LocalDate date) {
        return date.format(DATE_FORMAT);
    }
}
