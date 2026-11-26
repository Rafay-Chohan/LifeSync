package com.example.lifesync.ui.analytics;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.lifesync.core.DateRange;
import com.example.lifesync.data.BudgetRepository;
import com.example.lifesync.data.Expense;

import java.time.LocalDate;
import java.util.List;

public class AnalyticsViewModel extends AndroidViewModel {

    private final BudgetRepository repo;
    private final MutableLiveData<DateRange> range = new MutableLiveData<>();
    private final MediatorLiveData<Report> report = new MediatorLiveData<>();

    public AnalyticsViewModel(@NonNull Application app) {
        super(app);
        repo = BudgetRepository.get(app);
        report.addSource(repo.expenses(), x -> recompute());
        report.addSource(repo.income(), x -> recompute());
        report.addSource(range, x -> recompute());
    }

    /** Starts with the range Budget was showing. Keeps the user's choice across rotation. */
    public void init(@NonNull DateRange initial) {
        if (range.getValue() == null) range.setValue(initial);
    }

    public void select(@NonNull DateRange.Preset p) {
        DateRange r = DateRange.of(p, LocalDate.now());
        if (!r.equals(range.getValue())) range.setValue(r);
    }

    public void custom(@NonNull LocalDate from, @NonNull LocalDate to) {
        range.setValue(DateRange.custom(from, to));
    }

    public LiveData<DateRange> range() { return range; }
    public LiveData<Report> report() { return report; }

    private void recompute() {
        List<Expense> all = repo.expenses().getValue();
        DateRange r = range.getValue();
        if (all == null || r == null) return;
        Long income = repo.income().getValue();
        report.setValue(Report.compute(all, r.from, r.to, income == null ? 0 : income, LocalDate.now()));
    }
}
