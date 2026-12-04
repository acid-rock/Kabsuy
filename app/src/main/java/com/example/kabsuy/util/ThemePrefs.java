package com.example.kabsuy.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;

/** Remembers the light/dark choice made with the top-bar toggle (same as Kabsupanion). */
public final class ThemePrefs {

    private static final String PREFS = "kabsuy_prefs";
    private static final String KEY_NIGHT_MODE = "night_mode";

    private ThemePrefs() {
    }

    /** Call once at startup. Follows the system setting until the user picks one. */
    public static void applySaved(Context context) {
        AppCompatDelegate.setDefaultNightMode(
                prefs(context).getInt(KEY_NIGHT_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
    }

    public static boolean isDark(Context context) {
        int uiMode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return uiMode == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Flips the theme; AppCompat recreates the visible screen in the new mode. */
    public static void toggle(Context context) {
        int mode = isDark(context) ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_YES;
        prefs(context).edit().putInt(KEY_NIGHT_MODE, mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
