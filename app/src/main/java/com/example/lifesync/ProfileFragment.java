package com.example.lifesync;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.example.lifesync.core.Auth;
import com.example.lifesync.core.UpdateCheck;
import com.example.lifesync.databinding.FragmentProfileBinding;
import com.example.lifesync.ui.settings.SettingsActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseUser;


/**
 * Profile: account, a link to Settings, sign out and app version.
 */
public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        bindAccount();
        binding.openSettings.setOnClickListener(v -> startActivity(new Intent(requireContext(), SettingsActivity.class)));
        binding.version.setText(getString(R.string.app_version_label, BuildConfig.VERSION_NAME));
        // Just "LifeSync 2.0.0"; a notice is added only if a newer version has been published.
        UpdateCheck.latest(latest -> {
            if (binding == null || !UpdateCheck.isNewer(latest, BuildConfig.VERSION_NAME)) return;
            binding.version.setText(getString(R.string.app_version_label, BuildConfig.VERSION_NAME) + " · "
                    + getString(R.string.settings_update_available, latest));
        });
        binding.btnSignOut.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.sign_out_confirm_title)
                .setMessage(R.string.sign_out_confirm_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.sign_out, (d, w) -> Auth.signOut(requireActivity()))
                .show());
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
