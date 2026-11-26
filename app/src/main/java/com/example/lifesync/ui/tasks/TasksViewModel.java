package com.example.lifesync.ui.tasks;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lifesync.R;
import com.example.lifesync.data.Task;
import com.example.lifesync.data.TaskRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TasksViewModel extends AndroidViewModel {

    public abstract static class Row {
        static final int HEADER = 0, TASK = 1, EMPTY = 2;
        abstract int type();
        abstract String key();
    }

    public static final class HeaderRow extends Row {
        @StringRes public final int title;
        public final int count;
        HeaderRow(int title, int count) { this.title = title; this.count = count; }
        int type() { return HEADER; }
        String key() { return "h" + title; }
        @Override public boolean equals(Object o) { return o instanceof HeaderRow && ((HeaderRow) o).title == title && ((HeaderRow) o).count == count; }
        @Override public int hashCode() { return title * 31 + count; }
    }

    public static final class TaskRow extends Row {
        public final Task task;
        public final boolean overdue;
        TaskRow(Task task, boolean overdue) { this.task = task; this.overdue = overdue; }
        int type() { return TASK; }
        String key() { return "t" + task.id; }
        @Override public boolean equals(Object o) { return o instanceof TaskRow && ((TaskRow) o).task.equals(task) && ((TaskRow) o).overdue == overdue; }
        @Override public int hashCode() { return task.hashCode(); }
    }

    public static final class EmptyRow extends Row {
        public final boolean completedTab;
        EmptyRow(boolean completedTab) { this.completedTab = completedTab; }
        int type() { return EMPTY; }
        String key() { return "empty"; }
        @Override public boolean equals(Object o) { return o instanceof EmptyRow && ((EmptyRow) o).completedTab == completedTab; }
        @Override public int hashCode() { return completedTab ? 1 : 0; }
    }

    public static final class Summary {
        public final boolean completedTab;
        public final int count, overdue;
        Summary(boolean completedTab, int count, int overdue) { this.completedTab = completedTab; this.count = count; this.overdue = overdue; }
    }

    private final TaskRepository repo;
    private final MutableLiveData<Boolean> showCompleted = new MutableLiveData<>(false);
    private final MediatorLiveData<List<Row>> rows = new MediatorLiveData<>();
    private final MutableLiveData<Summary> summary = new MutableLiveData<>();

    public TasksViewModel(@NonNull Application app) {
        super(app);
        repo = TaskRepository.get(app);
        rows.addSource(repo.tasks(), x -> rebuild());
        rows.addSource(showCompleted, x -> rebuild());
    }

    public TaskRepository repo() { return repo; }
    public LiveData<List<Row>> rows() { return rows; }
    public LiveData<Summary> summary() { return summary; }
    public LiveData<Boolean> showCompleted() { return showCompleted; }

    public void setShowCompleted(boolean v) {
        if (!Boolean.valueOf(v).equals(showCompleted.getValue())) showCompleted.setValue(v);
    }

    private void rebuild() {
        List<Task> all = repo.tasks().getValue();
        if (all == null) return;
        boolean completedTab = Boolean.TRUE.equals(showCompleted.getValue());
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        List<Row> out = new ArrayList<>();

        if (completedTab) {
            List<Task> done = new ArrayList<>();
            for (Task t : all) if (t.isCompleted()) done.add(t);
            Collections.reverse(done); // latest deadlines first
            for (Task t : done) out.add(new TaskRow(t, false));
            summary.setValue(new Summary(true, done.size(), 0));
        } else {
            List<Task> overdue = new ArrayList<>(), todayL = new ArrayList<>(), tomorrow = new ArrayList<>(),
                    upcoming = new ArrayList<>(), someday = new ArrayList<>();
            for (Task t : all) {
                if (t.isCompleted()) continue;
                if (t.isOverdue(now)) overdue.add(t);
                else if (t.deadline == null) someday.add(t);
                else if (t.deadline.date.equals(today)) todayL.add(t);
                else if (t.deadline.date.equals(today.plusDays(1))) tomorrow.add(t);
                else upcoming.add(t);
            }
            section(out, R.string.tasks_section_overdue, overdue, true);
            section(out, R.string.tasks_section_today, todayL, false);
            section(out, R.string.tasks_section_tomorrow, tomorrow, false);
            section(out, R.string.tasks_section_upcoming, upcoming, false);
            section(out, R.string.tasks_section_someday, someday, false);
            int active = overdue.size() + todayL.size() + tomorrow.size() + upcoming.size() + someday.size();
            summary.setValue(new Summary(false, active, overdue.size()));
        }
        if (out.isEmpty()) out.add(new EmptyRow(completedTab));
        rows.setValue(Collections.unmodifiableList(out));
    }

    private static void section(List<Row> out, int title, List<Task> tasks, boolean overdue) {
        if (tasks.isEmpty()) return;
        out.add(new HeaderRow(title, tasks.size()));
        for (Task t : tasks) out.add(new TaskRow(t, overdue));
    }
}
