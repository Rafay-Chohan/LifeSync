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

    /** Which tasks the list shows. */
    public enum Filter { ALL, ACTIVE, COMPLETED }

    public static final class EmptyRow extends Row {
        public final Filter filter;
        EmptyRow(Filter filter) { this.filter = filter; }
        int type() { return EMPTY; }
        String key() { return "empty"; }
        @Override public boolean equals(Object o) { return o instanceof EmptyRow && ((EmptyRow) o).filter == filter; }
        @Override public int hashCode() { return filter.hashCode(); }
    }

    public static final class Summary {
        public final Filter filter;
        public final int active, overdue, completed;
        Summary(Filter filter, int active, int overdue, int completed) {
            this.filter = filter; this.active = active; this.overdue = overdue; this.completed = completed;
        }
    }

    private final TaskRepository repo;
    private final MutableLiveData<Filter> filter = new MutableLiveData<>(Filter.ALL);
    private final MediatorLiveData<List<Row>> rows = new MediatorLiveData<>();
    private final MutableLiveData<Summary> summary = new MutableLiveData<>();

    public TasksViewModel(@NonNull Application app) {
        super(app);
        repo = TaskRepository.get(app);
        rows.addSource(repo.tasks(), x -> rebuild());
        rows.addSource(filter, x -> rebuild());
    }

    public TaskRepository repo() { return repo; }
    public LiveData<List<Row>> rows() { return rows; }
    public LiveData<Summary> summary() { return summary; }
    public LiveData<Filter> filter() { return filter; }

    public void setFilter(@NonNull Filter f) {
        if (f != filter.getValue()) filter.setValue(f);
    }

    private void rebuild() {
        List<Task> all = repo.tasks().getValue();
        if (all == null) return;
        Filter f = filter.getValue() == null ? Filter.ALL : filter.getValue();
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();

        List<Task> overdue = new ArrayList<>(), todayL = new ArrayList<>(), tomorrow = new ArrayList<>(),
                upcoming = new ArrayList<>(), someday = new ArrayList<>(), done = new ArrayList<>();
        for (Task t : all) {
            if (t.isCompleted()) done.add(t);
            else if (t.isOverdue(now)) overdue.add(t);
            else if (t.deadline == null) someday.add(t);
            else if (t.deadline.date.equals(today)) todayL.add(t);
            else if (t.deadline.date.equals(today.plusDays(1))) tomorrow.add(t);
            else upcoming.add(t);
        }
        Collections.reverse(done); // most recent deadlines first
        int active = overdue.size() + todayL.size() + tomorrow.size() + upcoming.size() + someday.size();
        summary.setValue(new Summary(f, active, overdue.size(), done.size()));

        List<Row> out = new ArrayList<>();
        if (f != Filter.COMPLETED) {
            section(out, R.string.tasks_section_overdue, overdue, true);
            section(out, R.string.tasks_section_today, todayL, false);
            section(out, R.string.tasks_section_tomorrow, tomorrow, false);
            section(out, R.string.tasks_section_upcoming, upcoming, false);
            section(out, R.string.tasks_section_someday, someday, false);
        }
        if (f == Filter.ALL) {
            section(out, R.string.tasks_completed, done, false); // completed always at the bottom
        } else if (f == Filter.COMPLETED) {
            for (Task t : done) out.add(new TaskRow(t, false));
        }
        if (out.isEmpty()) out.add(new EmptyRow(f));
        rows.setValue(Collections.unmodifiableList(out));
    }

    private static void section(List<Row> out, int title, List<Task> tasks, boolean overdue) {
        if (tasks.isEmpty()) return;
        out.add(new HeaderRow(title, tasks.size()));
        for (Task t : tasks) out.add(new TaskRow(t, overdue));
    }
}
