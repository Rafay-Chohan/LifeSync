package com.example.lifesync.data;

import android.content.Context;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.lifesync.R;

import java.util.Locale;
import java.util.Objects;

/**
 * An expense's category: either a built-in {@link Category} or a user-created one ("Xyz").
 *
 * <p>Custom categories are stored as plain text in the existing {@code category} field — the same way
 * v1 already stores and displays unknown categories — so there's no new field or collection. They live
 * inside the user's own expense documents, so only that account (on any of its devices) ever sees them.
 */
public final class CategoryRef {

    /** Colour slots custom categories can take (stable per name). */
    private static final int[] CUSTOM_COLORS = {
            R.color.cat_9, R.color.cat_10, R.color.cat_11, R.color.cat_12, R.color.cat_13, R.color.cat_14,
            R.color.cat_15, R.color.cat_16, R.color.cat_1, R.color.cat_2, R.color.cat_3, R.color.cat_4,
            R.color.cat_5, R.color.cat_6, R.color.cat_8};

    @Nullable public final Category known;
    /** The user's own spelling, for custom categories (null for built-in ones). */
    @Nullable public final String custom;

    private CategoryRef(@Nullable Category known, @Nullable String custom) {
        this.known = known;
        this.custom = custom;
    }

    /** From the stored text. Empty/blank becomes Other; unknown text becomes a custom category. */
    @NonNull
    public static CategoryRef fromStored(@Nullable String raw) {
        Category k = Category.fromStoredOrNull(raw);
        if (k != null) return new CategoryRef(k, null);
        String t = raw == null ? "" : raw.trim();
        return t.isEmpty() ? new CategoryRef(Category.OTHER, null) : new CategoryRef(null, t);
    }

    @NonNull
    public static CategoryRef of(@NonNull Category c) {
        return new CategoryRef(c, null);
    }

    public boolean isCustom() {
        return custom != null;
    }

    /** What gets written to Firestore. */
    @NonNull
    public String stored() {
        return known != null ? known.stored : custom;
    }

    /** Grouping key: custom names group case-insensitively ("Cat" and "cat" are one category). */
    @NonNull
    public String key() {
        return known != null ? "k:" + known.name() : "c:" + custom.toLowerCase(Locale.ROOT);
    }

    @NonNull
    public String label(@NonNull Context c) {
        return known != null ? c.getString(known.label) : custom;
    }

    @DrawableRes
    public int icon() {
        return known != null ? known.icon : R.drawable.ic_cat_custom;
    }

    @ColorInt
    public int color(@NonNull Context c) {
        if (known != null) return ContextCompat.getColor(c, known.color);
        int slot = Math.floorMod(custom.toLowerCase(Locale.ROOT).hashCode(), CUSTOM_COLORS.length);
        return ContextCompat.getColor(c, CUSTOM_COLORS[slot]);
    }

    /** Chart order: built-ins in their fixed order, then custom ones alphabetically. */
    public int sortRank() {
        return known != null ? known.ordinal() : Category.values().length;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CategoryRef && key().equals(((CategoryRef) o).key());
    }

    @Override
    public int hashCode() {
        return Objects.hash(key());
    }
}
