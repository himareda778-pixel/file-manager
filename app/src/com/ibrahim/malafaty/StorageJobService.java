package com.ibrahim.malafaty;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Periodic check that warns when storage is nearly full. */
public class StorageJobService extends JobService {

    private static final int JOB_ID = 4127;
    private static final String CHANNEL = "storage_full";

    public static void schedule(Context c) {
        if (!Prefs.storageNotify(c)) { cancel(c); return; }
        try {
            android.app.job.JobScheduler js = (android.app.job.JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            if (js.getPendingJob(JOB_ID) != null) return;
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(c, StorageJobService.class))
                    .setPeriodic(6L * 60L * 60L * 1000L)
                    .setPersisted(true)
                    .build();
            js.schedule(job);
        } catch (Exception ignored) { }
    }

    public static void cancel(Context c) {
        try {
            android.app.job.JobScheduler js = (android.app.job.JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js != null) js.cancel(JOB_ID);
        } catch (Exception ignored) { }
    }

    /** Checks right away (used after the toggle is switched on and on every launch). */
    public static void checkNow(final Context c) {
        final Context app = c.getApplicationContext();
        new Thread(() -> { try { evaluate(app); } catch (Exception ignored) { } }).start();
    }

    private static void evaluate(Context c) {
        if (!Prefs.storageNotify(c)) return;
        long total = StorageUtils.total(c);
        long free = StorageUtils.free(c);
        if (total <= 0) return;
        int pct = (int) Math.round(free * 100.0 / total);
        int threshold = Prefs.storageThreshold(c);
        if (free * 100.0 / total <= threshold) {
            notifyUser(c, free, total, pct);
        }
    }

    private static void notifyUser(Context c, long free, long total, int pct) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, S.t("notif_channel"), NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription(S.t("notif_channel_desc"));
            nm.createNotificationChannel(ch);
        }
        Intent i = new Intent(c, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(c, 0, i, flags);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CHANNEL)
                : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle(S.t("notif_title"))
                .setContentText(S.t("notif_text", StorageUtils.formatSize(free), StorageUtils.formatSize(total), pct))
                .setContentIntent(pi)
                .setAutoCancel(true);
        try {
            nm.notify(1001, b.build());
        } catch (Exception ignored) { }
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try { evaluate(getApplicationContext()); } catch (Exception ignored) { }
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return false; }
}
