package com.example.lifesync.core;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import java.time.LocalTime;

/**
 * Device-only settings (SharedPreferences). Nothing here is stored in Firebase, so these settings
 * can never affect other devices or v1 installs.
 */
public final class AppSettings {

    private static final String PREFS = "user_prefs";
    private static final String KEY_JOURNAL_LOCK = "journal_lock";
    private static final String KEY_REMINDER_ON = "reminder_on";
    private static final String KEY_REMINDER_MINUTES = "reminder_minutes"; // minutes after midnight
    private static final String KEY_ASKED_NOTIFICATIONS = "asked_notifications";

    public static final LocalTime DEFAULT_REMINDER = LocalTime.of(9, 0);

    private AppSettings() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean journalLock(@NonNull Context c) {
        return prefs(c).getBoolean(KEY_JOURNAL_LOCK, false);
    }

    public static void setJournalLock(@NonNull Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_JOURNAL_LOCK, on).apply();
    }

    public static boolean reminderOn(@NonNull Context c) {
        return prefs(c).getBoolean(KEY_REMINDER_ON, true);
    }

    public static void setReminderOn(@NonNull Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_REMINDER_ON, on).apply();
    }

    @NonNull
    public static LocalTime reminderTime(@NonNull Context c) {
        int m = prefs(c).getInt(KEY_REMINDER_MINUTES, DEFAULT_REMINDER.getHour() * 60 + DEFAULT_REMINDER.getMinute());
        return LocalTime.of(m / 60, m % 60);
    }

    public static void setReminderTime(@NonNull Context c, @NonNull LocalTime t) {
        prefs(c).edit().putInt(KEY_REMINDER_MINUTES, t.getHour() * 60 + t.getMinute()).apply();
    }

    /** Whether we already asked for the notification permission once (so we don't nag). */
    public static boolean askedNotifications(@NonNull Context c) {
        return prefs(c).getBoolean(KEY_ASKED_NOTIFICATIONS, false);
    }

    public static void setAskedNotifications(@NonNull Context c) {
        prefs(c).edit().putBoolean(KEY_ASKED_NOTIFICATIONS, true).apply();
    }
}
