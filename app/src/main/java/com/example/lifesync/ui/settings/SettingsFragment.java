package com.example.lifesync.ui.settings;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lifesync.R;
import com.example.lifesync.core.AppSettings;
import com.example.lifesync.core.FriendlyDates;
import com.example.lifesync.core.HomeCard;
import com.example.lifesync.core.JournalLock;
import com.example.lifesync.core.ThemeSettings;
import com.example.lifesync.databinding.FragmentSettingsBinding;
import com.example.lifesync.databinding.ItemHomeCardSettingBinding;
import com.example.lifesync.notify.Reminders;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.time.LocalTime;
import java.util.Collections;
import java.util.List;

/** Settings: appearance, Home cards, journal lock, daily reminder. All stored on the device only. */
public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;

    private final MaterialButtonToggleGroup.OnButtonCheckedListener themeListener = (group, checkedId, isChecked) -> {
        if (!isChecked) return;
        int mode = checkedId == R.id.themeDark ? ThemeSettings.MODE_DARK
                : checkedId == R.id.themeLight ? ThemeSettings.MODE_LIGHT
                : ThemeSettings.MODE_SYSTEM;
        ThemeSettings.set(requireContext(), mode);
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        setUpSettings();
        setUpHomeCards();
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        // Set the checked button from the saved setting *after* view-state restore, with the listener
        // detached, so restoring the UI can never re-trigger a theme change (v1's relaunch loop).
        binding.themeGroup.removeOnButtonCheckedListener(themeListener);
        int mode = ThemeSettings.get(requireContext());
        binding.themeGroup.check(mode == ThemeSettings.MODE_DARK ? R.id.themeDark
                : mode == ThemeSettings.MODE_LIGHT ? R.id.themeLight : R.id.themeSystem);
        binding.themeGroup.addOnButtonCheckedListener(themeListener);
    }

    // ------------------------------------------------------------------ settings (device-only)

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> renderReminders());

    private void setUpSettings() {
        // Journal lock
        binding.rowLock.settingIcon.setImageResource(R.drawable.ic_lock);
        binding.rowLock.settingTitle.setText(R.string.settings_journal_lock);
        // The switch only shows the state; tapping the row asks for fingerprint/PIN first.
        binding.rowLock.settingSwitch.setClickable(false);
        binding.rowLock.settingSwitch.setFocusable(false);
        binding.rowLock.getRoot().setOnClickListener(v -> {
            boolean target = !AppSettings.journalLock(requireContext());
            JournalLock.prompt(this, getString(target ? R.string.lock_confirm_on : R.string.lock_confirm_off), () -> {
                AppSettings.setJournalLock(requireContext(), target);
                renderLock();
            });
        });
        renderLock();

        // Daily reminder
        binding.rowReminder.settingIcon.setImageResource(R.drawable.ic_notifications);
        binding.rowReminder.settingTitle.setText(R.string.settings_daily_reminder);
        binding.rowReminder.settingSubtitle.setText(R.string.settings_daily_reminder_sub);
        binding.rowReminder.getRoot().setOnClickListener(v -> binding.rowReminder.settingSwitch.toggle());
        binding.rowReminder.settingSwitch.setOnCheckedChangeListener((sw, on) -> {
            if (on == AppSettings.reminderOn(requireContext())) return;
            AppSettings.setReminderOn(requireContext(), on);
            Reminders.schedule(requireContext());
            if (on) requestNotificationsIfNeeded();
            renderReminders();
        });
        binding.rowReminderTime.setOnClickListener(v -> pickReminderTime());
        binding.allowNotifications.setOnClickListener(v -> requestNotificationsIfNeeded());
        renderReminders();
    }

    private void renderLock() {
        boolean available = JournalLock.available(requireContext());
        boolean on = AppSettings.journalLock(requireContext());
        binding.rowLock.settingSwitch.setChecked(on);
        binding.rowLock.settingSwitch.setEnabled(available || on); // can always turn it off
        binding.rowLock.settingSwitch.jumpDrawablesToCurrentState();
        binding.rowLock.getRoot().setEnabled(available || on);
        binding.rowLock.settingSubtitle.setText(available ? R.string.settings_journal_lock_sub
                : R.string.settings_journal_lock_unavailable);
    }

    private void renderReminders() {
        if (binding == null) return;
        boolean on = AppSettings.reminderOn(requireContext());
        binding.rowReminder.settingSwitch.setChecked(on);
        binding.rowReminderTime.setVisibility(on ? View.VISIBLE : View.GONE);
        binding.reminderTime.setText(FriendlyDates.time(requireContext(), AppSettings.reminderTime(requireContext())));
        binding.rowNotifOff.setVisibility(on && !Reminders.canPost(requireContext()) ? View.VISIBLE : View.GONE);
    }

    private void pickReminderTime() {
        LocalTime t = AppSettings.reminderTime(requireContext());
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(DateFormat.is24HourFormat(requireContext()) ? TimeFormat.CLOCK_24H : TimeFormat.CLOCK_12H)
                .setHour(t.getHour()).setMinute(t.getMinute())
                .setTitleText(R.string.settings_reminder_time)
                .build();
        picker.addOnPositiveButtonClickListener(v -> {
            AppSettings.setReminderTime(requireContext(), LocalTime.of(picker.getHour(), picker.getMinute()));
            Reminders.schedule(requireContext());
            renderReminders();
        });
        picker.show(getChildFragmentManager(), "reminder_time");
    }

    /** Asks for the permission; if Android won't show the dialog any more, opens the app's notification settings. */
    private void requestNotificationsIfNeeded() {
        if (Reminders.canPost(requireContext())) return;
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
                && (!AppSettings.askedNotifications(requireContext())
                || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
            AppSettings.setAskedNotifications(requireContext());
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName()));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            renderReminders(); // e.g. back from system notification settings
            renderLock();
        }
    }


    // ------------------------------------------------------------------ Home cards

    private List<HomeCard> order;

    @SuppressLint("ClickableViewAccessibility")
    private void setUpHomeCards() {
        order = AppSettings.homeOrder(requireContext());
        RecyclerView list = binding.homeCards;
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        ItemTouchHelper[] helper = new ItemTouchHelper[1];
        RecyclerView.Adapter<RecyclerView.ViewHolder> adapter = new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @NonNull
            @Override
            public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
                ItemHomeCardSettingBinding row = ItemHomeCardSettingBinding.inflate(getLayoutInflater(), parent, false);
                RecyclerView.ViewHolder vh = new RecyclerView.ViewHolder(row.getRoot()) {};
                row.drag.setOnTouchListener((v, e) -> {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) helper[0].startDrag(vh);
                    return false;
                });
                row.getRoot().setTag(row);
                return vh;
            }

            @Override
            public void onBindViewHolder(@NonNull RecyclerView.ViewHolder vh, int position) {
                ItemHomeCardSettingBinding row = (ItemHomeCardSettingBinding) vh.itemView.getTag();
                HomeCard card = order.get(position);
                row.icon.setImageResource(card.icon);
                row.title.setText(card.title);
                row.visible.setOnCheckedChangeListener(null);
                row.visible.setChecked(AppSettings.homeCardVisible(requireContext(), card));
                row.visible.setOnCheckedChangeListener((sw, on) -> AppSettings.setHomeCardVisible(requireContext(), card, on));
                row.getRoot().setOnClickListener(v -> row.visible.toggle());
            }

            @Override
            public int getItemCount() {
                return order.size();
            }
        };
        helper[0] = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder from, @NonNull RecyclerView.ViewHolder to) {
                int a = from.getBindingAdapterPosition(), b = to.getBindingAdapterPosition();
                Collections.swap(order, a, b);
                adapter.notifyItemMoved(a, b);
                AppSettings.setHomeOrder(requireContext(), order);
                return true;
            }

            @Override public boolean isLongPressDragEnabled() { return true; }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {}
        });
        helper[0].attachToRecyclerView(list);
        list.setAdapter(adapter);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
