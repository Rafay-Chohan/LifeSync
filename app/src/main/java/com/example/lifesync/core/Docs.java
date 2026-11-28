package com.example.lifesync.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.firestore.DocumentSnapshot;

/**
 * Tolerant field readers for Firestore documents written by any LifeSync version.
 * Never throw on a missing field or an unexpected type (e.g. a number stored as a double or string).
 */
public final class Docs {
    private Docs() {}

    @NonNull
    public static String str(@NonNull DocumentSnapshot doc, @NonNull String field) {
        Object v = doc.get(field);
        return v == null ? "" : String.valueOf(v);
    }

    public static long num(@NonNull DocumentSnapshot doc, @NonNull String field) {
        return num(doc.get(field));
    }

    public static long num(@Nullable Object v) {
        if (v instanceof Number) return Math.round(((Number) v).doubleValue());
        if (v instanceof String) {
            try {
                return Math.round(Double.parseDouble(((String) v).trim()));
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }
}
