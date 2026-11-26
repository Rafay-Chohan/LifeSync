package com.example.lifesync;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.example.lifesync.core.Auth;
import com.example.lifesync.core.ThemeSettings;
import com.example.lifesync.databinding.FragmentProfileBinding;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseUser;

/**
 * Profile & settings. Foundation version: account card, theme (System/Light/Dark), sign out.
 * The full settings hub (journal lock, reminders, ...) comes in the Screens phase.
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
        binding.version.setText(getString(R.string.app_version_label, BuildConfig.VERSION_NAME));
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
