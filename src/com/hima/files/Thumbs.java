package com.hima.files;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Thumbnails for image and video rows. Memory cache + two decode threads; never decodes on the UI thread. */
public final class Thumbs {

    public interface Callback {
        void onThumb(String path, Bitmap bmp);
    }

    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private Thumbs() {}

    public static Bitmap cached(String path) {
        return CACHE.get(path);
    }

    public static void load(final Context ctx, final String path, final String mime, final int px, final Callback cb) {
        Bitmap hit = CACHE.get(path);
        if (hit != null) { cb.onThumb(path, hit); return; }
        POOL.execute(new Runnable() {
            @Override public void run() {
                final Bitmap b = decode(ctx, path, mime, px);
                if (b != null) CACHE.put(path, b);
                UI.post(new Runnable() { @Override public void run() { cb.onThumb(path, b); } });
            }
        });
    }

    private static Bitmap decode(Context ctx, String path, String mime, int px) {
        try {
            if (mime != null && mime.startsWith("video/")) return videoFrame(path, px);
            File f = new File(path);
            if (!f.exists()) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int scale = 1;
            while (o.outWidth / (scale * 2) >= px && o.outHeight / (scale * 2) >= px) scale *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = scale;
            return BitmapFactory.decodeFile(path, o2);
        } catch (Throwable t) {
            AppLog.warn("thumb failed for " + new File(path).getName() + ": " + t.getClass().getSimpleName());
            return null;
        }
    }

    private static Bitmap videoFrame(String path, int px) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(path);
            Bitmap b = r.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (b == null) b = r.getFrameAtTime(0);
            return b;
        } catch (Throwable t) {
            AppLog.warn("video thumb failed: " + t.getClass().getSimpleName());
            return null;
        } finally {
            try { r.release(); } catch (Throwable ignored) { }
        }
    }

    /** MediaStore-provided thumbnail, used by the gallery tabs. */
    public static void loadStore(final Context ctx, final Uri uri, final String key, final int px, final Callback cb) {
        Bitmap hit = CACHE.get(key);
        if (hit != null) { cb.onThumb(key, hit); return; }
        POOL.execute(new Runnable() {
            @Override public void run() {
                Bitmap b = null;
                try {
                    b = ctx.getContentResolver().loadThumbnail(uri, new android.util.Size(px, px), null);
                } catch (Throwable t) {
                    b = null;
                }
                if (b != null) CACHE.put(key, b);
                final Bitmap fb = b;
                UI.post(new Runnable() { @Override public void run() { cb.onThumb(key, fb); } });
            }
        });
    }
}
