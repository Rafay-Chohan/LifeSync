package com.example.lifesync.ui.budget;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lifesync.core.DateRange;
import com.example.lifesync.core.IncomeMath;
import com.example.lifesync.data.BudgetRepository;
import com.example.lifesync.data.Expense;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class BudgetViewModel extends AndroidViewModel {

    /** Rows of the Budget list: summary card, day headers, expenses, or an empty state. */
    public abstract static class Row {
        static final int SUMMARY = 0, DAY = 1, EXPENSE = 2, EMPTY = 3;
        abstract int type();
        abstract String key();
    }

    public static final class SummaryRow extends Row {
        public final long spent;
        /** Monthly income prorated to the selected range (0 = not set). */
        public final long income;
        SummaryRow(long spent, long income) { this.spent = spent; this.income = income; }
        int type() { return SUMMARY; }
        String key() { return "summary"; }
        @Override public boolean equals(Object o) {
            return o instanceof SummaryRow && ((SummaryRow) o).spent == spent && ((SummaryRow) o).income == income;
        }
        @Override public int hashCode() { return (int) (spent * 31 + income); }
    }

    public static final class DayRow extends Row {
        public final LocalDate date; // null = undated (very old data)
        public final long total;
        DayRow(LocalDate date, long total) { this.date = date; this.total = total; }
        int type() { return DAY; }
        String key() { return "day:" + date; }
        @Override public boolean equals(Object o) {
            return o instanceof DayRow && ((DayRow) o).total == total && java.util.Objects.equals(((DayRow) o).date, date);
        }
        @Override public int hashCode() { return key().hashCode(); }
    }

    public static final class ExpenseRow extends Row {
        public final Expense expense;
        ExpenseRow(Expense e) { this.expense = e; }
        int type() { return EXPENSE; }
        String key() { return "exp:" + expense.id; }
        @Override public boolean equals(Object o) { return o instanceof ExpenseRow && ((ExpenseRow) o).expense.equals(expense); }
        @Override public int hashCode() { return expense.hashCode(); }
    }

    public static final class EmptyRow extends Row {
        public final DateRange range;
        EmptyRow(DateRange range) { this.range = range; }
        int type() { return EMPTY; }
        String key() { return "empty"; }
        @Override public boolean equals(Object o) { return o instanceof EmptyRow && ((EmptyRow) o).range.equals(range); }
        @Override public int hashCode() { return range.hashCode(); }
    }

    /** Count/total line under the filter. */
    public static final class Totals {
        public final DateRange range;
        public final int count;
        Totals(DateRange range, int count) { this.range = range; this.count = count; }
    }

    private final BudgetRepository repo;
    private final MutableLiveData<DateRange> range =
            new MutableLiveData<>(DateRange.of(DateRange.Preset.THIS_MONTH, LocalDate.now()));
    private final MediatorLiveData<List<Row>> rows = new MediatorLiveData<>();
    private final MutableLiveData<Totals> totals = new MutableLiveData<>();

    public BudgetViewModel(@NonNull Application app) {
        super(app);
        repo = BudgetRepository.get(app);
        rows.addSource(repo.expenses(), x -> rebuild());
        rows.addSource(repo.income(), x -> rebuild());
        rows.addSource(range, x -> rebuild());
    }

    public BudgetRepository repo() { return repo; }
    public LiveData<DateRange> range() { return range; }
    public LiveData<List<Row>> rows() { return rows; }
    public LiveData<Totals> totals() { return totals; }

    public void select(DateRange.Preset preset) {
        DateRange r = DateRange.of(preset, LocalDate.now());
        if (!r.equals(range.getValue())) range.setValue(r);
    }

    public void custom(LocalDate from, LocalDate to) {
        range.setValue(DateRange.custom(from, to));
    }

    private void rebuild() {
        List<Expense> all = repo.expenses().getValue();
        if (all == null) return; // still loading
        Long monthly = repo.income().getValue();
        DateRange r = range.getValue();

        List<Expense> inMonth = new ArrayList<>();
        long spent = 0;
        for (Expense e : all) {
            if (e.date != null && r.contains(e.date)) {
                inMonth.add(e);
                spent += e.amount;
            }
        }
        totals.setValue(new Totals(r, inMonth.size()));
        List<Row> out = new ArrayList<>();
        out.add(new SummaryRow(spent, IncomeMath.incomeFor(r.from, r.to, monthly == null ? 0 : monthly)));
        if (inMonth.isEmpty()) {
            out.add(new EmptyRow(r));
        } else {
            LocalDate current = null;
            int headerIndex = -1;
            long dayTotal = 0;
            for (Expense e : inMonth) { // already newest first
                if (!e.date.equals(current)) {
                    if (headerIndex >= 0) out.set(headerIndex, new DayRow(current, dayTotal));
                    current = e.date;
                    dayTotal = 0;
                    headerIndex = out.size();
                    out.add(null);
                }
                dayTotal += e.amount;
                out.add(new ExpenseRow(e));
            }
            out.set(headerIndex, new DayRow(current, dayTotal));
        }
        rows.setValue(Collections.unmodifiableList(out));
    }
}
