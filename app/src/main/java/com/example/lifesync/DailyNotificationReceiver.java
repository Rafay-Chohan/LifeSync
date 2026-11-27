package com.example.lifesync;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import com.example.lifesync.core.Auth;
import com.example.lifesync.data.Task;
import com.example.lifesync.notify.Reminders;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Daily reminder alarm + re-arming after reboot / app update. (Class name kept from v1 so the
 * existing alarm and manifest entry carry over.) Reads tasks with a single one-shot query: the server
 * if reachable within a few seconds, otherwise Firestore's offline cache.
 */
public class DailyNotificationReceiver extends BroadcastReceiver {

    private static final long SERVER_TIMEOUT_MS = 6000;

    @Override
    public void onReceive(Context context, Intent intent) {
        Context app = context.getApplicationContext();
        String action = intent == null ? null : intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action)) {
            Reminders.schedule(app);
            return;
        }

        // The alarm itself: arm tomorrow's first, then build today's summary.
        Reminders.schedule(app);
        String uid = Auth.uid();
        if (uid == null || !Reminders.canPost(app)) return;

        PendingResult pending = goAsync();
        Query q = FirebaseFirestore.getInstance().collection("Tasks").whereEqualTo("userId", uid);
        AtomicBoolean done = new AtomicBoolean(false);

        Runnable fromCache = () -> q.get(Source.CACHE).addOnCompleteListener(t -> finish(app, t.isSuccessful() ? t.getResult() : null, done, pending));
        Handler timeout = new Handler(Looper.getMainLooper());
        timeout.postDelayed(() -> { if (!done.get()) fromCache.run(); }, SERVER_TIMEOUT_MS);
        q.get(Source.SERVER).addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                timeout.removeCallbacksAndMessages(null);
                finish(app, t.getResult(), done, pending);
            } else if (!done.get()) {
                timeout.removeCallbacksAndMessages(null);
                fromCache.run();
            }
        });
    }

    private static void finish(Context app, QuerySnapshot snap, AtomicBoolean done, PendingResult pending) {
        if (!done.compareAndSet(false, true)) return;
        try {
            if (snap != null) {
                List<Task> tasks = new ArrayList<>();
                for (DocumentSnapshot d : snap.getDocuments()) tasks.add(Task.from(d));
                Reminders.postSummary(app, tasks);
            }
        } finally {
            pending.finish();
        }
    }
}
