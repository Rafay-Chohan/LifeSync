package com.example.lifesync.ui.home;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.lifesync.core.Auth;
import com.example.lifesync.core.Docs;
import com.example.lifesync.core.LegacyDates;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Home dashboard data. READ-ONLY: live listeners on the user's own Tasks, Expenses, Incomes and Logs.
 * Uses the same queries v1 already runs (so existing indexes and security rules cover them).
 */
public class HomeViewModel extends ViewModel {

    public static final class TaskItem {
        public final String name;
        @Nullable public final LegacyDates.Deadline deadline;
        public final boolean overdue;

        TaskItem(String name, @Nullable LegacyDates.Deadline deadline, boolean overdue) {
            this.name = name;
            this.deadline = deadline;
            this.overdue = overdue;
        }
    }

    public static final class TasksSummary {
        public final int pending;
        public final int dueToday;
        public final int overdue;
        public final List<TaskItem> next; // up to 3, most urgent first

        TasksSummary(int pending, int dueToday, int overdue, List<TaskItem> next) {
            this.pending = pending;
            this.dueToday = dueToday;
            this.overdue = overdue;
            this.next = next;
        }
    }

    public static final class MonthSummary {
        public final long income;
        public final long spent;

        MonthSummary(long income, long spent) {
            this.income = income;
            this.spent = spent;
        }
    }

    public static final class LatestEntry {
        public final String title;
        public final String body;
        @Nullable public final LocalDate date;

        LatestEntry(String title, String body, @Nullable LocalDate date) {
            this.title = title;
            this.body = body;
            this.date = date;
        }
    }

    private final MutableLiveData<TasksSummary> tasks = new MutableLiveData<>();
    private final MutableLiveData<MonthSummary> month = new MutableLiveData<>();
    /** Holds null when the user has no entries yet (after loading). */
    private final MutableLiveData<LatestEntry> latest = new MutableLiveData<>();
    private final MutableLiveData<Boolean> latestLoaded = new MutableLiveData<>(false);

    private final List<ListenerRegistration> listeners = new ArrayList<>();
    private long income;
    private long spent;
    private boolean incomeLoaded;
    private boolean spentLoaded;

    public HomeViewModel() {
        String uid = Auth.uid();
        if (uid == null) return;
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        listeners.add(db.collection("Tasks").whereEqualTo("userId", uid)
                .addSnapshotListener((snap, e) -> {
                    if (snap != null) tasks.setValue(summarizeTasks(snap.getDocuments()));
                }));

        listeners.add(db.collection("Expenses").whereEqualTo("userId", uid)
                .addSnapshotListener((snap, e) -> {
                    if (snap == null) return;
                    YearMonth now = YearMonth.now();
                    long total = 0;
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        LocalDate date = LegacyDates.parseDate(Docs.str(d, "date"));
                        if (date != null && YearMonth.from(date).equals(now)) total += Docs.num(d, "amount");
                    }
                    spent = total;
                    spentLoaded = true;
                    publishMonth();
                }));

        listeners.add(db.collection("Incomes").whereEqualTo("userId", uid)
                .addSnapshotListener((snap, e) -> {
                    if (snap == null) return;
                    long value = 0;
                    for (DocumentSnapshot d : snap.getDocuments()) value = Docs.num(d, "income"); // v1: last wins
                    income = value;
                    incomeLoaded = true;
                    publishMonth();
                }));

        listeners.add(db.collection("Logs").whereEqualTo("userId", uid)
                .orderBy("date", Query.Direction.DESCENDING).limit(1)
                .addSnapshotListener((snap, e) -> {
                    if (snap == null) return;
                    if (snap.isEmpty()) {
                        latest.setValue(null);
                    } else {
                        DocumentSnapshot d = snap.getDocuments().get(0);
                        latest.setValue(new LatestEntry(Docs.str(d, "name"), Docs.str(d, "data"),
                                LegacyDates.parseDate(Docs.str(d, "date"))));
                    }
                    latestLoaded.setValue(true);
                }));
    }

    private void publishMonth() {
        if (incomeLoaded && spentLoaded) month.setValue(new MonthSummary(income, spent));
    }

    @NonNull
    static TasksSummary summarizeTasks(List<DocumentSnapshot> docs) {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        int pending = 0, dueToday = 0, overdue = 0;
        List<TaskItem> open = new ArrayList<>();
        for (DocumentSnapshot d : docs) {
            // Home shows what's still actionable: Pending only (Completed/Missed live in the Tasks tab).
            if (!"Pending".equals(Docs.str(d, "taskStatus"))) continue;
            LegacyDates.Deadline dl = LegacyDates.parseDeadline(Docs.str(d, "taskDeadline"));
            boolean isOverdue = dl != null && dl.effectiveDateTime().isBefore(now);
            pending++;
            if (isOverdue) overdue++;
            else if (dl != null && dl.date.equals(today)) dueToday++;
            open.add(new TaskItem(Docs.str(d, "taskName"), dl, isOverdue));
        }
        // Most urgent first; tasks without a deadline last.
        Collections.sort(open, Comparator.comparing(
                (TaskItem t) -> t.deadline == null ? LocalDateTime.MAX : t.deadline.effectiveDateTime()));
        List<TaskItem> next = new ArrayList<>();
        for (TaskItem t : open) {
            if ("".equals(t.name)) continue;
            next.add(t);
            if (next.size() == 3) break;
        }
        return new TasksSummary(pending, dueToday, overdue, next);
    }

    public LiveData<TasksSummary> tasks() { return tasks; }
    public LiveData<MonthSummary> month() { return month; }
    public LiveData<LatestEntry> latest() { return latest; }
    public LiveData<Boolean> latestLoaded() { return latestLoaded; }

    @Override
    protected void onCleared() {
        for (ListenerRegistration l : listeners) l.remove();
        listeners.clear();
    }
}
