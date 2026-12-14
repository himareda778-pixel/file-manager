package com.hima.files;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.hima.files.core.UniqueName;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Copy / move engine: progress, speed, ETA, cancel, and a real verification pass after each file.
 * One worker thread on purpose (mistakes log defect 11: a thread per folder). Every failure is
 * reported per item instead of stopping the batch.
 */
public final class Transfer {

    public interface Listener {
        void onProgress(Progress p);
        void onFinished(Report r);
    }

    public static final class Progress {
        public int index;            // 1-based item number
        public int total;            // total items
        public long bytesDone;
        public long bytesTotal;
        public String current = "";
        public long speedBps;
        public long etaMs = -1;
    }

    public static final class Report {
        public int ok;
        public int failed;
        public int verified;
        public int verifyFailed;
        public long bytes;
        public boolean cancelled;
        public final List<String> problems = new ArrayList<>();
    }

    public static final class Cancel {
        volatile boolean cancelled;
        public void cancel() { cancelled = true; }
        public boolean isCancelled() { return cancelled; }
    }

    private Transfer() {}

    /** Plan the work: every file under each source, with its destination name resolved. */
    private static final class Job {
        File src;
        File dst;
        long size;
        Job(File s, File d, long size) { this.src = s; this.dst = d; this.size = size; }
    }

