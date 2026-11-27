package com.example.lifesync.data;

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.lifesync.R;
import com.example.lifesync.core.Auth;
import com.example.lifesync.core.LegacyDates;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tasks for the signed-in user.
 *
 * <p><b>v1 contract:</b> exactly v1's fields and types — {@code taskName}, {@code taskStatus}
 * (Pending/Completed/Missed), {@code taskPriority} (int 0–5), {@code taskDeadline}
 * ({@code yyyy-MM-dd HH:mm:ss} or ""), {@code taskDuration} (text), {@code userId}, {@code taskId}.
 * No new fields: v1 rewrites whole task documents, which would drop anything extra.
 */
public final class TaskRepository {

    private static TaskRepository instance;

    private final Context app;
    private final String uid;
    private final CollectionReference ref = FirebaseFirestore.getInstance().collection("Tasks");
    private final LiveDocs<Task> tasks;

    private TaskRepository(Context context, String uid) {
        this.app = context.getApplicationContext();
        this.uid = uid;
        this.tasks = new LiveDocs<>(ref.whereEqualTo("userId", uid), Task::from,
                Comparator.comparing((Task t) -> t.deadline == null ? LocalDateTime.MAX : t.deadline.effectiveDateTime())
                        .thenComparing(t -> -t.priority)
                        .thenComparing(t -> t.name.toLowerCase()))
                .onChange(() -> com.example.lifesync.widget.Widgets.tasksChanged(app));
    }

    @NonNull
    public static synchronized TaskRepository get(@NonNull Context context) {
        String uid = Auth.uid();
        if (uid == null) throw new IllegalStateException("Not signed in");
        if (instance == null || !instance.uid.equals(uid)) instance = new TaskRepository(context, uid);
        return instance;
    }

    /** All tasks, soonest deadline first (no deadline last). Live. */
    public LiveData<List<Task>> tasks() { return tasks; }

    public void add(@NonNull String name, int priority, @Nullable LocalDate date, @Nullable LocalTime time,
                    @NonNull String duration) {
        Map<String, Object> doc = new HashMap<>();
        doc.put("taskName", name);
        doc.put("taskStatus", Task.PENDING);
        doc.put("taskPriority", (long) priority);
        doc.put("taskDeadline", LegacyDates.formatDeadline(date, time));
        doc.put("taskDuration", duration);
        doc.put("userId", uid);
        doc.put("taskId", "");
        ref.add(doc).addOnFailureListener(e -> fail());
    }

    /**
     * Edits details. Unlike v1 this keeps a Completed task completed; a Missed task whose deadline
     * moves into the future becomes Pending again.
     */
    public void update(@NonNull Task old, @NonNull String name, int priority, @Nullable LocalDate date,
                       @Nullable LocalTime time, @NonNull String duration) {
        LocalDateTime due = date == null ? null : date.atTime(time == null ? LocalTime.MAX : time);
        Map<String, Object> changes = new HashMap<>();
        changes.put("taskName", name);
        changes.put("taskPriority", (long) priority);
        changes.put("taskDeadline", LegacyDates.formatDeadline(date, time));
        changes.put("taskDuration", duration);
        if (Task.MISSED.equalsIgnoreCase(old.status) && (due == null || due.isAfter(LocalDateTime.now()))) {
            changes.put("taskStatus", Task.PENDING);
        }
        ref.document(old.id).update(changes).addOnFailureListener(e -> fail());
    }

    /** Toggles done. Re-opening a past-due task marks it Missed, like v1. Returns the previous status. */
    @NonNull
    public String toggleComplete(@NonNull Task t) {
        String next;
        if (t.isCompleted()) {
            boolean pastDue = t.deadline != null && t.deadline.effectiveDateTime().isBefore(LocalDateTime.now());
            next = pastDue ? Task.MISSED : Task.PENDING;
        } else {
            next = Task.COMPLETED;
        }
        setStatus(t.id, next);
        return t.status;
    }

    public void setStatus(@NonNull String id, @NonNull String status) {
        ref.document(id).update("taskStatus", status).addOnFailureListener(e -> fail());
    }

    @Nullable
    public Map<String, Object> delete(@NonNull String id) {
        Map<String, Object> original = tasks.rawCopy(id);
        ref.document(id).delete().addOnFailureListener(e -> fail());
        return original;
    }

    public void restore(@NonNull String id, @NonNull Map<String, Object> original) {
        ref.document(id).set(original).addOnFailureListener(e -> fail());
    }

    private void fail() {
        Toast.makeText(app, R.string.write_failed, Toast.LENGTH_LONG).show();
    }
}
