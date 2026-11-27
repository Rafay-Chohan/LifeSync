package com.example.lifesync;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.example.lifesync.core.AppSettings;
import com.example.lifesync.core.Auth;
import com.example.lifesync.core.FriendlyDates;
import com.example.lifesync.core.JournalLock;
import com.example.lifesync.core.UpdateCheck;
import com.example.lifesync.notify.Reminders;
import com.example.lifesync.core.ThemeSettings;
import com.example.lifesync.databinding.FragmentProfileBinding;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.google.firebase.auth.FirebaseUser;

import java.time.LocalTime;

/**
 * Profile & settings: account, appearance, journal lock, daily reminder, sign out, version.
 * All settings are stored on the device only.
 */
public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;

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
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        bindAccount();
        setUpSettings();
        binding.version.setText(getString(R.string.app_version_label, BuildConfig.VERSION_NAME));
        UpdateCheck.latest(latest -> {
            if (binding == null) return;
            String text = getString(R.string.app_version_label, BuildConfig.VERSION_NAME) + " · "
                    + (UpdateCheck.isNewer(latest, BuildConfig.VERSION_NAME)
                    ? getString(R.string.settings_update_available, latest)
                    : getString(R.string.settings_up_to_date));
            binding.version.setText(text);
        });
        binding.btnSignOut.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.sign_out_confirm_title)
                .setMessage(R.string.sign_out_confirm_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.sign_out, (d, w) -> Auth.signOut(requireActivity()))
                .show());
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

    private void bindAccount() {
        FirebaseUser user = Auth.currentUser();
        if (user == null) return;
        String name = user.getDisplayName();
        binding.profileName.setText(name != null && !name.trim().isEmpty() ? name : getString(R.string.app_name));
        binding.profileEmail.setText(user.getEmail());
        if (user.getPhotoUrl() != null) {
            Glide.with(this).load(user.getPhotoUrl()).placeholder(R.drawable.icon_profile_tab).into(binding.profileImage);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
