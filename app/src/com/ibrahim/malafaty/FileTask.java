package com.ibrahim.malafaty;

import android.app.Activity;

/**
 * Runs a file operation off the main thread and brings back a result that carries its own failure.
 * Nothing here swallows a failure: the reason travels with the result to the screen that started it.
 */
public final class FileTask {

    /** What a file operation reports when it finishes. */
    public static final class Result {
        public final boolean ok;
        public final String reason;

        public Result(boolean ok, String reason) {
            this.ok = ok;
            this.reason = reason == null ? "" : reason;
        }

        public static Result done() { return new Result(true, ""); }
        public static Result failed(String why) { return new Result(false, why); }
    }

    public interface Work { Result run() throws Exception; }

    public interface Callback { void done(Result r); }

    private FileTask() { }

    /** The work runs on its own thread; the callback always arrives on the main thread. */
    public static void run(final Activity a, final String label, final Work work, final Callback cb) {
        Thread t = new Thread(() -> {
            Result r;
            try {
                r = work.run();
                if (r == null) r = Result.failed("no result");
            } catch (Throwable e) {
                r = Result.failed(describe(e));
                try { CrashLog.record(a.getApplicationContext(), "file-task-failed", label, e); } catch (Throwable ignored) { }
            }
            final Result fr = r;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                try { cb.done(fr); } catch (Throwable e) { CrashLog.record(a.getApplicationContext(), "file-task-callback", label, e); }
            });
        }, "malafaty-file-task");
        t.setDaemon(true);
        t.start();
    }

    private static String describe(Throwable e) {
        String m = e.getMessage();
        String cls = e.getClass().getSimpleName();
        return m == null || m.isEmpty() ? cls : cls + ": " + m;
    }
}
