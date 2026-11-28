package com.example.lifesync.ui.tasks;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lifesync.R;
import com.example.lifesync.core.FriendlyDates;
import com.example.lifesync.data.Task;
import com.example.lifesync.databinding.ItemEmptyStateBinding;
import com.example.lifesync.databinding.ItemSectionHeaderBinding;
import com.example.lifesync.databinding.ItemTaskRowBinding;
import com.google.android.material.color.MaterialColors;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

class TasksAdapter extends ListAdapter<TasksViewModel.Row, RecyclerView.ViewHolder> {

    interface Listener {
        void onTaskClick(@NonNull Task task);
        void onToggle(@NonNull Task task);
    }

    private final Listener listener;

    TasksAdapter(Listener listener) {
        super(new DiffUtil.ItemCallback<TasksViewModel.Row>() {
            @Override public boolean areItemsTheSame(@NonNull TasksViewModel.Row a, @NonNull TasksViewModel.Row b) { return a.key().equals(b.key()); }
            @Override public boolean areContentsTheSame(@NonNull TasksViewModel.Row a, @NonNull TasksViewModel.Row b) { return a.equals(b); }
        });
        this.listener = listener;
    }

    @Override public int getItemViewType(int position) { return getItem(position).type(); }

    boolean isTask(int position) {
        return position >= 0 && position < getItemCount() && getItem(position) instanceof TasksViewModel.TaskRow;
    }

    Task taskAt(int position) { return ((TasksViewModel.TaskRow) getItem(position)).task; }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TasksViewModel.Row.HEADER) return new HeaderVH(ItemSectionHeaderBinding.inflate(inf, parent, false));
        if (viewType == TasksViewModel.Row.EMPTY) return new EmptyVH(ItemEmptyStateBinding.inflate(inf, parent, false));
        return new TaskVH(ItemTaskRowBinding.inflate(inf, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int position) {
        TasksViewModel.Row row = getItem(position);
        if (h instanceof HeaderVH) ((HeaderVH) h).bind((TasksViewModel.HeaderRow) row);
        else if (h instanceof EmptyVH) ((EmptyVH) h).bind((TasksViewModel.EmptyRow) row);
        else ((TaskVH) h).bind((TasksViewModel.TaskRow) row);
    }

    static final class HeaderVH extends RecyclerView.ViewHolder {
        final ItemSectionHeaderBinding b;
        HeaderVH(ItemSectionHeaderBinding b) { super(b.getRoot()); this.b = b; }
        void bind(TasksViewModel.HeaderRow r) {
            b.day.setText(r.title);
            b.total.setText(String.valueOf(r.count));
            int color = r.title == R.string.tasks_section_overdue
                    ? ContextCompat.getColor(b.day.getContext(), R.color.status_missed)
                    : MaterialColors.getColor(b.day, com.google.android.material.R.attr.colorOnSurfaceVariant);
            b.day.setTextColor(color);
        }
    }

    static final class EmptyVH extends RecyclerView.ViewHolder {
        final ItemEmptyStateBinding b;
        EmptyVH(ItemEmptyStateBinding b) { super(b.getRoot()); this.b = b; }
        void bind(TasksViewModel.EmptyRow r) {
            b.emptyIcon.setImageResource(R.drawable.ic_empty_tasks);
            boolean doneTab = r.filter == TasksViewModel.Filter.COMPLETED;
            b.emptyTitle.setText(doneTab ? R.string.tasks_empty_done : R.string.tasks_empty_active);
            b.emptyBody.setText(doneTab ? R.string.tasks_empty_done_body : R.string.tasks_empty_active_body);
        }
    }

    final class TaskVH extends RecyclerView.ViewHolder {
        final ItemTaskRowBinding b;

        TaskVH(ItemTaskRowBinding b) {
            super(b.getRoot());
            this.b = b;
            b.getRoot().setOnClickListener(v -> {
                int p = getBindingAdapterPosition();
                if (isTask(p)) listener.onTaskClick(taskAt(p));
            });
            b.check.setOnClickListener(v -> {
                int p = getBindingAdapterPosition();
                if (isTask(p)) {
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK);
                    listener.onToggle(taskAt(p));
                }
            });
        }

        void bind(TasksViewModel.TaskRow r) {
            Context c = b.getRoot().getContext();
            Task t = r.task;
            boolean done = t.isCompleted();
            b.name.setText(t.name.trim().isEmpty() ? "—" : t.name);
            // Done = green tick + softer text colour (no strikethrough).
            b.name.setTextColor(MaterialColors.getColor(b.name, done
                    ? com.google.android.material.R.attr.colorOnSurfaceVariant
                    : com.google.android.material.R.attr.colorOnSurface));
            b.check.setImageResource(done ? R.drawable.ic_check_circle : R.drawable.ic_circle_outline);
            b.check.setImageTintList(ColorStateList.valueOf(done
                    ? ContextCompat.getColor(c, R.color.status_completed)
                    : MaterialColors.getColor(b.check, com.google.android.material.R.attr.colorOutline)));
            b.check.setContentDescription(c.getString(done ? R.string.tasks_mark_not_done : R.string.tasks_mark_done));

            List<String> meta = new ArrayList<>();
            if (t.deadline != null) meta.add(FriendlyDates.deadline(c, t.deadline));
            if (t.priority >= 1 && t.priority <= 5) meta.add(c.getString(PRIORITY_LABELS[t.priority]));
            if (!t.duration.isEmpty() && !"0".equals(t.duration)) meta.add(c.getString(R.string.duration_hours, t.duration));
            b.meta.setVisibility(meta.isEmpty() ? View.GONE : View.VISIBLE);
            b.meta.setText(String.join(" · ", meta));
            int metaColor;
            if (r.overdue) metaColor = ContextCompat.getColor(c, R.color.status_missed);
            else if (!done && t.deadline != null && t.deadline.date.equals(LocalDate.now()))
                metaColor = ContextCompat.getColor(c, R.color.status_pending);
            else metaColor = MaterialColors.getColor(b.meta, com.google.android.material.R.attr.colorOnSurfaceVariant);
            b.meta.setTextColor(metaColor);
        }
    }

    static final int[] PRIORITY_LABELS = {R.string.priority_none, R.string.priority_1, R.string.priority_2,
            R.string.priority_3, R.string.priority_4, R.string.priority_5};
}
