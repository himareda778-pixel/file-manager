package com.hima.files;

import android.app.Application;

/** Application entry: settings migration, theme load, one log line that the app started. */
public final class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Prefs.migrateIfNeeded(this);
        Themes.load(this);
        AppLog.info("start " + Access.androidVersion());
    }
}
