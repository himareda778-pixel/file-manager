package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** Tracks whether the app is in the foreground so the lock can re-arm. */
public class App extends Application implements Application.ActivityLifecycleCallbacks {

    public static boolean unlocked = false;
    public static long backgroundAt = 0;
    private int started = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        try { S.setLang(Prefs.language(this)); } catch (Exception ignored) { }
        try { Theme.init(this); } catch (Exception ignored) { }
        try { java.util.Locale.setDefault(new java.util.Locale(S.lang())); } catch (Exception ignored) { }
        registerActivityLifecycleCallbacks(this);
        installCrashHandler();
        try { StorageJobService.schedule(this); } catch (Exception ignored) { }
    }

    /** The app speaks Arabic; force the locale so layout direction and wording stay consistent. */
    public static Context arabic(Context base) {
        try {
            android.content.res.Configuration cfg = new android.content.res.Configuration(base.getResources().getConfiguration());
            cfg.setLocale(new java.util.Locale(S.lang()));
            return base.createConfigurationContext(cfg);
        } catch (Exception e) {
            return base;
        }
    }

    public static boolean lockRequired(Context c) {
        return Prefs.lockEnabled(c) && !unlocked;
    }

    @Override
    public void onActivityStarted(Activity a) {
        started++;
        if (started == 1 && backgroundAt > 0 && System.currentTimeMillis() - backgroundAt > 30000L) {
            unlocked = false;
        }
        if (!(a instanceof LockActivity) && lockRequired(a)) {
            try { a.startActivity(new Intent(a, LockActivity.class)); } catch (Exception ignored) { }
        }
    }

    @Override
    public void onActivityStopped(Activity a) {
        started--;
        if (started <= 0) {
            started = 0;
            backgroundAt = System.currentTimeMillis();
        }
    }

    @Override public void onActivityCreated(Activity a, Bundle b) { }
    @Override public void onActivityResumed(Activity a) { }
    @Override public void onActivityPaused(Activity a) { }
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
    @Override public void onActivityDestroyed(Activity a) { }

    /**
     * Last line of defence: whatever kills the app is written to a file first, so the next start
     * can show the exact text instead of leaving the owner with a closed app and no reason.
     */
    private void installCrashHandler() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try { CrashLog.save(this, error); } catch (Throwable ignored) { }
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }
}
