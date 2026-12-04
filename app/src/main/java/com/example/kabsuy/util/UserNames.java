package com.example.kabsuy.util;

import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseUser;

import java.util.Locale;

/** Friendly names for the greeting and the top bar. */
public final class UserNames {

    private UserNames() {
    }

    /** Full name from the account (Google, or the name typed when registering), if any. */
    @Nullable
    public static String fullName(@Nullable FirebaseUser user) {
        if (user == null || user.getDisplayName() == null || user.getDisplayName().trim().isEmpty()) {
            return null;
        }
        return user.getDisplayName().trim();
    }

    /** "Juan" from "Juan Dela Cruz", or from "juan.delacruz@…" when there's no name. */
    @Nullable
    public static String firstName(@Nullable FirebaseUser user) {
        String full = fullName(user);
        if (full != null) {
            return full.split("\\s+")[0];
        }
        if (user == null || user.getEmail() == null) {
            return null;
        }
        String local = user.getEmail().split("@")[0];
        for (String part : local.split("[._\\-+0-9]+")) {
            if (!part.isEmpty()) {
                return part.substring(0, 1).toUpperCase(Locale.getDefault()) + part.substring(1);
            }
        }
        return null;
    }
}
