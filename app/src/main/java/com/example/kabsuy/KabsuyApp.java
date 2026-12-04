package com.example.kabsuy;

import android.app.Application;

import com.example.kabsuy.util.ThemePrefs;

/** Applies the saved light/dark choice before any screen opens. */
public class KabsuyApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ThemePrefs.applySaved(this);
    }
}
