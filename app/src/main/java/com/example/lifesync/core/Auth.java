package com.example.lifesync.core;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.CancellationSignal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.example.lifesync.R;
import com.example.lifesync.SignIn;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.concurrent.Executor;

/**
 * Google sign-in through Credential Manager, then Firebase Auth.
 *
 * <p>Backward compatible with v1: the Google ID token is exchanged with
 * {@link GoogleAuthProvider#getCredential} + {@link FirebaseAuth#signInWithCredential}, exactly as before,
 * so the same Google account maps to the same Firebase uid (and the same data). Users who were already
 * signed in on v1 keep their Firebase session and never see the sign-in screen.
 */
public final class Auth {

    /** Outcome callback, always delivered on the main thread. */
    public interface Callback {
        void onSignedIn(@NonNull FirebaseUser user);

        /** User closed the picker; not an error. */
        void onCancelled();

        /** No saved/authorised account for a silent attempt; not an error. */
        void onNoCredential();

        void onError(@NonNull String message);
    }

    private Auth() {}

    @Nullable
    public static FirebaseUser currentUser() {
        return FirebaseAuth.getInstance().getCurrentUser();
    }

    /** Signed-in uid, or null. All Firestore queries are scoped to this. */
    @Nullable
    public static String uid() {
        FirebaseUser user = currentUser();
        return user == null ? null : user.getUid();
    }

    /** "Continue with Google" button: shows the full account picker (including "add account"). */
    public static void signInWithButton(@NonNull Activity activity, @NonNull Callback callback) {
        GetSignInWithGoogleOption option =
                new GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build();
        request(activity, new GetCredentialRequest.Builder().addCredentialOption(option).build(), callback);
    }

    /** Returning users: one-tap sheet limited to accounts that already used LifeSync. Silent if none. */
    public static void signInSilently(@NonNull Activity activity, @NonNull Callback callback) {
        GetGoogleIdOption option = new GetGoogleIdOption.Builder()
                .setServerClientId(activity.getString(R.string.default_web_client_id))
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build();
        request(activity, new GetCredentialRequest.Builder().addCredentialOption(option).build(), callback);
    }

    private static void request(Activity activity, GetCredentialRequest request, Callback callback) {
        Executor main = ContextCompat.getMainExecutor(activity);
        CredentialManager.create(activity).getCredentialAsync(activity, request, new CancellationSignal(), main,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        handleCredential(activity, response.getCredential(), callback);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) {
                            callback.onCancelled();
                        } else if (e instanceof NoCredentialException) {
                            callback.onNoCredential();
                        } else {
                            callback.onError(activity.getString(R.string.sign_in_failed));
                        }
                    }
                });
    }

    private static void handleCredential(Activity activity, Credential credential, Callback callback) {
        if (!(credential instanceof CustomCredential)
                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            callback.onError(activity.getString(R.string.sign_in_failed));
            return;
        }
        String idToken;
        try {
            idToken = GoogleIdTokenCredential.createFrom(credential.getData()).getIdToken();
        } catch (RuntimeException e) {
            callback.onError(activity.getString(R.string.sign_in_failed));
            return;
        }
        AuthCredential firebaseCredential = GoogleAuthProvider.getCredential(idToken, null);
        FirebaseAuth.getInstance().signInWithCredential(firebaseCredential)
                .addOnCompleteListener(activity, task -> {
                    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                    if (task.isSuccessful() && user != null) {
                        callback.onSignedIn(user);
                    } else if (task.getException() instanceof FirebaseNetworkException) {
                        callback.onError(activity.getString(R.string.sign_in_no_network));
                    } else {
                        callback.onError(activity.getString(R.string.sign_in_failed));
                    }
                });
    }

    /**
     * Signs out of Firebase, clears the saved Google credential (so the picker shows next time) and
     * returns to the sign-in screen with a fresh task (no stale screens left behind).
     */
    public static void signOut(@NonNull Activity activity) {
        FirebaseAuth.getInstance().signOut();
        Context app = activity.getApplicationContext();
        CredentialManager.create(app).clearCredentialStateAsync(new ClearCredentialStateRequest(),
                new CancellationSignal(), ContextCompat.getMainExecutor(app),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override public void onResult(Void unused) {}
                    @Override public void onError(@NonNull ClearCredentialException e) {}
                });
        Intent intent = new Intent(activity, SignIn.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }
}
