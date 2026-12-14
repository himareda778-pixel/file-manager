package com.hima.files.core;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Path safety (reference 21.3): every path we act on is canonicalised and checked to be inside a
 * root we are allowed to touch, so a crafted name or a symlink cannot walk us out of storage.
 */
public final class PathGuard {
    private PathGuard() {}

    public static String canonical(String path) {
        if (path == null) return null;
        try {
            return new File(path).getCanonicalPath();
        } catch (IOException e) {
            return new File(path).getAbsolutePath();
        }
    }

    public static boolean inside(String root, String path) {
        if (root == null || path == null) return false;
        String r = canonical(root);
        String p = canonical(path);
        if (r == null || p == null) return false;
        if (p.equals(r)) return true;
        String prefix = r.endsWith(File.separator) ? r : r + File.separator;
        return p.startsWith(prefix);
    }

    /** A new folder name that is safe to create. */
    public static String safeName(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;
        if (s.equals(".") || s.equals("..")) return null;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '/' || c == '\\' || c == '\u0000' || c < 0x20) continue;
            sb.append(c);
        }
        String out = sb.toString().trim();
        if (out.isEmpty()) return null;
        while (out.getBytes(StandardCharsets.UTF_8).length > 200) {
            out = out.substring(0, out.length() - 1);
        }
        return out.isEmpty() ? null : out;
    }
}
