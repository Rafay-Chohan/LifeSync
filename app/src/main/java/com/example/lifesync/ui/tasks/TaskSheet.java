package com.example.lifesync.ui.tasks;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lifesync.R;
import com.example.lifesync.core.BaseSheet;
import com.example.lifesync.core.FriendlyDates;
import com.example.lifesync.core.NoFilterAdapter;
import com.example.lifesync.data.Task;
import com.example.lifesync.data.TaskRepository;
import com.example.lifesync.databinding.SheetTaskBinding;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** Add / edit a task: name, optional due date + time, priority, duration. Same look as the expense sheet. */
public class TaskSheet extends BaseSheet {

    private static final String A_ID = "id", A_NAME = "name", A_STATUS = "status", A_PRIORITY = "priority",
            A_DATE = "date", A_TIME = "time", A_DURATION = "duration";

    private SheetTaskBinding b;
    @Nullable private LocalDate date;
    @Nullable private LocalTime time;
    private int priority;

    public static TaskSheet newTask() {
        return new TaskSheet();
    }

    public static TaskSheet edit(@NonNull Task t) {
        Bundle a = new Bundle();
        a.putString(A_ID, t.id);
        a.putString(A_NAME, t.name);
        a.putString(A_STATUS, t.status);
        a.putInt(A_PRIORITY, t.priority);
        if (t.deadline != null) {
            a.putString(A_DATE, t.deadline.date.toString());
            if (t.deadline.time != null) a.putString(A_TIME, t.deadline.time.toString());
        }
        a.putString(A_DURATION, t.duration);
        TaskSheet s = new TaskSheet();
        s.setArguments(a);
        return s;
    }

    /** Keyboard only when creating; editing opens with the keyboard closed. */
    @Override
    protected boolean showKeyboard() {
        return editId() == null;
    }

    @Nullable private String editId() { return getArguments() == null ? null : getArguments().getString(A_ID); }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = SheetTaskBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        Bundle src = state != null ? state : getArguments();
        if (getArguments() != null && editId() != null) {
            b.title.setText(R.string.tasks_edit);
            b.delete.setVisibility(View.VISIBLE);
        }
        if (src != null) {
            if (state == null) {
                b.name.setText(src.getString(A_NAME, ""));
                b.duration.setText(src.getString(A_DURATION, ""));
            }
            priority = src.getInt(A_PRIORITY, 0);
            date = src.getString(A_DATE) == null ? null : LocalDate.parse(src.getString(A_DATE));
            time = src.getString(A_TIME) == null ? null : LocalTime.parse(src.getString(A_TIME));
        }
        setUpPriority();
        renderDeadline();

        b.date.setOnClickListener(v -> pickDate());
        b.time.setOnClickListener(v -> pickTime());
        b.dateLayout.setEndIconOnClickListener(v -> { date = null; time = null; renderDeadline(); });
        b.timeLayout.setEndIconOnClickListener(v -> { time = null; renderDeadline(); });
        b.name.addTextChangedListener(clearError(b.nameLayout));
        b.duration.addTextChangedListener(clearError(b.durationLayout));
        b.name.setOnEditorActionListener((v, id, e) -> {
            if (id == EditorInfo.IME_ACTION_DONE) { save(); return true; }
            return false;
        });
        b.save.setOnClickListener(v -> save());
        b.delete.setOnClickListener(v -> confirmDelete());
        if (editId() == null) b.name.requestFocus();
    }

    private void setUpPriority() {
        List<String> labels = new ArrayList<>();
        for (int res : TasksAdapter.PRIORITY_LABELS) labels.add(getString(res));
        b.priority.setAdapter(new NoFilterAdapter<>(requireContext(), R.layout.item_dropdown_text, labels));
        b.priority.setText(labels.get(priority), false);
        b.priority.setOnItemClickListener((p, v, pos, id) -> priority = pos);
    }

    private void renderDeadline() {
        b.date.setText(date == null ? "" : FriendlyDates.day(requireContext(), date));
        b.time.setText(time == null ? "" : FriendlyDates.time(requireContext(), time));
        b.timeLayout.setEnabled(date != null);
        b.dateLayout.setEndIconVisible(date != null);
        b.timeLayout.setEndIconVisible(time != null);
    }

    private void pickDate() {
        LocalDate open = date != null ? date : LocalDate.now();
        long sel = open.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        CalendarConstraints.Builder cons = new CalendarConstraints.Builder().setOpenAt(sel);
        if (editId() == null) cons.setValidator(DateValidatorPointForward.from(
                LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()));
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.tasks_date).setSelection(sel).setCalendarConstraints(cons.build()).build();
        picker.addOnPositiveButtonClickListener(ms -> {
            date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate();
            renderDeadline();
        });
        picker.show(getChildFragmentManager(), "date");
    }

    private void pickTime() {
        if (date == null) { pickDate(); return; }
        LocalTime open = time != null ? time : LocalTime.of(9, 0);
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(DateFormat.is24HourFormat(requireContext()) ? TimeFormat.CLOCK_24H : TimeFormat.CLOCK_12H)
                .setHour(open.getHour()).setMinute(open.getMinute())
                .setTitleText(R.string.tasks_time)
                .build();
        picker.addOnPositiveButtonClickListener(v -> {
            time = LocalTime.of(picker.getHour(), picker.getMinute());
            renderDeadline();
        });
        picker.show(getChildFragmentManager(), "time");
    }

    private void save() {
        String name = text(b.name);
        String duration = text(b.duration);
        boolean ok = true;
        if (name.isEmpty()) { b.nameLayout.setError(getString(R.string.tasks_name_error)); ok = false; }
        if (!duration.isEmpty()) {
            try {
                double hours = Double.parseDouble(duration);
                if (hours < 0) throw new NumberFormatException();
                duration = hours == Math.floor(hours) ? String.valueOf((long) hours) : String.valueOf(hours);
            } catch (NumberFormatException e) {
                b.durationLayout.setError(getString(R.string.tasks_duration_error));
                ok = false;
            }
        }
        if (!ok) return;

        TaskRepository repo = TaskRepository.get(requireContext());
        String id = editId();
        if (id == null) {
            repo.add(name, priority, date, time, duration);
        } else {
            Task old = new Task(id, name, getArguments().getString(A_STATUS, Task.PENDING), priority, null, duration);
            repo.update(old, name, priority, date, time, duration);
        }
        dismiss();
    }

    private void confirmDelete() {
        String id = editId();
        if (id == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.tasks_delete_title)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    TaskRepository.get(requireContext()).delete(id);
                    dismiss();
                })
                .show();
    }

    private static String text(android.widget.EditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    private static TextWatcher clearError(com.google.android.material.textfield.TextInputLayout l) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { l.setError(null); }
            @Override public void afterTextChanged(Editable s) {}
        };
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(A_PRIORITY, priority);
        if (date != null) out.putString(A_DATE, date.toString());
        if (time != null) out.putString(A_TIME, time.toString());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
