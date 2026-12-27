package com.ibrahim.malafaty;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;

/** Keeps the last crash on disk so the screen can show it after the app restarts. */
public class CrashLog {

    private static File file(Context c) { return new File(c.getFilesDir(), "last-crash.txt"); }

    public static String describe(Throwable t) {
        if (t == null) return "";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        PrintWriter w = new PrintWriter(bos);
        t.printStackTrace(w);
        w.flush();
        String s = bos.toString();
        return s.length() > 4000 ? s.substring(0, 4000) : s;
    }

    public static void save(Context c, Throwable t) {
        if (t == null) return;
        saveLast(c, t.getClass().getName() + ": " + String.valueOf(t.getMessage()), describe(t));
    }

    /** The last exception, kept as a header line and the full stack, so the home screen can show it. */
    public static void saveLast(Context c, String header, String stack) {
        try (FileOutputStream out = new FileOutputStream(file(c))) {
            out.write((header + "\n").getBytes("UTF-8"));
            out.write(stack.getBytes("UTF-8"));
        } catch (Throwable ignored) { }
    }

    /** One line for the red strip: the class and the first line of the message. */
    public static String lastHeader(Context c) {
        String all = last(c);
        if (all == null) return null;
        int nl = all.indexOf('\n');
        return nl < 0 ? all : all.substring(0, nl);
    }

    /** The whole stack, for the expanded view. */
    public static String lastStack(Context c) {
        String all = last(c);
        if (all == null) return null;
        int nl = all.indexOf('\n');
        return nl < 0 ? "" : all.substring(nl + 1);
    }

    /** Records one event: a tap, a finished row, or the exception a row or a build threw. */
    public static void record(Context c, String kind, String label, Throwable t) {
        try (FileOutputStream out = new FileOutputStream(new File(c.getFilesDir(), "diag.log"), true)) {
            String head = "\n### " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
                    .format(new java.util.Date()) + " | " + kind + " | " + oneLine(label) + " | "
                    + (t == null ? "no error" : t.getClass().getName() + ": " + oneLine(String.valueOf(t.getMessage()))) + "\n";
            out.write(head.getBytes("UTF-8"));
            if (t != null) out.write(describe(t).getBytes("UTF-8"));
        } catch (Throwable ignored) { }
        if (t != null) saveLast(c, t.getClass().getName() + ": " + String.valueOf(t.getMessage()), describe(t));
    }

    /** The newest events, newest first, for the expanded error view. */
    public static String trail(Context c, int maxLines) {
        try {
            File f = new File(c.getFilesDir(), "diag.log");
            if (!f.exists()) return "";
            java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r");
            long len = raf.length();
            int want = (int) Math.min(len, 8000);
            byte[] b = new byte[want];
            raf.seek(len - want);
            raf.readFully(b);
            raf.close();
            String s = new String(b, "UTF-8");
            String[] lines = s.split("\n");
            StringBuilder out = new StringBuilder();
            int taken = 0;
            for (int i = lines.length - 1; i >= 0 && taken < maxLines; i--) {
                if (lines[i].startsWith("### ")) {
                    out.insert(0, lines[i].substring(4) + "\n");
                    taken++;
                }
            }
            return out.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static void clearTrail(Context c) {
        try { new File(c.getFilesDir(), "diag.log").delete(); } catch (Throwable ignored) { }
    }

    private static String oneLine(String s) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').trim();
        return t.length() > 160 ? t.substring(0, 160) : t;
    }

    /** Appends one caught exception with the row it came from, newest last. */
    public static void append(Context c, String where, Throwable t) {
        try (FileOutputStream out = new FileOutputStream(new File(c.getFilesDir(), "crash-log.txt"), true)) {
            String head = "\n===== " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
                    .format(new java.util.Date()) + "  " + where + " =====\n";
            out.write(head.getBytes("UTF-8"));
            out.write(describe(t).getBytes("UTF-8"));
        } catch (Throwable ignored) { }
    }

    public static String log(Context c) {
        try {
            File f = new File(c.getFilesDir(), "crash-log.txt");
            if (!f.exists()) return null;
            byte[] b = new byte[(int) f.length()];
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                int n = in.read(b);
                return n <= 0 ? null : new String(b, 0, n, "UTF-8");
            }
        } catch (Throwable t) {
            return null;
        }
    }

    public static String last(Context c) {
        try {
            File f = file(c);
            if (!f.exists()) return null;
            byte[] b = new byte[(int) f.length()];
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
                int n = in.read(b);
                if (n <= 0) return null;
                return new String(b, 0, n, "UTF-8");
            }
        } catch (Throwable t) {
            return null;
        }
    }

    public static void clear(Context c) {
        try { file(c).delete(); } catch (Throwable ignored) { }
    }
}
