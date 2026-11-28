package com.example.lifesync.core;

import android.content.Context;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.example.lifesync.R;

/**
 * Green → amber → red as spending uses up income, using the app's status colours
 * (same language as tasks: completed / pending / missed).
 * Used on Home, Analytics and the widget — not on Budget's Income · Spent · Saved cards.
 */
public final class BudgetColors {

    /** Share of income spent at which the colour turns amber. */
    public static final double WARN_AT = 0.75;

    private BudgetColors() {}

    @ColorInt
    public static int forUsage(@NonNull Context c, long spent, long income) {
        if (income <= 0) return ContextCompat.getColor(c, R.color.md_primary);
        double used = (double) spent / income;
        if (used > 1.0) return ContextCompat.getColor(c, R.color.status_missed);
        if (used >= WARN_AT) return ContextCompat.getColor(c, R.color.status_pending);
        return ContextCompat.getColor(c, R.color.status_completed);
    }
}
