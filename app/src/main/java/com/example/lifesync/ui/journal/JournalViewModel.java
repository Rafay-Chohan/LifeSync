package com.example.lifesync.ui.journal;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lifesync.data.JournalEntry;
import com.example.lifesync.data.JournalRepository;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class JournalViewModel extends AndroidViewModel {

    public abstract static class Row {
        static final int MONTH = 0, ENTRY = 1, EMPTY = 2;
        abstract int type();
        abstract String key();
    }

    public static final class MonthRow extends Row {
        public final YearMonth month; // null = undated
        public final int count;
        MonthRow(YearMonth month, int count) { this.month = month; this.count = count; }
        int type() { return MONTH; }
        String key() { return "m" + month; }
        @Override public boolean equals(Object o) { return o instanceof MonthRow && Objects.equals(((MonthRow) o).month, month) && ((MonthRow) o).count == count; }
        @Override public int hashCode() { return Objects.hash(month, count); }
    }

    public static final class EntryRow extends Row {
        public final JournalEntry entry;
        EntryRow(JournalEntry e) { this.entry = e; }
        int type() { return ENTRY; }
        String key() { return "e" + entry.id; }
        @Override public boolean equals(Object o) { return o instanceof EntryRow && ((EntryRow) o).entry.equals(entry); }
        @Override public int hashCode() { return entry.hashCode(); }
    }

    public static final class EmptyRow extends Row {
        public final String query; // "" = no entries at all
        EmptyRow(String query) { this.query = query; }
        int type() { return EMPTY; }
        String key() { return "empty"; }
        @Override public boolean equals(Object o) { return o instanceof EmptyRow && ((EmptyRow) o).query.equals(query); }
        @Override public int hashCode() { return query.hashCode(); }
    }

    private final JournalRepository repo;
    private final MutableLiveData<String> query = new MutableLiveData<>("");
    private final MediatorLiveData<List<Row>> rows = new MediatorLiveData<>();
    private final MutableLiveData<Integer> count = new MutableLiveData<>();

    public JournalViewModel(@NonNull Application app) {
        super(app);
        repo = JournalRepository.get(app);
        rows.addSource(repo.entries(), x -> rebuild());
        rows.addSource(query, x -> rebuild());
    }

    public JournalRepository repo() { return repo; }
    public LiveData<List<Row>> rows() { return rows; }
    public LiveData<Integer> count() { return count; }

    public void setQuery(@NonNull String q) {
        if (!q.equals(query.getValue())) query.setValue(q);
    }

    private void rebuild() {
        List<JournalEntry> all = repo.entries().getValue();
        if (all == null) return;
        String q = query.getValue() == null ? "" : query.getValue().trim();
        List<JournalEntry> shown = new ArrayList<>();
        for (JournalEntry e : all) if (e.matches(q)) shown.add(e);
        count.setValue(shown.size());

        List<Row> out = new ArrayList<>();
        int i = 0;
        while (i < shown.size()) { // already newest first; group by month
            YearMonth m = shown.get(i).date == null ? null : YearMonth.from(shown.get(i).date);
            int j = i;
            while (j < shown.size() && Objects.equals(m, shown.get(j).date == null ? null : YearMonth.from(shown.get(j).date))) j++;
            out.add(new MonthRow(m, j - i));
            for (int k = i; k < j; k++) out.add(new EntryRow(shown.get(k)));
            i = j;
        }
        if (out.isEmpty()) out.add(new EmptyRow(q));
        rows.setValue(Collections.unmodifiableList(out));
    }
}
