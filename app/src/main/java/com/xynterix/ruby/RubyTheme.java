package com.xynterix.ruby;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/** Persists the user's appearance choice and supports automatic system-theme following. */
public final class RubyTheme {
    public static final String MODE_SYSTEM = "system";
    public static final String MODE_LIGHT = "light";
    public static final String MODE_DARK = "dark";

    private static final String PREFS = "ruby_appearance";
    private static final String KEY_MODE = "theme_mode";

    private RubyTheme() { }

    public static String getSavedMode(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_MODE, MODE_SYSTEM);
    }

    public static void applySavedMode(Context context) {
        applyMode(getSavedMode(context));
    }

    public static void setMode(Context context, String mode) {
        String safeMode = MODE_LIGHT.equals(mode) || MODE_DARK.equals(mode)
                ? mode : MODE_SYSTEM;
        context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_MODE, safeMode)
                .apply();
        applyMode(safeMode);
    }

    private static void applyMode(String mode) {
        if (MODE_LIGHT.equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (MODE_DARK.equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }
}
