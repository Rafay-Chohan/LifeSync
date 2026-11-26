package com.example.lifesync.ui.home;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.lifesync.MainActivity;
import com.example.lifesync.R;
import com.example.lifesync.core.Auth;
import com.example.lifesync.core.FriendlyDates;
import com.example.lifesync.core.Money;
import com.example.lifesync.databinding.FragmentHomeBinding;
import com.google.android.material.color.MaterialColors;
import com.google.firebase.auth.FirebaseUser;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Home dashboard: greeting, quick add, today's tasks, this month's spending, latest journal entry. */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.date.setText(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())));
        binding.greeting.setText(greeting());

        binding.cardTasks.setOnClickListener(v -> open(R.id.nav_tasks));
        binding.cardBudget.setOnClickListener(v -> open(R.id.nav_budget));
        binding.cardJournal.setOnClickListener(v -> open(R.id.nav_journal));

        HomeViewModel vm = new ViewModelProvider(this).get(HomeViewModel.class);
        vm.tasks().observe(getViewLifecycleOwner(), this::renderTasks);
        vm.month().observe(getViewLifecycleOwner(), this::renderMonth);
        vm.latest().observe(getViewLifecycleOwner(), this::renderLatest);
    }

    private void open(int tabId) {
        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).openTab(tabId);
    }

    private void renderTasks(HomeViewModel.TasksSummary s) {
        List<String> parts = new ArrayList<>();
        if (s.dueToday > 0) parts.add(getString(R.string.home_tasks_due_today, s.dueToday));
        if (s.overdue > 0) parts.add(getString(R.string.home_tasks_overdue, s.overdue));
        if (parts.isEmpty() && s.pending > 0) parts.add(getString(R.string.home_tasks_pending, s.pending));
        binding.tasksSummary.setText(parts.isEmpty()
                ? getString(R.string.home_tasks_summary_none) : String.join(" · ", parts));

        binding.tasksList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int pendingColor = ContextCompat.getColor(requireContext(), R.color.status_pending);
        int missedColor = ContextCompat.getColor(requireContext(), R.color.status_missed);
        for (HomeViewModel.TaskItem t : s.next) {
            View row = inflater.inflate(R.layout.item_home_task, binding.tasksList, false);
            ((TextView) row.findViewById(R.id.name)).setText(t.name);
            TextView due = row.findViewById(R.id.due);
            due.setText(FriendlyDates.deadline(requireContext(), t.deadline));
            if (t.overdue) due.setTextColor(missedColor);
            row.findViewById(R.id.dot).setBackgroundTintList(
                    ColorStateList.valueOf(t.overdue ? missedColor : pendingColor));
            binding.tasksList.addView(row);
        }
        binding.tasksList.setVisibility(s.next.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void renderMonth(HomeViewModel.MonthSummary m) {
        binding.spent.setText(Money.format(m.spent));
        if (m.income <= 0) {
            // No income yet: invite the user to set it right here.
            binding.spentOf.setText(R.string.home_set_income);
            binding.spentOf.setTextColor(MaterialColors.getColor(binding.spentOf, androidx.appcompat.R.attr.colorPrimary));
            binding.cardBudget.setOnClickListener(v -> {
                if (getChildFragmentManager().findFragmentByTag("income") == null) {
                    new com.example.lifesync.ui.budget.IncomeSheet().show(getChildFragmentManager(), "income");
                }
            });
            binding.budgetProgress.setVisibility(View.GONE);
            binding.left.setVisibility(View.GONE);
            return;
        }
        binding.spentOf.setText(getString(R.string.home_spent_of_income, Money.format(m.income)));
        binding.spentOf.setTextColor(MaterialColors.getColor(binding.spentOf, com.google.android.material.R.attr.colorOnSurfaceVariant));
        binding.cardBudget.setOnClickListener(v -> open(R.id.nav_budget));
        binding.budgetProgress.setVisibility(View.VISIBLE);
        binding.left.setVisibility(View.VISIBLE);
        int progress = (int) Math.min(1000, m.spent * 1000 / m.income);
        binding.budgetProgress.setProgressCompat(progress, true);

        long left = m.income - m.spent;
        boolean over = left < 0;
        int good = MaterialColors.getColor(binding.left, com.google.android.material.R.attr.colorTertiary);
        int bad = MaterialColors.getColor(binding.left, androidx.appcompat.R.attr.colorError);
        binding.left.setText(over ? getString(R.string.home_over, Money.format(-left))
                : getString(R.string.home_left, Money.format(left)));
        binding.left.setTextColor(over ? bad : good);
        binding.budgetProgress.setIndicatorColor(over ? bad
                : MaterialColors.getColor(binding.left, androidx.appcompat.R.attr.colorPrimary));
    }

    private void renderLatest(@Nullable HomeViewModel.LatestEntry e) {
        if (e == null) {
            binding.journalTitle.setText(R.string.home_journal_empty);
            binding.journalPreview.setVisibility(View.GONE);
            binding.journalDate.setVisibility(View.GONE);
            return;
        }
        binding.journalTitle.setText(e.title);
        binding.journalPreview.setVisibility(e.body.trim().isEmpty() ? View.GONE : View.VISIBLE);
        binding.journalPreview.setText(e.body.trim().replaceAll("\\s*\\n\\s*", " · "));
        binding.journalDate.setVisibility(e.date == null ? View.GONE : View.VISIBLE);
        if (e.date != null) binding.journalDate.setText(FriendlyDates.day(requireContext(), e.date));
    }

    private String greeting() {
        int hour = LocalTime.now().getHour();
        String part = getString(hour < 12 ? R.string.greeting_morning
                : hour < 17 ? R.string.greeting_afternoon : R.string.greeting_evening);
        FirebaseUser user = Auth.currentUser();
        String name = user != null ? user.getDisplayName() : null;
        if (name == null || name.trim().isEmpty()) return part;
        return getString(R.string.greeting_with_name, part, name.trim().split("\\s+")[0]);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
