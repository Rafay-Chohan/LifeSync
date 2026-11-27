package com.example.lifesync.ui.budget;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.lifesync.R;
import com.example.lifesync.core.BaseSheet;
import com.example.lifesync.core.FriendlyDates;
import com.example.lifesync.data.BudgetRepository;
import com.example.lifesync.data.Category;
import com.example.lifesync.data.Expense;
import com.example.lifesync.databinding.SheetExpenseBinding;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Add / edit an expense. Opens with the keyboard on the amount field. */
public class ExpenseSheet extends BaseSheet {

    private static final String ARG_ID = "id", ARG_NAME = "name", ARG_AMOUNT = "amount",
            ARG_DATE = "date", ARG_CATEGORY = "category";
    private static final String STATE_DATE = "state_date";

    private SheetExpenseBinding b;
    private LocalDate date = LocalDate.now();
    @NonNull private String selectedStored = Category.OTHER.stored;

    public static ExpenseSheet newExpense() {
        return new ExpenseSheet();
    }

    public static ExpenseSheet edit(@NonNull Expense e) {
        Bundle args = new Bundle();
        args.putString(ARG_ID, e.id);
        args.putString(ARG_NAME, e.name);
        args.putLong(ARG_AMOUNT, e.amount);
        if (e.date != null) args.putString(ARG_DATE, e.date.toString());
        args.putString(ARG_CATEGORY, e.categoryRaw);
        ExpenseSheet s = new ExpenseSheet();
        s.setArguments(args);
        return s;
    }

    /** Keyboard only when creating; editing opens with the keyboard closed. */
    @Override
    protected boolean showKeyboard() {
        return editId() == null;
    }

    @Nullable private String editId() {
        return getArguments() == null ? null : getArguments().getString(ARG_ID);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        b = SheetExpenseBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Bundle args = getArguments();
        String category = Category.OTHER.stored;
        if (args != null && editId() != null) {
            b.title.setText(R.string.expense_edit);
            b.delete.setVisibility(View.VISIBLE);
            b.amount.setText(String.valueOf(args.getLong(ARG_AMOUNT)));
            b.name.setText(args.getString(ARG_NAME));
            String d = args.getString(ARG_DATE);
            if (d != null) date = LocalDate.parse(d);
            category = args.getString(ARG_CATEGORY, Category.OTHER.stored);
        }
        if (savedInstanceState != null && savedInstanceState.getString(STATE_DATE) != null) {
            date = LocalDate.parse(savedInstanceState.getString(STATE_DATE));
        }
        setUpCategories(category);
        showDate();

        b.date.setOnClickListener(v -> pickDate());
        b.dateLayout.setEndIconOnClickListener(v -> pickDate());
        b.amount.addTextChangedListener(clearError(b.amountLayout));
        b.name.addTextChangedListener(clearError(b.nameLayout));
        b.name.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) { save(); return true; }
            return false;
        });
        b.save.setOnClickListener(v -> save());
        b.delete.setOnClickListener(v -> confirmDelete());
        if (editId() == null) b.amount.requestFocus();
    }

    private void setUpCategories(@NonNull String current) {
        List<CategoryAdapter.Option> options = new ArrayList<>();
        Category known = Category.fromStoredOrNull(current);
        if (known == null && !current.trim().isEmpty()) {
            // Legacy free-text category (older app versions): offered first and kept unless changed.
            options.add(new CategoryAdapter.Option(current, current, Category.OTHER));
        }
        for (Category c : Category.pickerOrder(c -> getString(c.label))) {
            options.add(new CategoryAdapter.Option(c.stored, getString(c.label), c));
        }
        CategoryAdapter adapter = new CategoryAdapter(requireContext(), options);
        b.category.setAdapter(adapter);
        b.category.setOnItemClickListener((parent, v, pos, id) -> select(options.get(pos)));
        for (CategoryAdapter.Option o : options) {
            if (o.stored.equals(current) || (known == null && current.trim().isEmpty() && o.category == Category.OTHER)) {
                select(o);
                break;
            }
        }
    }

    private void select(CategoryAdapter.Option o) {
        selectedStored = o.stored;
        b.category.setText(o.label, false);
        b.categoryLayout.setStartIconDrawable(o.category.icon);
        b.categoryLayout.setStartIconTintList(ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), o.category.color)));
    }

    private void showDate() {
        b.date.setText(FriendlyDates.day(requireContext(), date));
    }

    private void pickDate() {
        long selection = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.expense_date)
                .setSelection(selection)
                .setCalendarConstraints(new CalendarConstraints.Builder()
                        .setValidator(DateValidatorPointBackward.now()).setOpenAt(selection).build())
                .build();
        picker.addOnPositiveButtonClickListener(ms -> {
            date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate();
            showDate();
        });
        picker.show(getChildFragmentManager(), "date");
    }

    private void save() {
        String amountText = b.amount.getText() == null ? "" : b.amount.getText().toString().trim();
        String name = b.name.getText() == null ? "" : b.name.getText().toString().trim();
        long amount;
        try {
            amount = Long.parseLong(amountText);
        } catch (NumberFormatException e) {
            amount = 0;
        }
        boolean ok = true;
        if (amount <= 0) { b.amountLayout.setError(getString(R.string.expense_amount_error)); ok = false; }
        if (name.isEmpty()) { b.nameLayout.setError(getString(R.string.expense_name_error)); ok = false; }
        if (!ok) return;

        BudgetRepository repo = BudgetRepository.get(requireContext());
        String id = editId();
        if (id == null) repo.addExpense(name, amount, date, selectedStored);
        else repo.updateExpense(id, name, amount, date, selectedStored);
        dismiss();
    }

    private void confirmDelete() {
        String id = editId();
        if (id == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.expense_delete_title)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    BudgetRepository.get(requireContext()).deleteExpense(id);
                    dismiss();
                })
                .show();
    }

    private static TextWatcher clearError(com.google.android.material.textfield.TextInputLayout layout) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int bf, int c) { layout.setError(null); }
            @Override public void afterTextChanged(Editable s) {}
        };
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_DATE, date.toString());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
