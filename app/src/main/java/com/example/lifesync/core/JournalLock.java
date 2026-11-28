package com.example.lifesync.core;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import com.example.lifesync.R;

/**
 * Journal lock: fingerprint / face, or the phone's own screen lock (PIN, pattern, password).
 * Once unlocked, the journal stays open until the app goes to the background.
 * The on/off switch is a device setting ({@link AppSettings}); nothing is stored in Firebase.
 */
public final class JournalLock {

    /** Fingerprint/face, with the device PIN/pattern/password as an alternative. */
    private static final int AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL;

    private static volatile boolean unlocked;
    private static volatile boolean autoPrompted;
    /** True while the system prompt (or PIN screen) is up — that briefly backgrounds the app. */
    private static volatile boolean prompting;

    public interface Result {
        void onUnlocked();
        default void onFailed() {}
    }

    private JournalLock() {}

    /** True if the phone has a screen lock or biometrics set up (otherwise the lock can't work). */
    public static boolean available(@NonNull Context c) {
        return BiometricManager.from(c).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    /** Journal should be hidden right now. */
    public static boolean isLocked(@NonNull Context c) {
        return AppSettings.journalLock(c) && !unlocked;
    }

    /** Called when the whole app goes to the background. */
    public static void relock() {
        if (prompting) return; // the PIN screen itself isn't "leaving the app"
        unlocked = false;
        autoPrompted = false;
    }

    /** True the first time it's called after locking; used to auto-show the prompt once (cancel ≠ loop). */
    public static boolean consumeAutoPrompt() {
        if (autoPrompted) return false;
        autoPrompted = true;
        return true;
    }

    public static void markUnlocked() {
        unlocked = true;
    }

    public static void prompt(@NonNull Fragment host, @NonNull String title, @NonNull Result result) {
        BiometricPrompt prompt = new BiometricPrompt(host, ContextCompat.getMainExecutor(host.requireContext()), callback(result));
        prompting = true;
        prompt.authenticate(info(host.requireContext(), title));
    }

    public static void prompt(@NonNull FragmentActivity host, @NonNull String title, @NonNull Result result) {
        BiometricPrompt prompt = new BiometricPrompt(host, ContextCompat.getMainExecutor(host), callback(result));
        prompting = true;
        prompt.authenticate(info(host, title));
    }

    private static BiometricPrompt.PromptInfo info(Context c, String title) {
        return new BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(c.getString(R.string.lock_prompt_subtitle))
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build();
    }

    private static BiometricPrompt.AuthenticationCallback callback(Result result) {
        return new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult r) {
                prompting = false;
                unlocked = true;
                result.onUnlocked();
            }

            @Override
            public void onAuthenticationError(int code, @NonNull CharSequence msg) {
                prompting = false;
                result.onFailed();
            }
        };
    }
}
