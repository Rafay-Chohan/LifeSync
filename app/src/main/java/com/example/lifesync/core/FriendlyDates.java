package com.example.lifesync.core;

import android.content.Context;
import android.text.format.DateFormat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lifesync.R;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Human-friendly dates: "Today, 9:00 PM", "Tomorrow", "Mon, 1 Dec". Follows the device's 12/24h setting. */
public final class FriendlyDates {
    private FriendlyDates() {}

    @NonNull
    public static String deadline(@NonNull Context context, @Nullable LegacyDates.Deadline d) {
        if (d == null) return context.getString(R.string.home_no_deadline);
        String day = day(context, d.date);
        if (!d.hasTime()) return day;
        return day + ", " + time(context, d.time);
    }

    @NonNull
    public static String day(@NonNull Context context, @NonNull LocalDate date) {
        LocalDate today = LocalDate.now();
        if (date.equals(today)) return context.getString(R.string.due_today);
        if (date.equals(today.plusDays(1))) return context.getString(R.string.due_tomorrow);
        if (date.equals(today.minusDays(1))) return context.getString(R.string.due_yesterday);
        String pattern = date.getYear() == today.getYear() ? "EEE, d MMM" : "d MMM yyyy";
        return date.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()));
    }

    @NonNull
    public static String time(@NonNull Context context, @NonNull LocalTime time) {
        String pattern = DateFormat.is24HourFormat(context) ? "HH:mm" : "h:mm a";
        return time.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()));
    }
}
