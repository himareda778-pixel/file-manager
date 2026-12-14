package com.hima.files.core;

import java.util.Comparator;

/** How lists are ordered. Default is newest first, which is what he asked for (2026-11-24). */
public final class SortSpec {
    public enum By { DATE, NAME, SIZE, TYPE }

    public final By by;
    public final boolean ascending;

    public SortSpec(By by, boolean ascending) {
        this.by = by;
        this.ascending = ascending;
    }

    public static SortSpec parse(String stored) {
        if (stored == null || stored.isEmpty()) return new SortSpec(By.DATE, false);
        String[] p = stored.split(":");
        By by = By.DATE;
        try { by = By.valueOf(p[0]); } catch (Exception ignored) { }
        boolean asc = p.length > 1 && "asc".equals(p[1]);
        return new SortSpec(by, asc);
    }

    public String store() {
        return by.name() + ":" + (ascending ? "asc" : "desc");
    }

    public SortSpec toggled() {
        return new SortSpec(by, !ascending);
    }

    public SortSpec with(By b) {
        boolean asc = b == By.NAME || b == By.TYPE;
        return new SortSpec(b, asc);
    }

    public String labelAr() {
        switch (by) {
            case NAME: return ascending ? "الاسم (أ إلى ي)" : "الاسم (ي إلى أ)";
            case SIZE: return ascending ? "الحجم (الأصغر)" : "الحجم (الأكبر)";
            case TYPE: return ascending ? "النوع (أ إلى ي)" : "النوع (ي إلى أ)";
            default: return ascending ? "التاريخ (الأقدم)" : "التاريخ (الأحدث)";
        }
    }

    /** Rows are compared with folders first, then the chosen key. */
    public <T extends Row> Comparator<T> comparator() {
        final int dir = ascending ? 1 : -1;
        return new Comparator<T>() {
            @Override public int compare(T a, T b) {
                if (a.isDir() != b.isDir()) return a.isDir() ? -1 : 1;
                int c;
                switch (by) {
                    case NAME: c = a.sortName().compareToIgnoreCase(b.sortName()); break;
                    case SIZE: c = Long.compare(a.sortSize(), b.sortSize()); break;
                    case TYPE: c = a.sortType().compareToIgnoreCase(b.sortType()); break;
                    default: c = Long.compare(a.sortDate(), b.sortDate());
                }
                if (c == 0) c = a.sortName().compareToIgnoreCase(b.sortName());
                return c * dir;
            }
        };
    }

    public interface Row {
        boolean isDir();
        String sortName();
        long sortSize();
        long sortDate();
        String sortType();
    }
}
