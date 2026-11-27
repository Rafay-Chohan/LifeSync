package com.example.lifesync.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.function.Consumer;

/**
 * Reads {@code Version Info.app_version} (read-only) and tells whether a newer version exists.
 * Bumping that value in Firestore when a release ships is what makes older installs see the notice.
 */
public final class UpdateCheck {
    private UpdateCheck() {}

    /** Calls back with the latest published version, or null if it can't be read. */
    public static void latest(@NonNull Consumer<String> callback) {
        FirebaseFirestore.getInstance().collection("Version Info").limit(1).get()
                .addOnSuccessListener(snap -> {
                    String v = null;
                    for (DocumentSnapshot d : snap.getDocuments()) v = Docs.str(d, "app_version").trim();
                    callback.accept(v == null || v.isEmpty() ? null : v);
                })
                .addOnFailureListener(e -> callback.accept(null));
    }

    /** "2.0" > "1.0.0", "1.10" > "1.9". Missing parts count as 0; non-numeric parts are ignored. */
    public static boolean isNewer(@Nullable String candidate, @NonNull String current) {
        if (candidate == null) return false;
        String[] a = candidate.split("\\."), b = current.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = part(a, i), y = part(b, i);
            if (x != y) return x > y;
        }
        return false;
    }

    private static int part(String[] p, int i) {
        if (i >= p.length) return 0;
        try {
            return Integer.parseInt(p[i].replaceAll("[^0-9]", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
