package com.hima.files.core;

import java.util.Collection;
import java.util.Locale;

/** Picks a free name in a target folder ("report (2).pdf"), case-insensitively. Unit tested. */
public final class UniqueName {
    private UniqueName() {}

    public static String pick(String wanted, Collection<String> existingLowercase) {
        if (wanted == null || wanted.isEmpty()) wanted = "file";
        if (!existingLowercase.contains(wanted.toLowerCase(Locale.ROOT))) return wanted;
        int dot = wanted.lastIndexOf('.');
        String base = dot > 0 ? wanted.substring(0, dot) : wanted;
        String ext = dot > 0 ? wanted.substring(dot) : "";
        for (int n = 2; n < 10000; n++) {
            String candidate = base + " (" + n + ")" + ext;
            if (!existingLowercase.contains(candidate.toLowerCase(Locale.ROOT))) return candidate;
        }
        return base + " (" + System.currentTimeMillis() + ")" + ext;
    }
}