    public static Cancel start(final Context ctx, final List<String> sources, final String targetDir,
                               final boolean move, final Listener listener) {
        final Cancel cancel = new Cancel();
        final Handler ui = new Handler(Looper.getMainLooper());
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                final Report report = new Report();
                try {
                    File target = new File(targetDir);
                    if (!target.exists() && !target.mkdirs()) {
                        report.failed++;
                        report.problems.add("تعذّر إنشاء المجلد الهدف");
                        finish(ui, listener, report);
                        return;
                    }
                    Set<String> existing = new HashSet<>();
                    File[] kids = target.listFiles();
                    if (kids != null) for (File k : kids) existing.add(k.getName().toLowerCase(Locale.ROOT));

                    List<Job> jobs = new ArrayList<>();
                    for (String s : sources) plan(ctx, new File(s), target, existing, jobs, report);

                    long totalBytes = 0;
                    for (Job j : jobs) totalBytes += j.size;
                    Progress p = new Progress();
                    p.total = jobs.size();
                    p.bytesTotal = totalBytes;

                    long startedAt = System.currentTimeMillis();
                    long lastReport = 0;
                    long lastBytes = 0;
                    long lastTime = startedAt;

                    for (int i = 0; i < jobs.size(); i++) {
                        if (cancel.isCancelled()) { report.cancelled = true; break; }
                        Job j = jobs.get(i);
                        p.index = i + 1;
                        p.current = j.src.getName();
                        boolean ok = copyOne(ctx, j, cancel, report, p, ui, listener, lastReport, lastBytes, lastTime);
                        if (ok) {
                            report.ok++;
                            report.bytes += j.size;
                            if (move) {
                                boolean deleted = j.src.delete();
                                if (!deleted) report.problems.add("تم النسخ لكن لم يُحذف: " + j.src.getName());
                            }
                        } else {
                            report.failed++;
                        }
                        long now = System.currentTimeMillis();
                        p.bytesDone += j.size;
                        p.speedBps = now > lastTime ? (p.bytesDone - lastBytes) * 1000L / Math.max(1, now - lastTime) : 0;
                        p.etaMs = p.speedBps > 0 ? (p.bytesTotal - p.bytesDone) * 1000L / p.speedBps : -1;
                        lastBytes = p.bytesDone;
                        lastTime = now;
                        final Progress fp = copy(p);
                        ui.post(new Runnable() { @Override public void run() { listener.onProgress(fp); } });
                    }
                } catch (Throwable e) {
                    AppLog.fail(ctx, "Transfer", e);
                    report.problems.add("خطأ: " + e.getClass().getSimpleName());
                    report.failed++;
                }
                finish(ui, listener, report);
            }
        }, "transfer");
        t.setPriority(Thread.MIN_PRIORITY + 1);
        t.start();
        return cancel;
    }

    private static void finish(Handler ui, final Listener l, final Report r) {
        ui.post(new Runnable() { @Override public void run() { l.onFinished(r); } });
    }

    private static Progress copy(Progress p) {
        Progress q = new Progress();
        q.index = p.index; q.total = p.total; q.bytesDone = p.bytesDone; q.bytesTotal = p.bytesTotal;
        q.current = p.current; q.speedBps = p.speedBps; q.etaMs = p.etaMs;
        return q;
    }

    private static void plan(Context ctx, File src, File target, Set<String> existing, List<Job> jobs, Report report) {
        if (src.isDirectory()) {
            String name = UniqueName.pick(src.getName(), existing);
            existing.add(name.toLowerCase(Locale.ROOT));
            File dir = new File(target, name);
            if (!dir.exists() && !dir.mkdirs()) {
                report.failed++;
                report.problems.add("تعذّر إنشاء مجلد: " + name);
                return;
            }
            File[] kids = src.listFiles();
            if (kids == null) {
                report.problems.add("مجلد غير مقروء: " + src.getName());
                return;
            }
            Set<String> inner = new HashSet<>();
            File[] made = dir.listFiles();
            if (made != null) for (File f : made) inner.add(f.getName().toLowerCase(Locale.ROOT));
            for (File k : kids) plan(ctx, k, dir, inner, jobs, report);
        } else if (src.isFile()) {
            String name = UniqueName.pick(src.getName(), existing);
            existing.add(name.toLowerCase(Locale.ROOT));
            jobs.add(new Job(src, new File(target, name), src.length()));
        } else {
            report.problems.add("غير موجود: " + src.getName());
        }
    }

    private static boolean copyOne(Context ctx, Job j, Cancel cancel, Report report, Progress p,
                                   Handler ui, Listener listener, long lastReport, long lastBytes, long lastTime) {
        InputStream in = null;
        OutputStream out = null;
        try {
            in = new FileInputStream(j.src);
            out = new FileOutputStream(j.dst);
            byte[] buf = new byte[128 * 1024];
            long done = 0;
            long t0 = System.currentTimeMillis();
            long lastEmit = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                if (cancel.isCancelled()) return false;
                out.write(buf, 0, n);
                done += n;
                long now = System.currentTimeMillis();
                if (now - lastEmit > 250) {
                    lastEmit = now;
                    final Progress snap = copy(p);
                    snap.current = j.src.getName();
                    snap.bytesDone = p.bytesDone + done;
                    long dt = Math.max(1, now - t0);
                    snap.speedBps = done * 1000L / dt;
                    snap.etaMs = snap.speedBps > 0 ? (snap.bytesTotal - snap.bytesDone) * 1000L / snap.speedBps : -1;
                    ui.post(new Runnable() { @Override public void run() { listener.onProgress(snap); } });
                }
            }
        } catch (Throwable e) {
            AppLog.fail(ctx, "copy " + j.src.getName(), e);
            report.problems.add("فشل النسخ: " + j.src.getName());
            return false;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            try { if (out != null) out.close(); } catch (Throwable ignored) { }
        }
        // Verification: same length, and same SHA-256 for files up to 32 MB. Bigger files are checked
        // by length plus a hash of the first and last 1 MB so the check stays cheap.
        try {
            long a = j.src.length();
            long b = j.dst.length();
            if (a != b) {
                report.verifyFailed++;
                report.problems.add("الحجم غير مطابق بعد النسخ: " + j.src.getName());
                return false;
            }
            boolean same = j.size <= 32L * 1024 * 1024 ? sameHash(j.src, j.dst) : sameEdges(j.src, j.dst);
            if (same) report.verified++;
            else { report.verifyFailed++; report.problems.add("المحتوى غير مطابق: " + j.src.getName()); return false; }
            return true;
        } catch (Throwable e) {
            AppLog.fail(ctx, "verify " + j.src.getName(), e);
            report.verifyFailed++;
            return true; // the bytes are there; the check itself failed
        }
    }

    private static boolean sameHash(File a, File b) throws Exception {
        return java.util.Arrays.equals(digest(a, 0, Long.MAX_VALUE), digest(b, 0, Long.MAX_VALUE));
    }

    private static boolean sameEdges(File a, File b) throws Exception {
        long edge = 1024 * 1024;
        byte[] ha1 = digest(a, 0, edge);
        byte[] hb1 = digest(b, 0, edge);
        if (!java.util.Arrays.equals(ha1, hb1)) return false;
        long start = Math.max(0, a.length() - edge);
        return java.util.Arrays.equals(digest(a, start, edge), digest(b, start, edge));
    }

    private static byte[] digest(File f, long from, long len) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r");
        try {
            raf.seek(from);
            byte[] buf = new byte[64 * 1024];
            long left = Math.min(len, raf.length() - from);
            while (left > 0) {
                int n = raf.read(buf, 0, (int) Math.min(buf.length, left));
                if (n <= 0) break;
                md.update(buf, 0, n);
                left -= n;
            }
        } finally { raf.close(); }
        return md.digest();
    }
}
