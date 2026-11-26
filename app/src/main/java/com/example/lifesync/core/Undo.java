package com.example.lifesync.core;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.example.lifesync.R;
import com.google.android.material.snackbar.Snackbar;

/** The one undo bar used everywhere: 6 seconds, sits above the screen's FAB. */
public final class Undo {
    public static final int DURATION_MS = 6000;

    private Undo() {}

    public static void show(@NonNull View root, @Nullable View anchor, @StringRes int message, @Nullable Runnable undo) {
        Snackbar bar = Snackbar.make(root, message, DURATION_MS);
        if (anchor != null) bar.setAnchorView(anchor);
        if (undo != null) bar.setAction(R.string.undo, v -> undo.run());
        bar.show();
    }
}
