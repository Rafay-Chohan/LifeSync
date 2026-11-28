package com.example.lifesync.ui.budget;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lifesync.R;
import com.example.lifesync.core.BaseSheet;
import com.example.lifesync.data.BudgetRepository;
import com.example.lifesync.databinding.SheetIncomeBinding;

/** Edit the monthly income (stored exactly like v1: one {@code Incomes} doc per user). */
public class IncomeSheet extends BaseSheet {

    private SheetIncomeBinding b;

    /** Setting income for the first time opens the keyboard; changing an existing one doesn't. */
    @Override
    protected boolean showKeyboard() {
        Long current = BudgetRepository.get(requireContext()).income().getValue();
        return current == null || current <= 0;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        b = SheetIncomeBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Long current = BudgetRepository.get(requireContext()).income().getValue();
        if (savedInstanceState == null && current != null && current > 0) {
            b.income.setText(String.valueOf(current));
            b.income.setSelection(b.income.length());
        }
        b.save.setOnClickListener(v -> save());
        b.income.setOnEditorActionListener((v, id, e) -> {
            if (id == EditorInfo.IME_ACTION_DONE) { save(); return true; }
            return false;
        });
        if (showKeyboard()) b.income.requestFocus();
    }

    private void save() {
        String text = b.income.getText() == null ? "" : b.income.getText().toString().trim();
        long value;
        try {
            value = text.isEmpty() ? 0 : Long.parseLong(text);
        } catch (NumberFormatException e) {
            value = -1;
        }
        if (value < 0) {
            b.incomeLayout.setError(getString(R.string.income_error));
            return;
        }
        BudgetRepository.get(requireContext()).setIncome(value);
        dismiss();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
