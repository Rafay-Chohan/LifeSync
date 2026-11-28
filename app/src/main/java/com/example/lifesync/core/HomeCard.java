package com.example.lifesync.core;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import com.example.lifesync.R;

/** Cards that can appear on Home. Add new ones here; existing users get them appended to their order. */
public enum HomeCard {
    BUDGET(R.string.home_this_month, R.drawable.ic_nav_budget_outlined),
    TASKS(R.string.home_today, R.drawable.ic_nav_tasks_outlined);

    @StringRes public final int title;
    @DrawableRes public final int icon;

    HomeCard(int title, int icon) {
        this.title = title;
        this.icon = icon;
    }
}
