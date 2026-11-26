package com.example.lifesync.ui.budget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lifesync.R;
import com.example.lifesync.core.FriendlyDates;
import com.example.lifesync.core.Money;
import com.example.lifesync.data.Expense;
import com.example.lifesync.databinding.ItemSectionHeaderBinding;
import com.example.lifesync.databinding.ItemEmptyStateBinding;
import com.example.lifesync.databinding.ItemBudgetExpenseBinding;
import com.example.lifesync.databinding.ItemBudgetSummaryBinding;
import com.google.android.material.color.MaterialColors;


class BudgetAdapter extends ListAdapter<BudgetViewModel.Row, RecyclerView.ViewHolder> {

    interface Listener {
        void onExpenseClick(@NonNull Expense expense);
        void onIncomeClick();
    }

    private final Listener listener;

    BudgetAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<BudgetViewModel.Row>() {
            @Override
            public boolean areItemsTheSame(@NonNull BudgetViewModel.Row a, @NonNull BudgetViewModel.Row b) {
                return a.key().equals(b.key());
            }

            @Override
            public boolean areContentsTheSame(@NonNull BudgetViewModel.Row a, @NonNull BudgetViewModel.Row b) {
                return a.equals(b);
            }
        });
        this.listener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).type();
    }

    /** Only expense rows can be swiped away. */
    boolean isExpense(int position) {
        return position >= 0 && position < getItemCount()
                && getItem(position) instanceof BudgetViewModel.ExpenseRow;
    }

    Expense expenseAt(int position) {
        return ((BudgetViewModel.ExpenseRow) getItem(position)).expense;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case BudgetViewModel.Row.SUMMARY:
                return new SummaryVH(ItemBudgetSummaryBinding.inflate(inf, parent, false));
            case BudgetViewModel.Row.DAY:
                return new DayVH(ItemSectionHeaderBinding.inflate(inf, parent, false));
            case BudgetViewModel.Row.EMPTY:
                return new EmptyVH(ItemEmptyStateBinding.inflate(inf, parent, false));
            default:
                return new ExpenseVH(ItemBudgetExpenseBinding.inflate(inf, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        BudgetViewModel.Row row = getItem(position);
        if (holder instanceof SummaryVH) ((SummaryVH) holder).bind((BudgetViewModel.SummaryRow) row);
        else if (holder instanceof DayVH) ((DayVH) holder).bind((BudgetViewModel.DayRow) row);
        else if (holder instanceof EmptyVH) ((EmptyVH) holder).bind((BudgetViewModel.EmptyRow) row);
        else ((ExpenseVH) holder).bind(((BudgetViewModel.ExpenseRow) row).expense);
    }

    final class SummaryVH extends RecyclerView.ViewHolder {
        final ItemBudgetSummaryBinding b;

        SummaryVH(ItemBudgetSummaryBinding b) {
            super(b.getRoot());
            this.b = b;
            b.incomeCell.setOnClickListener(v -> listener.onIncomeClick());
        }

        void bind(BudgetViewModel.SummaryRow s) {
            Context c = b.getRoot().getContext();
            b.spent.setText(Money.format(s.spent));
            if (s.income <= 0) {
                b.income.setText(R.string.budget_income_set);
                b.income.setTextColor(MaterialColors.getColor(b.income, androidx.appcompat.R.attr.colorPrimary));
                b.left.setText("—");
                b.left.setTextColor(MaterialColors.getColor(b.left, com.google.android.material.R.attr.colorOnSurfaceVariant));
                b.leftLabel.setText(R.string.budget_left);
                return;
            }
            b.income.setText(Money.format(s.income));
            b.income.setTextColor(MaterialColors.getColor(b.income, com.google.android.material.R.attr.colorOnSurface));
            long left = s.income - s.spent;
            boolean over = left < 0;
            b.leftLabel.setText(over ? R.string.budget_over : R.string.budget_left);
            b.left.setText(Money.format(Math.abs(left)));
            b.left.setTextColor(over
                    ? MaterialColors.getColor(b.left, androidx.appcompat.R.attr.colorError)
                    : MaterialColors.getColor(b.left, com.google.android.material.R.attr.colorTertiary));
        }
    }

    static final class DayVH extends RecyclerView.ViewHolder {
        final ItemSectionHeaderBinding b;

        DayVH(ItemSectionHeaderBinding b) {
            super(b.getRoot());
            this.b = b;
        }

        void bind(BudgetViewModel.DayRow d) {
            Context c = b.getRoot().getContext();
            b.day.setText(d.date == null ? "—" : FriendlyDates.day(c, d.date));
            b.total.setText(Money.format(d.total));
        }
    }

    static final class EmptyVH extends RecyclerView.ViewHolder {
        final ItemEmptyStateBinding b;

        EmptyVH(ItemEmptyStateBinding b) {
            super(b.getRoot());
            this.b = b;
        }

        void bind(BudgetViewModel.EmptyRow e) {
            Context c = b.getRoot().getContext();
            b.emptyTitle.setText(c.getString(R.string.budget_empty_range, e.range.describe(c)));
        }
    }

    final class ExpenseVH extends RecyclerView.ViewHolder {
        final ItemBudgetExpenseBinding b;

        ExpenseVH(ItemBudgetExpenseBinding b) {
            super(b.getRoot());
            this.b = b;
            b.getRoot().setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (isExpense(pos)) listener.onExpenseClick(expenseAt(pos));
            });
        }

        void bind(Expense e) {
            Context c = b.getRoot().getContext();
            int color = ContextCompat.getColor(c, e.category.color);
            b.icon.setImageResource(e.category.icon);
            b.icon.setImageTintList(ColorStateList.valueOf(color));
            b.iconBg.setBackgroundTintList(ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 0x2E)));
            b.name.setText(e.name.trim().isEmpty() ? c.getString(e.category.label) : e.name);
            b.category.setText(e.hasCustomCategory() ? e.categoryRaw : c.getString(e.category.label));
            b.amount.setText(Money.format(e.amount));
        }
    }
}
