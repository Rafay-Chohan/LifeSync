package com.example.lifesync.ui.tasks;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.lifesync.R;
import com.example.lifesync.core.ListScroll;
import com.example.lifesync.core.SwipeToDelete;
import com.example.lifesync.core.Undo;
import com.example.lifesync.data.Task;
import com.example.lifesync.databinding.FragmentTasksBinding;

import java.util.Map;

/** Tasks: To do (grouped Overdue / Today / Tomorrow / Upcoming / No due date) and Completed. */
public class TasksFragment extends Fragment implements TasksAdapter.Listener {

    private FragmentTasksBinding b;
    private TasksViewModel vm;
    private TasksAdapter adapter;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentTasksBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = new ViewModelProvider(this).get(TasksViewModel.class);
        adapter = new TasksAdapter(this);
        b.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.list.setAdapter(adapter);
        ListScroll.keepNewItemsVisible(b.list, adapter);
        SwipeToDelete.attach(b.list, new SwipeToDelete.Callbacks() {
            @Override public boolean canSwipe(int position) { return adapter.isTask(position); }
            @Override public void onSwiped(int position) { deleteWithUndo(adapter.taskAt(position)); }
        });

        b.addTask.setOnClickListener(v -> {
            if (getChildFragmentManager().findFragmentByTag("task") == null) {
                TaskSheet.newTask().show(getChildFragmentManager(), "task");
            }
        });
        b.filter.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            vm.setFilter(id == R.id.fCompleted ? TasksViewModel.Filter.COMPLETED
                    : id == R.id.fActive ? TasksViewModel.Filter.ACTIVE : TasksViewModel.Filter.ALL);
        });

        vm.filter().observe(getViewLifecycleOwner(), f -> {
            int chip = f == TasksViewModel.Filter.COMPLETED ? R.id.fCompleted
                    : f == TasksViewModel.Filter.ACTIVE ? R.id.fActive : R.id.fAll;
            if (b.filter.getCheckedChipId() != chip) b.filter.check(chip);
        });
        vm.summary().observe(getViewLifecycleOwner(), s -> {
            String text;
            if (s.filter == TasksViewModel.Filter.COMPLETED) text = getString(R.string.tasks_summary_done, s.completed);
            else if (s.overdue > 0) text = getString(R.string.tasks_summary_overdue, s.active, s.overdue);
            else text = getString(R.string.tasks_summary, s.active);
            if (s.filter == TasksViewModel.Filter.ALL && s.completed > 0) {
                text += " · " + getString(R.string.tasks_summary_done, s.completed);
            }
            b.summary.setText(text);
        });
        vm.rows().observe(getViewLifecycleOwner(), adapter::submitList);
    }

    @Override
    public void onTaskClick(@NonNull Task task) {
        if (getChildFragmentManager().findFragmentByTag("task") == null) {
            TaskSheet.edit(task).show(getChildFragmentManager(), "task");
        }
    }

    @Override
    public void onToggle(@NonNull Task task) {
        String previous = vm.repo().toggleComplete(task);
        Undo.show(b.getRoot(), b.addTask,
                task.isCompleted() ? R.string.tasks_reopened_msg : R.string.tasks_completed_msg,
                () -> vm.repo().setStatus(task.id, previous));
    }

    private void deleteWithUndo(Task t) {
        Map<String, Object> original = vm.repo().delete(t.id);
        Undo.show(b.getRoot(), b.addTask, R.string.tasks_deleted,
                original == null ? null : () -> vm.repo().restore(t.id, original));
    }

    /** Widget "+" buttons open the app here with an add action. */
    @Override
    public void onResume() {
        super.onResume();
        if (getActivity() instanceof com.example.lifesync.MainActivity
                && ((com.example.lifesync.MainActivity) getActivity()).consumeAction(com.example.lifesync.MainActivity.ACTION_ADD_TASK)) {
            if (getChildFragmentManager().findFragmentByTag("task") == null) {
                TaskSheet.newTask().show(getChildFragmentManager(), "task");
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
