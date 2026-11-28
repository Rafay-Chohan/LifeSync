package com.example.lifesync;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;

import com.example.lifesync.core.Auth;
import com.example.lifesync.databinding.SignInBinding;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;

/**
 * Launcher activity (class name kept from v1 so existing home-screen shortcuts keep working).
 * Signed-in users go straight to {@link MainActivity}; this activity always finishes when it hands off,
 * so it can never pile up in the back stack.
 */
public class SignIn extends AppCompatActivity {

    private SignInBinding binding;
    private boolean silentAttempted;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);

        if (Auth.currentUser() != null) {
            openMain();
            return;
        }

        EdgeToEdge.enable(this);
        binding = SignInBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.signIn.setOnClickListener(v -> {
            setBusy(true);
            Auth.signInWithButton(this, callback);
        });

        if (savedInstanceState == null && !silentAttempted) {
            silentAttempted = true;
            Auth.signInSilently(this, callback);
        }
    }

    private final Auth.Callback callback = new Auth.Callback() {
        @Override
        public void onSignedIn(@NonNull FirebaseUser user) {
            openMain();
        }

        @Override
        public void onCancelled() {
            setBusy(false);
        }

        @Override
        public void onNoCredential() {
            setBusy(false);
        }

        @Override
        public void onError(@NonNull String message) {
            setBusy(false);
            Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
        }
    };

    private void setBusy(boolean busy) {
        if (binding == null) return;
        binding.signIn.setEnabled(!busy);
        binding.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
    }

    private void openMain() {
        Intent intent = new Intent(this, MainActivity.class);
        if (getIntent() != null && getIntent().getExtras() != null) {
            intent.putExtras(getIntent().getExtras()); // e.g. notification → open Tasks
        }
        startActivity(intent);
        finish();
    }
}
