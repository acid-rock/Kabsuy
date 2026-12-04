package com.example.kabsuy.ui.auth;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

import com.example.kabsuy.R;
import com.example.kabsuy.util.AuthErrors;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.CommonStatusCodes;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;

/**
 * "Continue with Google": shows Google's account picker, then signs in to Firebase with the
 * chosen account. Used by both the login and the register screen.
 *
 * Why the older GoogleSignIn API: Android's newer Credential Manager needs compileSdk 34, which
 * Android Studio Dolphin can't build. GoogleSignIn is deprecated but still works.
 *
 * Setup (already done for this project): Google is enabled in Firebase console -> Authentication,
 * and this computer's SHA-1 fingerprint is added to the Kabsuy Android app in Firebase. Each
 * computer that builds the app has its own debug SHA-1, so a groupmate building on another
 * computer must add theirs too (otherwise sign-in fails with "not set up for this build").
 */
@SuppressWarnings("deprecation")
public class GoogleSignInHelper {

    private static final String TAG = "GoogleSignIn";

    public interface Listener {
        void onGoogleLoading(boolean loading);

        void onGoogleSignedIn();

        void onGoogleError(String message);
    }

    private final ComponentActivity activity;
    private final Listener listener;
    private final GoogleSignInClient client;
    private final ActivityResultLauncher<Intent> launcher;
    /** Whether the latest tap on the Google button landed under another app's window. */
    private boolean tapObscured;

    /** Call from onCreate (the result launcher must be registered before the screen starts). */
    public GoogleSignInHelper(ComponentActivity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        this.client = GoogleSignIn.getClient(activity, options(activity));
        this.launcher = activity.registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> onPickerResult(result.getData()));
    }

    /**
     * Makes {@code button} start Google sign-in. If another app is drawing over the screen, it
     * explains that first, because Google's account window ignores every tap while that's the case.
     */
    @SuppressLint("ClickableViewAccessibility") // only watches touches; clicks still go through performClick
    public void attachTo(View button) {
        button.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                tapObscured = isObscured(event);
            } else if (action == MotionEvent.ACTION_UP) {
                tapObscured |= isObscured(event);
            }
            return false; // let the button handle the tap as usual
        });
        button.setOnClickListener(v -> {
            boolean obscured = tapObscured;
            tapObscured = false;
            if (obscured) {
                warnAboutOverlay();
            } else {
                start();
            }
        });
    }

    public void start() {
        listener.onGoogleLoading(true);
        launcher.launch(client.getSignInIntent());
    }

    /**
     * Android marks a touch as "obscured" when another app's window (Messenger chat heads, a screen
     * filter or recorder, a floating ball...) covers the spot. Google's account window drops those
     * touches to protect the account, so the student would tap the account list and nothing happens.
     */
    private static boolean isObscured(MotionEvent event) {
        return (event.getFlags() & MotionEvent.FLAG_WINDOW_IS_OBSCURED) != 0;
    }

    private void warnAboutOverlay() {
        Log.w(TAG, "Google sign-in tapped while another app's window covers the screen");
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.dialog_overlay_title)
                .setMessage(R.string.dialog_overlay_message)
                .setPositiveButton(R.string.action_ok, null)
                .setNegativeButton(R.string.action_continue_anyway, (dialog, which) -> start())
                .show();
    }

    /** Also forget the Google account, so the account picker shows again next time. */
    public static void signOut(Context context) {
        GoogleSignIn.getClient(context, options(context)).signOut();
    }

    private static GoogleSignInOptions options(Context context) {
        // default_web_client_id is generated from google-services.json by the google-services plugin.
        return new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(context.getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
    }

    private void onPickerResult(@Nullable Intent data) {
        GoogleSignInAccount account;
        try {
            account = GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException.class);
        } catch (ApiException e) {
            listener.onGoogleLoading(false);
            String message = messageFor(e.getStatusCode());
            if (message != null) {
                Log.w(TAG, "Google sign-in failed, status " + e.getStatusCode(), e);
                listener.onGoogleError(message);
            } else {
                Log.d(TAG, "Google sign-in cancelled");
            }
            return;
        }
        if (account == null || account.getIdToken() == null) {
            listener.onGoogleLoading(false);
            listener.onGoogleError("Google didn't send a sign-in token. Please try again.");
            return;
        }

        AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);
        FirebaseAuth.getInstance().signInWithCredential(credential).addOnCompleteListener(activity, task -> {
            listener.onGoogleLoading(false);
            if (task.isSuccessful()) {
                listener.onGoogleSignedIn();
            } else {
                Log.w(TAG, "Firebase rejected the Google account", task.getException());
                listener.onGoogleError(AuthErrors.message(task.getException()));
                client.signOut();
            }
        });
    }

    /** Null means "say nothing" (the student closed the account picker). */
    @Nullable
    private static String messageFor(int statusCode) {
        switch (statusCode) {
            case GoogleSignInStatusCodes.SIGN_IN_CANCELLED:
                return null;
            case CommonStatusCodes.NETWORK_ERROR:
                return "Can't reach Google. Check your internet connection.";
            case CommonStatusCodes.DEVELOPER_ERROR:
                return "Google sign-in isn't set up for this build of the app. Add this computer's SHA-1 "
                        + "fingerprint to the Kabsuy app in Firebase, download google-services.json again, "
                        + "and rebuild.";
            case GoogleSignInStatusCodes.SIGN_IN_FAILED:
                return "Google sign-in failed. Make sure Google Play services is up to date, then try again.";
            default:
                return "Google sign-in failed (code " + statusCode + "). Please try again.";
        }
    }
}
