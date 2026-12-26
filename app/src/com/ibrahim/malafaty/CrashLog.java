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
        try (FileOutputStream out = new FileOutputStream(file(c))) {
            out.write(describe(t).getBytes("UTF-8"));
        } catch (Throwable ignored) { }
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
