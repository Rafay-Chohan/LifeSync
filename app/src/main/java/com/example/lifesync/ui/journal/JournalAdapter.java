package com.example.lifesync.ui.journal;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lifesync.R;
import com.example.lifesync.core.FriendlyDates;
import com.example.lifesync.data.JournalEntry;
import com.example.lifesync.databinding.ItemEmptyStateBinding;
import com.example.lifesync.databinding.ItemJournalEntryBinding;
import com.example.lifesync.databinding.ItemSectionHeaderBinding;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

class JournalAdapter extends ListAdapter<JournalViewModel.Row, RecyclerView.ViewHolder> {

    interface Listener {
        void onEntryClick(@NonNull JournalEntry entry);
    }

    private final Listener listener;

    JournalAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<JournalViewModel.Row>() {
            @Override public boolean areItemsTheSame(@NonNull JournalViewModel.Row a, @NonNull JournalViewModel.Row b) { return a.key().equals(b.key()); }
            @Override public boolean areContentsTheSame(@NonNull JournalViewModel.Row a, @NonNull JournalViewModel.Row b) { return a.equals(b); }
        });
        this.listener = listener;
    }

    @Override public int getItemViewType(int position) { return getItem(position).type(); }

    boolean isEntry(int position) {
        return position >= 0 && position < getItemCount() && getItem(position) instanceof JournalViewModel.EntryRow;
    }

    JournalEntry entryAt(int position) { return ((JournalViewModel.EntryRow) getItem(position)).entry; }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == JournalViewModel.Row.MONTH) return new MonthVH(ItemSectionHeaderBinding.inflate(inf, parent, false));
        if (viewType == JournalViewModel.Row.EMPTY) return new EmptyVH(ItemEmptyStateBinding.inflate(inf, parent, false));
        return new EntryVH(ItemJournalEntryBinding.inflate(inf, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int position) {
        JournalViewModel.Row row = getItem(position);
        if (h instanceof MonthVH) ((MonthVH) h).bind((JournalViewModel.MonthRow) row);
        else if (h instanceof EmptyVH) ((EmptyVH) h).bind((JournalViewModel.EmptyRow) row);
        else ((EntryVH) h).bind(((JournalViewModel.EntryRow) row).entry);
    }

    static final class MonthVH extends RecyclerView.ViewHolder {
        final ItemSectionHeaderBinding b;
        MonthVH(ItemSectionHeaderBinding b) { super(b.getRoot()); this.b = b; }
        void bind(JournalViewModel.MonthRow r) {
            if (r.month == null) {
                b.day.setText("—");
            } else {
                String pattern = r.month.getYear() == YearMonth.now().getYear() ? "MMMM" : "MMMM yyyy";
                b.day.setText(r.month.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())));
            }
            b.total.setVisibility(View.GONE); // no per-month counts
        }
    }

    static final class EmptyVH extends RecyclerView.ViewHolder {
        final ItemEmptyStateBinding b;
        EmptyVH(ItemEmptyStateBinding b) { super(b.getRoot()); this.b = b; }
        void bind(JournalViewModel.EmptyRow r) {
            Context c = b.getRoot().getContext();
            b.emptyIcon.setImageResource(R.drawable.ic_empty_journal);
            if (r.query.isEmpty()) {
                b.emptyTitle.setText(R.string.journal_empty);
                b.emptyBody.setVisibility(View.VISIBLE);
                b.emptyBody.setText(R.string.journal_empty_body);
            } else {
                b.emptyTitle.setText(c.getString(R.string.journal_no_results, r.query));
                b.emptyBody.setVisibility(View.GONE);
            }
        }
    }

    final class EntryVH extends RecyclerView.ViewHolder {
        final ItemJournalEntryBinding b;

        EntryVH(ItemJournalEntryBinding b) {
            super(b.getRoot());
            this.b = b;
            b.getRoot().setOnClickListener(v -> {
                int p = getBindingAdapterPosition();
                if (isEntry(p)) listener.onEntryClick(entryAt(p));
            });
        }

        void bind(JournalEntry e) {
            Context c = b.getRoot().getContext();
            b.title.setText(e.title.trim().isEmpty() ? c.getString(R.string.journal_untitled) : e.title);
            b.date.setText(e.date == null ? "" : FriendlyDates.day(c, e.date));
            String body = e.body.trim();
            b.preview.setVisibility(body.isEmpty() ? View.GONE : View.VISIBLE);
            b.preview.setText(body);
        }
    }
}
