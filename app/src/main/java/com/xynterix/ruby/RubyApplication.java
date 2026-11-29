package com.xynterix.ruby;

import android.app.Application;

/** Applies the saved appearance preference before any Activity is created. */
public final class RubyApplication extends Application {
    @Override public void onCreate() {
        super.onCreate();
        RubyTheme.applySavedMode(this);
    }
}
