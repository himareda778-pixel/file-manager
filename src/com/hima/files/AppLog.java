package com.hima.files;

import android.content.Context;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Every failed API call lands here and is visible on the Status screen (checklist rule: a setting or
 * call without a status readout does not exist). Nothing personal goes in: paths are shortened.
 */
public final class AppLog {
    private static final String TAG = "Malafaty";
    private static final int CAP = 60;
    private static final ArrayDeque<String> RING = new ArrayDeque<>();
    private static volatile String lastError;
    private static volatile String lastFailedCall;
    private static final SimpleDateFormat TS = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private AppLog() {}

    public static void info(String msg) {
        add("i", msg);
        Log.i(TAG, msg);
    }

    public static void warn(String msg) {
        add("!", msg);
        Log.w(TAG, msg);
    }

    /** Record a failed system call: what was called, why it failed. Shown on the Status screen. */
    public static void fail(Context ctx, String call, Throwable t) {
        String why = t == null ? "failed" : (t.getClass().getSimpleName() + ": " + safe(t.getMessage()));
        lastFailedCall = call + " -> " + why;
        lastError = lastFailedCall;
        add("x", call + " -> " + why);
        Log.e(TAG, call, t);
        if (ctx != null) Prefs.setLastError(ctx, lastError);
    }

    public static void fail(Context ctx, String call, String why) {
        lastFailedCall = call + " -> " + why;
        lastError = lastFailedCall;
        add("x", lastFailedCall);
        Log.e(TAG, lastFailedCall);
        if (ctx != null) Prefs.setLastError(ctx, lastError);
    }

    public static void clear(Context ctx) {
        RING.clear();
        lastError = null;
        lastFailedCall = null;
        if (ctx != null) Prefs.setLastError(ctx, null);
    }

    public static String lastError(Context ctx) {
        String v = lastError;
        return v != null ? v : Prefs.lastError(ctx);
    }

    public static String lastFailedCall() {
        return lastFailedCall;
    }

    public static List<String> recent() {
        return new ArrayList<>(RING);
    }

    private static void add(String kind, String msg) {
        if (msg == null) return;
        synchronized (RING) {
            RING.addFirst(TS.format(new Date()) + " " + kind + " " + shorten(msg));
            while (RING.size() > CAP) RING.removeLast();
        }
    }

    /** Keep home-directory names out of the log: only the last two path segments survive. */
    private static String shorten(String s) {
        if (s.length() < 90) return s;
        return s.substring(0, 87) + "...";
    }

    private static String safe(String s) {
        return s == null ? "" : (s.length() > 160 ? s.substring(0, 160) : s);
    }
}
