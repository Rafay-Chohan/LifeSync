package com.example.lifesync.core;

import android.app.UiModeManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;

/**
 * Single owner of the app's light/dark setting.
 *
 * <p>The theme is applied exactly once at process start ({@link #applySaved}) and again only when the
 * user changes it ({@link #set}). v1 applied it in several places on every screen creation, which
 * caused the infinite relaunch loop.
 *
 * <p>Migration: v1 stored a boolean {@code dark_mode} (default false = light). If the new key is missing,
 * that value is honoured, so nobody's appearance changes after updating. Fresh installs follow the system.
 */
public final class ThemeSettings {

    public static final int MODE_SYSTEM = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    public static final int MODE_LIGHT = AppCompatDelegate.MODE_NIGHT_NO;
    public static final int MODE_DARK = AppCompatDelegate.MODE_NIGHT_YES;

    private static final String PREFS = "user_prefs";
    private static final String KEY_MODE = "theme_mode";
    private static final String KEY_LEGACY_DARK = "dark_mode";

    private ThemeSettings() {}

    public static int get(@NonNull Context context) {
        SharedPreferences prefs = prefs(context);
        if (prefs.contains(KEY_MODE)) {
            int mode = prefs.getInt(KEY_MODE, MODE_SYSTEM);
            return (mode == MODE_LIGHT || mode == MODE_DARK) ? mode : MODE_SYSTEM;
        }
        if (prefs.contains(KEY_LEGACY_DARK)) {
            return prefs.getBoolean(KEY_LEGACY_DARK, false) ? MODE_DARK : MODE_LIGHT;
        }
        return MODE_SYSTEM;
    }

    /** Call once from {@code Application.onCreate}. */
    public static void applySaved(@NonNull Context context) {
        AppCompatDelegate.setDefaultNightMode(get(context));
        syncSystemSplash(context, get(context));
    }

    /**
     * Android 12+ draws the splash screen itself, before any app code runs, using the night mode it
     * has on record for the app. Telling the system our choice makes the splash match the app theme
     * (instead of always following the phone's dark/light setting).
     */
    private static void syncSystemSplash(@NonNull Context context, int mode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        UiModeManager ui = context.getSystemService(UiModeManager.class);
        if (ui == null) return;
        int sys = mode == MODE_DARK ? UiModeManager.MODE_NIGHT_YES
                : mode == MODE_LIGHT ? UiModeManager.MODE_NIGHT_NO
                : UiModeManager.MODE_NIGHT_AUTO; // follow the phone
        try {
            ui.setApplicationNightMode(sys);
        } catch (RuntimeException ignored) {
            // Some OEM builds don't support per-app night mode; the in-app theme still works.
        }
    }

    /** Saves and applies a new mode. Open activities are recreated once by AppCompat. */
    public static void set(@NonNull Context context, int mode) {
        if (mode == get(context) && prefs(context).contains(KEY_MODE)) return;
        prefs(context).edit().putInt(KEY_MODE, mode).apply();
        syncSystemSplash(context, mode);
        if (AppCompatDelegate.getDefaultNightMode() != mode) {
            AppCompatDelegate.setDefaultNightMode(mode);
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
