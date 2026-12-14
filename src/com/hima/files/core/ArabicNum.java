package com.hima.files.core;

import java.util.Locale;

/** Arabic-Indic digits and size/percentage formatting. Pure Java, unit tested. */
public final class ArabicNum {
    private static final char[] AR = {'\u0660', '\u0661', '\u0662', '\u0663', '\u0664', '\u0665', '\u0666', '\u0667', '\u0668', '\u0669'};
    private static final long KIB = 1024L;

    private ArabicNum() {}

    public static String digits(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') sb.append(AR[ch - '0']);
            else if (ch == '.') sb.append('\u066B');
            else if (ch == ',') sb.append('\u066C');
            else sb.append(ch);
        }
        return sb.toString();
    }

    public static String size(long bytes) {
        if (bytes < 0) return "-";
        if (bytes < KIB) return digits(Long.toString(bytes)) + " بايت";
        double kb = bytes / 1024.0;
        if (kb < 1024) return digits(String.format(Locale.US, "%.0f", kb)) + " كيلو";
        double mb = kb / 1024.0;
        if (mb < 1024) return digits(String.format(Locale.US, "%.1f", mb)) + " ميجا";
        double gb = mb / 1024.0;
        return digits(String.format(Locale.US, "%.2f", gb)) + " جيجا";
    }

    /** Storage-card figure: whole decimal units above 1 GB, like the system settings screen. */
    public static String capacity(long bytes) {
        if (bytes <= 0) return "\u0660";
        double gb = bytes / 1e9;
        if (gb >= 1) return digits(String.format(Locale.US, "%.0f", gb)) + " جيجا";
        double mb = bytes / 1e6;
        if (mb >= 1) return digits(String.format(Locale.US, "%.0f", mb)) + " ميجا";
        return digits(String.format(Locale.US, "%.0f", bytes / 1e3)) + " كيلو";
    }

    public static String percent(float fraction) {
        int p = Math.round(Math.max(0f, Math.min(1f, fraction)) * 100f);
        return digits(Integer.toString(p)) + "\u066A";
    }
}
