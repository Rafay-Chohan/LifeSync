package com.example.lifesync.data;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.example.lifesync.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Built-in expense categories. {@link #stored} is the exact string written to {@code Expenses.category}
 * (v1's eight values are unchanged; newer ones are plain readable words, which v1 simply displays).
 * Every category has its own colour (16-colour set validated for colour-blind separation on adjacent
 * pairs, light + dark); names and icons always accompany colour, so identity never relies on colour alone.
 * User-created categories are handled by {@link CategoryRef}.
 */
public enum Category {
    // Declared in chart order (the colour palette is validated for neighbours in this order).
    FOOD("Food", R.string.cat_food, R.drawable.ic_cat_food, R.color.cat_1),
    SUBSCRIPTIONS("Subscriptions", R.string.cat_subscriptions, R.drawable.ic_cat_subscriptions, R.color.cat_2),
    TRANSPORTATION("Transportation", R.string.cat_transport, R.drawable.ic_cat_transport, R.color.cat_3),
    BILLS("Bills", R.string.cat_bills, R.drawable.ic_cat_bills, R.color.cat_4),
    HEALTHCARE("HealthCare", R.string.cat_health, R.drawable.ic_cat_health, R.color.cat_5),
    INVESTMENTS("Investments", R.string.cat_investments, R.drawable.ic_cat_investments, R.color.cat_6),
    OTHER("Other", R.string.cat_other, R.drawable.ic_cat_other, R.color.cat_7),
    ENTERTAINMENT("Entertainment", R.string.cat_entertainment, R.drawable.ic_cat_entertainment, R.color.cat_8),
    RENT("Rent", R.string.cat_rent, R.drawable.ic_cat_rent, R.color.cat_9),
    SHOPPING("Shopping", R.string.cat_shopping, R.drawable.ic_cat_shopping, R.color.cat_10),
    CLOTHES("Clothes", R.string.cat_clothes, R.drawable.ic_cat_clothes, R.color.cat_11),
    EDUCATION("Education", R.string.cat_education, R.drawable.ic_cat_education, R.color.cat_12),
    GAMES("Games", R.string.cat_games, R.drawable.ic_cat_games, R.color.cat_13),
    TRAVEL("Travel", R.string.cat_travel, R.drawable.ic_cat_travel, R.color.cat_14),
    GIFTS("Gifts", R.string.cat_gifts, R.drawable.ic_cat_gifts, R.color.cat_15),
    PERSONAL_CARE("Personal Care", R.string.cat_personal, R.drawable.ic_cat_personal, R.color.cat_16);

    @NonNull public final String stored;
    @StringRes public final int label;
    @DrawableRes public final int icon;
    @ColorRes public final int color;

    Category(@NonNull String stored, int label, int icon, int color) {
        this.stored = stored;
        this.label = label;
        this.icon = icon;
        this.color = color;
    }

    /** Known category for a stored value, or null for legacy free-text / empty values. */
    @Nullable
    public static Category fromStoredOrNull(@Nullable String value) {
        if (value == null) return null;
        String v = value.trim();
        for (Category c : values()) if (c.stored.equalsIgnoreCase(v)) return c;
        return null;
    }

    /** Same as {@link #fromStoredOrNull} but folds unknown values into {@link #OTHER}. */
    @NonNull
    public static Category fromStored(@Nullable String value) {
        Category c = fromStoredOrNull(value);
        return c == null ? OTHER : c;
    }

    /** Picker order: alphabetical by label, "Other" last. Labels need a context, so callers sort by label. */
    @NonNull
    public static List<Category> pickerOrder(@NonNull java.util.function.Function<Category, String> labelOf) {
        List<Category> list = new ArrayList<>();
        for (Category c : values()) if (c != OTHER) list.add(c);
        Collections.sort(list, (a, b) -> labelOf.apply(a).compareToIgnoreCase(labelOf.apply(b)));
        list.add(OTHER);
        return list;
    }
}
