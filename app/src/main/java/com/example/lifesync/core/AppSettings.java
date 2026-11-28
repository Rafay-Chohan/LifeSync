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
    private static final String KEY_HOME_ORDER = "home_cards_order";   // e.g. "BUDGET,TASKS"
    private static final String KEY_HOME_HIDDEN = "home_cards_hidden"; // e.g. "TASKS"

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

    /** Cards on Home, in display order (new card types are appended automatically). */
    @NonNull
    public static java.util.List<HomeCard> homeOrder(@NonNull Context c) {
        java.util.List<HomeCard> out = new java.util.ArrayList<>();
        for (String name : prefs(c).getString(KEY_HOME_ORDER, "").split(",")) {
            try {
                HomeCard card = HomeCard.valueOf(name.trim());
                if (!out.contains(card)) out.add(card);
            } catch (IllegalArgumentException ignored) {
                // unknown/empty entry
            }
        }
        for (HomeCard card : HomeCard.values()) if (!out.contains(card)) out.add(card);
        return out;
    }

    public static void setHomeOrder(@NonNull Context c, @NonNull java.util.List<HomeCard> order) {
        StringBuilder sb = new StringBuilder();
        for (HomeCard card : order) sb.append(sb.length() == 0 ? "" : ",").append(card.name());
        prefs(c).edit().putString(KEY_HOME_ORDER, sb.toString()).apply();
    }

    public static boolean homeCardVisible(@NonNull Context c, @NonNull HomeCard card) {
        return !java.util.Arrays.asList(prefs(c).getString(KEY_HOME_HIDDEN, "").split(",")).contains(card.name());
    }

    public static void setHomeCardVisible(@NonNull Context c, @NonNull HomeCard card, boolean visible) {
        java.util.Set<String> hidden = new java.util.LinkedHashSet<>(
                java.util.Arrays.asList(prefs(c).getString(KEY_HOME_HIDDEN, "").split(",")));
        hidden.remove("");
        if (visible) hidden.remove(card.name()); else hidden.add(card.name());
        prefs(c).edit().putString(KEY_HOME_HIDDEN, String.join(",", hidden)).apply();
    }

    /** Whether we already asked for the notification permission once (so we don't nag). */
    public static boolean askedNotifications(@NonNull Context c) {
        return prefs(c).getBoolean(KEY_ASKED_NOTIFICATIONS, false);
    }

    public static void setAskedNotifications(@NonNull Context c) {
        prefs(c).edit().putBoolean(KEY_ASKED_NOTIFICATIONS, true).apply();
    }
}
