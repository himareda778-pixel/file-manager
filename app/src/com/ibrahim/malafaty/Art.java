package com.ibrahim.malafaty;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

/** The two pictures the About screen carries, decoded once and kept. */
final class Art {

    private static Bitmap portrait, trail;

    private Art() { }

    /** His picture: Arthur Morgan, the way the owner asked for it. */
    static Bitmap portrait(Context c) {
        if (portrait == null) portrait = load(c, "arthur.jpg");
        return portrait;
    }

    /** The ridge at sunset behind the top card. */
    static Bitmap trail(Context c) {
        if (trail == null) trail = load(c, "trail.jpg");
        return trail;
    }

    /**
     * The picture itself. On the phone it comes from the APK's assets; a JVM render, which has no
     * APK, points {@code malafaty.assets} at the same folder so a preview shows the same picture.
     */
    private static Bitmap load(Context c, String name) {
        try {
            return BitmapFactory.decodeStream(c.getAssets().open(name));
        } catch (Throwable t) {
            // not in an APK: fall through to the preview folder, if one was given
        }
        try {
            String dir = System.getProperty("malafaty.assets");
            if (dir != null) {
                java.io.File f = new java.io.File(dir, name);
                if (f.exists()) return BitmapFactory.decodeFile(f.getAbsolutePath());
            }
        } catch (Throwable ignored) { }
        // a missing picture must never take the screen down with it
        return null;
    }
}
