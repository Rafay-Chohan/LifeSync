package com.example.lifesync;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import androidx.core.content.ContextCompat;

import com.example.lifesync.core.Auth;
import com.example.lifesync.core.FriendlyDates;
import com.example.lifesync.data.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Supplies the Tasks widget's rows. {@link #onDataSetChanged} runs on a background thread and may
 * block, so it loads synchronously (server, falling back to the offline cache) — v1 started an async
 * load here, which is why its widget always showed stale or empty data.
 */
public class TaskRemoteViewsFactory implements RemoteViewsService.RemoteViewsFactory {

    private static final int MAX_ROWS = 20;
    private static volatile String subtitle = "";

    private final Context context;
    private final List<Task> rows = new ArrayList<>();
    private final List<Boolean> overdueFlags = new ArrayList<>();

    TaskRemoteViewsFactory(Context context, Intent intent) {
        this.context = context.getApplicationContext();
    }

    static String lastSubtitle(Context c) {
        return subtitle;
    }

    @Override public void onCreate() {}

    @Override
    public void onDataSetChanged() {
        List<Task> loaded = load();
        LocalDateTime now = LocalDateTime.now();
        List<Task> open = new ArrayList<>();
        if (loaded != null) for (Task t : loaded) if (!t.isCompleted()) open.add(t);
        open.sort(Comparator.comparing((Task t) -> !t.isOverdue(now))
                .thenComparing(t -> t.deadline == null ? LocalDateTime.MAX : t.deadline.effectiveDateTime()));

        rows.clear();
        overdueFlags.clear();
        int overdue = 0;
        for (Task t : open) {
            boolean late = t.isOverdue(now);
            if (late) overdue++;
            if (rows.size() < MAX_ROWS) {
                rows.add(t);
                overdueFlags.add(late);
            }
        }
        if (loaded == null) subtitle = context.getString(R.string.widget_sign_in);
        else if (overdue > 0) subtitle = context.getString(R.string.widget_tasks_count_overdue, open.size(), overdue);
        else subtitle = context.getString(R.string.widget_tasks_count, open.size());

        // The count lives in the header (outside the list): refresh headers now that data is in.
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(context);
        int[] ids = m.getAppWidgetIds(new android.content.ComponentName(context, TaskWidget.class));
        if (ids.length > 0) TaskWidget.updateAll(context, m, ids);
    }

    /** Null when signed out or nothing could be read. */
    private List<Task> load() {
        String uid = Auth.uid();
        if (uid == null) return null;
        com.google.firebase.firestore.Query q =
                FirebaseFirestore.getInstance().collection("Tasks").whereEqualTo("userId", uid);
        QuerySnapshot snap;
        try {
            snap = Tasks.await(q.get(Source.SERVER), 6, TimeUnit.SECONDS);
        } catch (Exception offlineOrSlow) {
            try {
                snap = Tasks.await(q.get(Source.CACHE), 3, TimeUnit.SECONDS);
            } catch (Exception none) {
                return null;
            }
        }
        List<Task> out = new ArrayList<>();
        for (DocumentSnapshot d : snap.getDocuments()) out.add(Task.from(d));
        return out;
    }

    @Override
    public RemoteViews getViewAt(int position) {
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_task_item);
        if (position >= rows.size()) return v;
        Task t = rows.get(position);
        boolean late = overdueFlags.get(position);
        v.setTextViewText(R.id.widgetTaskName, t.name);
        v.setTextViewText(R.id.widgetTaskDue, t.deadline == null ? "" : FriendlyDates.deadline(context, t.deadline));
        int dueColor;
        if (late) dueColor = ContextCompat.getColor(context, R.color.status_missed);
        else if (t.deadline != null && t.deadline.date.equals(LocalDate.now())) dueColor = ContextCompat.getColor(context, R.color.status_pending);
        else dueColor = ContextCompat.getColor(context, R.color.md_onSurfaceVariant);
        v.setTextColor(R.id.widgetTaskDue, dueColor);
        v.setInt(R.id.widgetDot, "setColorFilter", late
                ? ContextCompat.getColor(context, R.color.status_missed)
                : ContextCompat.getColor(context, R.color.status_pending));
        v.setOnClickFillInIntent(R.id.widgetItem, new Intent()); // template opens the Tasks tab
        return v;
    }

    @Override public int getCount() { return rows.size(); }
    @Override public RemoteViews getLoadingView() { return null; }
    @Override public int getViewTypeCount() { return 1; }
    @Override public long getItemId(int position) { return rows.get(position).id.hashCode(); }
    @Override public boolean hasStableIds() { return true; }
    @Override public void onDestroy() { rows.clear(); }
}
