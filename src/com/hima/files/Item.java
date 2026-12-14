package com.hima.files;

import java.util.ArrayList;
import java.util.List;

/** One row in any file list, whichever screen it came from. */
public interface Item {
    String path();
    String name();
    boolean dir();
    long size();
    long date();
    String mime();
    /** Key used for the thumbnail cache; the path works for both files and MediaStore items. */
    default String thumbKey() { return path(); }
    /** MediaStore uri when the item came from the gallery, otherwise null. */
    default String storeUri() { return null; }

    /** False when the listing already found the entry unreadable. */
    default boolean readable() { return true; }

    static Item of(Fs.Entry e) {
        return new FromEntry(e);
    }

    static List<Item> ofEntries(List<Fs.Entry> list) {
        List<Item> out = new ArrayList<>(list.size());
        for (Fs.Entry e : list) out.add(of(e));
        return out;
    }

    static Item of(MediaIndex.Item m) {
        return new FromMedia(m);
    }

    static List<Item> ofMedia(List<MediaIndex.Item> list) {
        List<Item> out = new ArrayList<>(list.size());
        for (MediaIndex.Item m : list) out.add(of(m));
        return out;
    }

    final class FromEntry implements Item {
        final Fs.Entry e;
        FromEntry(Fs.Entry e) { this.e = e; }
        @Override public String path() { return e.path; }
        @Override public String name() { return e.name; }
        @Override public boolean dir() { return e.dir; }
        @Override public long size() { return e.size; }
        @Override public long date() { return e.modified; }
        @Override public String mime() { return e.mime; }
        @Override public boolean readable() { return e.readable; }
    }

    final class FromMedia implements Item {
        final MediaIndex.Item m;
        FromMedia(MediaIndex.Item m) { this.m = m; }
        @Override public String path() { return m.path; }
        @Override public String name() { return m.name; }
        @Override public boolean dir() { return false; }
        @Override public long size() { return m.size; }
        @Override public long date() { return m.date; }
        @Override public String mime() { return m.mime; }
        @Override public String storeUri() { return m.uri; }
    }
}
