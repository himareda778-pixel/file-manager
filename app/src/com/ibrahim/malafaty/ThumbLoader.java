package com.ibrahim.malafaty;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.util.LruCache;
import android.util.Size;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Loads real thumbnails for images and videos off the UI thread. */
public class ThumbLoader {
    public interface Cb { void onBitmap(String key, Bitmap b); }

    private static final LruCache<String, Bitmap> cache = new LruCache<>(120);
    private static final ExecutorService ex = Executors.newFixedThreadPool(2);

    public static Bitmap cached(String key) { return cache.get(key); }

    public static void load(final Context c, final String key, final Uri uri, final int px, final Cb cb) {
        Bitmap hit = cache.get(key);
        if (hit != null) { cb.onBitmap(key, hit); return; }
        if (Build.VERSION.SDK_INT < 29 || uri == null) return;
        final Context app = c.getApplicationContext();
        ex.execute(() -> {
            Bitmap b = null;
            try {
                b = app.getContentResolver().loadThumbnail(uri, new Size(px, px), null);
            } catch (Exception ignored) { }
            if (b != null) {
                cache.put(key, b);
                final Bitmap fb = b;
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> cb.onBitmap(key, fb));
            }
        });
    }
}
