package com.example.lifesync.ui.budget;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.Pair;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lifesync.R;
import com.example.lifesync.core.DateRange;
import com.example.lifesync.core.SwipeToDelete;
import com.example.lifesync.core.Undo;
import com.example.lifesync.data.Expense;
import com.example.lifesync.databinding.FragmentBudgetBinding;
import com.example.lifesync.ui.analytics.AnalyticsActivity;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.MaterialDatePicker;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

/**
 * Budget: filter by date range, slim Income · Spent · Left row (tap income to edit), live list grouped
 * by day, add/edit in a sheet, swipe to delete with undo. Analytics opens with the same range.
 */
public class BudgetFragment extends Fragment implements BudgetAdapter.Listener {

    private FragmentBudgetBinding b;
    private BudgetViewModel vm;
    private BudgetAdapter adapter;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        b = FragmentBudgetBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(BudgetViewModel.class);

        adapter = new BudgetAdapter(this);
        b.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.list.setAdapter(adapter);
        b.list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 8) b.addExpense.shrink();
                else if (dy < -8) b.addExpense.extend();
            }
        });
        SwipeToDelete.attach(b.list, new SwipeToDelete.Callbacks() {
            @Override public boolean canSwipe(int position) { return adapter.isExpense(position); }
            @Override public void onSwiped(int position) { deleteWithUndo(adapter.expenseAt(position)); }
        });

        b.addExpense.setOnClickListener(v -> openAdd());
        b.analytics.setOnClickListener(v -> startActivity(new Intent(requireContext(), AnalyticsActivity.class)
                .putExtra(AnalyticsActivity.EXTRA_RANGE, vm.range().getValue().encode())));

        b.ranges.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.rThisMonth) vm.select(DateRange.Preset.THIS_MONTH);
            else if (id == R.id.rLastMonth) vm.select(DateRange.Preset.LAST_MONTH);
            else if (id == R.id.rThreeMonths) vm.select(DateRange.Preset.THREE_MONTHS);
            else if (id == R.id.rThisYear) vm.select(DateRange.Preset.THIS_YEAR);
        });
        b.rCustom.setOnClickListener(v -> pickCustomRange());

        vm.range().observe(getViewLifecycleOwner(), this::renderRange);
        vm.totals().observe(getViewLifecycleOwner(), t -> {
            String count = getString(t.count == 1 ? R.string.budget_count_one : R.string.budget_count_many, t.count);
            b.rangeInfo.setText(t.range.label() + " · " + count);
        });
        vm.rows().observe(getViewLifecycleOwner(), adapter::submitList);
    }

    private void renderRange(DateRange r) {
        int chip = r.preset == DateRange.Preset.LAST_MONTH ? R.id.rLastMonth
                : r.preset == DateRange.Preset.THREE_MONTHS ? R.id.rThreeMonths
                : r.preset == DateRange.Preset.THIS_YEAR ? R.id.rThisYear
                : r.preset == DateRange.Preset.CUSTOM ? R.id.rCustom : R.id.rThisMonth;
        if (b.ranges.getCheckedChipId() != chip) b.ranges.check(chip);
        b.rCustom.setText(r.preset == DateRange.Preset.CUSTOM ? r.label() : getString(R.string.analytics_custom));
    }

    private void pickCustomRange() {
        DateRange r = vm.range().getValue();
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setSelection(new Pair<>(utc(r.from), utc(r.to)))
                .setCalendarConstraints(new CalendarConstraints.Builder().setOpenAt(utc(r.to)).build())
                .build();
        picker.addOnPositiveButtonClickListener(sel -> vm.custom(local(sel.first), local(sel.second)));
        // Cancelling leaves the previous range (and its chip) selected.
        picker.addOnDismissListener(d -> renderRange(vm.range().getValue()));
        picker.show(getChildFragmentManager(), "range");
    }

    private static long utc(LocalDate d) { return d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(); }
    private static LocalDate local(Long ms) { return Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate(); }

    private void deleteWithUndo(Expense e) {
        Map<String, Object> original = vm.repo().deleteExpense(e.id);
        Undo.show(b.getRoot(), b.addExpense, R.string.budget_deleted,
                original == null ? null : () -> vm.repo().restore(e.id, original));
    }

    private void openAdd() {
        if (isAdded() && getChildFragmentManager().findFragmentByTag("expense") == null) {
            ExpenseSheet.newExpense().show(getChildFragmentManager(), "expense");
        }
    }

    @Override
    public void onExpenseClick(@NonNull Expense expense) {
        if (getChildFragmentManager().findFragmentByTag("expense") == null) {
            ExpenseSheet.edit(expense).show(getChildFragmentManager(), "expense");
        }
    }

    @Override
    public void onIncomeClick() {
        if (getChildFragmentManager().findFragmentByTag("income") == null) {
            new IncomeSheet().show(getChildFragmentManager(), "income");
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
