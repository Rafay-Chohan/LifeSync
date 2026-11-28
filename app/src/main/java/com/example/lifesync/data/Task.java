package com.example.lifesync.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lifesync.core.Docs;
import com.example.lifesync.core.LegacyDates;
import com.google.firebase.firestore.DocumentSnapshot;

import java.time.LocalDateTime;
import java.util.Objects;

/** Immutable view of one {@code Tasks} document, read tolerantly from any app version. */
public final class Task {
    public static final String PENDING = "Pending", COMPLETED = "Completed", MISSED = "Missed";

    @NonNull public final String id;
    @NonNull public final String name;
    @NonNull public final String status;       // stored value: Pending / Completed / Missed
    public final int priority;                 // 0 = none, 1 (lowest) – 5 (highest)
    @Nullable public final LegacyDates.Deadline deadline;
    @NonNull public final String duration;     // stored as text by v1, e.g. "2" or "1.5" (hours); "" = none

    public Task(@NonNull String id, @NonNull String name, @NonNull String status, int priority,
                @Nullable LegacyDates.Deadline deadline, @NonNull String duration) {
        this.id = id;
        this.name = name;
        this.status = status;
        this.priority = priority;
        this.deadline = deadline;
        this.duration = duration;
    }

    @NonNull
    public static Task from(@NonNull DocumentSnapshot d) {
        return new Task(d.getId(), Docs.str(d, "taskName"), Docs.str(d, "taskStatus"),
                (int) Docs.num(d, "taskPriority"), LegacyDates.parseDeadline(Docs.str(d, "taskDeadline")),
                Docs.str(d, "taskDuration").trim());
    }

    public boolean isCompleted() {
        return COMPLETED.equalsIgnoreCase(status);
    }

    /** Not done and either marked Missed (by v1) or past its deadline. */
    public boolean isOverdue(@NonNull LocalDateTime now) {
        if (isCompleted()) return false;
        return MISSED.equalsIgnoreCase(status) || (deadline != null && deadline.effectiveDateTime().isBefore(now));
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Task)) return false;
        Task t = (Task) o;
        return priority == t.priority && id.equals(t.id) && name.equals(t.name) && status.equals(t.status)
                && duration.equals(t.duration)
                && Objects.equals(deadline == null ? null : deadline.effectiveDateTime(),
                t.deadline == null ? null : t.deadline.effectiveDateTime());
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, status, priority, duration);
    }
}
