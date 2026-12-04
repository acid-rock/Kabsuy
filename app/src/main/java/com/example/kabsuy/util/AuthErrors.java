package com.example.kabsuy.util;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;

/** Turns Firebase Auth exceptions into messages a student understands. */
public final class AuthErrors {

    private AuthErrors() {
    }

    public static String message(Exception e) {
        if (e instanceof FirebaseAuthWeakPasswordException) {
            return "Use a password with at least 6 characters.";
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            String code = ((FirebaseAuthUserCollisionException) e).getErrorCode();
            if ("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL".equals(code)) {
                return "This email already has a Kabsuy account with a password. Log in with your email and "
                        + "password instead.";
            }
            return "An account with that email already exists. Try logging in.";
        }
        if (e instanceof FirebaseAuthInvalidUserException
                || e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Wrong email or password.";
        }
        if (e instanceof FirebaseNetworkException) {
            return "Can't reach the server. Check your internet connection.";
        }
        String raw = e != null && e.getMessage() != null ? e.getMessage() : "";
        if (raw.contains("CONFIGURATION_NOT_FOUND") || raw.contains("OPERATION_NOT_ALLOWED")) {
            return "This sign-in method isn't turned on. Enable it in Firebase console -> Authentication "
                    + "-> Sign-in method.";
        }
        return raw.isEmpty() ? "Sign-in failed. Please try again." : raw;
    }
}
