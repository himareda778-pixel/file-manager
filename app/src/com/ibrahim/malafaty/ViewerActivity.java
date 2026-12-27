package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;

import java.io.File;

/** Shows pictures, sound and video inside the app, with no external player needed. */
public class ViewerActivity extends Activity {

    public static final String EXTRA_PATH = "path";
    public static final String EXTRA_MIME = "mime";
    public static final String EXTRA_NAME = "name";

    private Theme th;
    private String path, mime, name;
    /** set when another app handed us its file: the read grant is on the uri, not on a path */
    private Uri dataUri;
    private MediaPlayer player;
    private final Handler tick = new Handler(Looper.getMainLooper());
    private SeekBar seek;
    private TextView pos, total;
    private LineIcon playIcon;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(App.arabic(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = Theme.current(this);
        Ui.edgeToEdge(this, th);
        path = getIntent().getStringExtra(EXTRA_PATH);
        mime = getIntent().getStringExtra(EXTRA_MIME);
        name = getIntent().getStringExtra(EXTRA_NAME);
        // opened from the phone's own chooser: the file arrives as a content:// or file:// uri.
        // a content uri from another app can only be read through the resolver with the grant that
        // came with the intent, so it is kept as a uri and never turned into a path.
        if (getIntent().getData() != null) {
            Uri u = getIntent().getData();
            if ("file".equals(u.getScheme())) {
                if (path == null) path = u.getPath();
            } else {
                dataUri = u;
            }
            if (getIntent().getType() != null && !getIntent().getType().isEmpty()) mime = getIntent().getType();
            if (name == null) name = displayName(u);
        }
        if (path == null && dataUri == null) {
            Ui.toast(this, S.t("viewer_error"));
            finish();
            return;
        }
        if (name == null && path != null) name = new File(path).getName();
        name = ltrName(name);

        FrameLayout root = new FrameLayout(this);
        BackgroundView bg = new BackgroundView(this);
        bg.setColors(th.bg1, th.bg2, th.blob1, th.blob2);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout page = Ui.column(this);
        page.setPadding(Ui.dp(this, 14), Ui.statusBarHeight(this) + Ui.dp(this, 8), Ui.dp(this, 14), Ui.navBarHeight(this) + Ui.dp(this, 14));

        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(Ui.iconButton(this, th, LineIcon.BACK, this::finish));
        bar.addView(Ui.space(this, Ui.dp(this, 10), 1));
        TextView title = Ui.text(this, name == null ? "" : name, 15f, th.text, true);
        title.setMaxLines(2);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        page.addView(bar);

        View body = buildBody();
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, 0, 1f);
        bp.topMargin = Ui.dp(this, 10);
        page.addView(body, bp);

        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        root.setLayoutDirection(Ui.dir());
    }

    /** Latin letters inside an Arabic line would flip; isolate the whole file name as LTR text. */
    private static String ltrName(String n) {
        if (n == null) return null;
        for (int i = 0; i < n.length(); i++) {
            char ch = n.charAt(i);
            if (ch >= 'a' && ch <= 'z' || ch >= 'A' && ch <= 'Z') return "\u2066" + n + "\u2069";
        }
        return n;
    }

    private boolean isImage() {
        if (mime != null && mime.startsWith("image/")) return true;
        if (path == null) return false;
        String p = path.toLowerCase();
        return p.endsWith(".jpg") || p.endsWith(".jpeg") || p.endsWith(".png") || p.endsWith(".webp")
                || p.endsWith(".gif") || p.endsWith(".bmp") || p.endsWith(".heic");
    }

    private boolean isVideo() {
        if (mime != null && mime.startsWith("video/")) return true;
        if (path == null) return false;
        String p = path.toLowerCase();
        return p.endsWith(".mp4") || p.endsWith(".mkv") || p.endsWith(".webm") || p.endsWith(".3gp")
                || p.endsWith(".avi") || p.endsWith(".mov");
    }

    private View buildBody() {
        if (isImage()) return imageBody();
        if (isVideo()) return videoBody();
        return audioBody();
    }

    private View imageBody() {
        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setBackground(Ui.round(this, th.dark ? 0x22FFFFFF : 0x11000000, 18));
        try {
            Bitmap bmp = dataUri != null ? decodeUri(dataUri) : decode(path);
            if (bmp != null) iv.setImageBitmap(bmp);
            else Ui.toast(this, S.t("viewer_error"));
        } catch (Throwable t) {
            Ui.toast(this, S.t("viewer_error"));
        }
        return iv;
    }

    /** The same down-scaled decode, but from a stream the provider gave us. */
    private Bitmap decodeUri(Uri u) throws Exception {
        BitmapFactory.Options probe = new BitmapFactory.Options();
        probe.inJustDecodeBounds = true;
        try (java.io.InputStream in = getContentResolver().openInputStream(u)) {
            BitmapFactory.decodeStream(in, null, probe);
        }
        int sample = 1;
        while (probe.outWidth / sample > 2048 || probe.outHeight / sample > 2048) sample *= 2;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        try (java.io.InputStream in = getContentResolver().openInputStream(u)) {
            return BitmapFactory.decodeStream(in, null, o);
        }
    }

    /** The name the sending app shows for its file, with the path fallback. */
    private String displayName(Uri u) {
        try (android.database.Cursor c = getContentResolver().query(u,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                String n = c.getString(0);
                if (n != null && !n.isEmpty()) return n;
            }
        } catch (Throwable ignored) { }
        try {
            String seg = u.getLastPathSegment();
            if (seg != null) {
                int i = seg.lastIndexOf('/');
                return i >= 0 ? seg.substring(i + 1) : seg;
            }
        } catch (Throwable ignored) { }
        return null;
    }

    /** What to hand VideoView and MediaPlayer: the granted uri, or our own provider's uri for a path. */
    private Uri sourceUri() {
        if (dataUri != null) return dataUri;
        return FileContentProvider.uriFor(new File(path));
    }

    private Bitmap decode(String p) {
        BitmapFactory.Options probe = new BitmapFactory.Options();
        probe.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(p, probe);
        int sample = 1;
        while (probe.outWidth / sample > 2048 || probe.outHeight / sample > 2048) sample *= 2;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        return BitmapFactory.decodeFile(p, o);
    }

    private View videoBody() {
        FrameLayout box = new FrameLayout(this);
        box.setBackground(Ui.round(this, 0xFF000000, 18));
        VideoView vv = new VideoView(this);
        android.widget.MediaController mc = new android.widget.MediaController(this);
        mc.setMediaPlayer(vv);
        vv.setMediaController(mc);
        box.addView(vv, new FrameLayout.LayoutParams(-1, -1));
        try {
            vv.setVideoURI(sourceUri());
            vv.setOnPreparedListener(mp -> vv.start());
            vv.setOnErrorListener((mp, what, extra) -> {
                Ui.toast(this, S.t("viewer_error"));
                return true;
            });
        } catch (Throwable t) {
            Ui.toast(this, S.t("viewer_error"));
        }
        return box;
    }

    private View audioBody() {
        LinearLayout col = Ui.column(this);
        col.setGravity(Gravity.CENTER);

        LinearLayout art = Ui.column(this);
        art.setGravity(Gravity.CENTER);
        art.setBackground(Ui.round(this, th.dark ? 0x22FFFFFF : 0x14000000, 24));
        art.addView(new LineIcon(this).kind(LineIcon.AUDIO).color(th.accent),
                new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64)));
        col.addView(art, new LinearLayout.LayoutParams(Ui.dp(this, 180), Ui.dp(this, 180)));

        TextView title = Ui.text(this, name == null ? "" : name, 16f, th.text, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = Ui.dp(this, 18);
        col.addView(title, tp);

        seek = new SeekBar(this);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = Ui.dp(this, 14);
        col.addView(seek, sp);

        LinearLayout times = Ui.row(this);
        pos = Ui.text(this, "0:00", 11f, th.sub, false);
        total = Ui.text(this, "0:00", 11f, th.sub, false);
        times.addView(pos);
        times.addView(Ui.weightSpace(this));
        times.addView(total);
        col.addView(times, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout playBtn = new FrameLayout(this);
        playBtn.setBackground(Ui.round(this, th.accent, 32));
        Ui.addRipple(this, playBtn, th, 32);
        playIcon = new LineIcon(this).kind(LineIcon.PLAY).color(0xFFFFFFFF);
        playBtn.addView(playIcon, new FrameLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26), Gravity.CENTER));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64));
        pp.topMargin = Ui.dp(this, 20);
        col.addView(playBtn, pp);

        playBtn.setOnClickListener(v -> toggle());
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && player != null) player.seekTo(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });

        prepare();
        return col;
    }

    private void prepare() {
        try {
            player = new MediaPlayer();
            player.setDataSource(this, sourceUri());
            player.setOnPreparedListener(mp -> {
                seek.setMax(Math.max(1, mp.getDuration()));
                total.setText(clock(mp.getDuration()));
                tick.post(runnable);
            });
            player.setOnCompletionListener(mp -> updatePlayIcon(false));
            player.prepareAsync();
        } catch (Throwable t) {
            Ui.toast(this, S.t("viewer_error"));
        }
    }

    private final Runnable runnable = new Runnable() {
        @Override public void run() {
            if (player == null) return;
            try {
                if (player.isPlaying()) {
                    seek.setProgress(player.getCurrentPosition());
                    pos.setText(clock(player.getCurrentPosition()));
                }
            } catch (Exception ignored) { }
            tick.postDelayed(this, 400);
        }
    };

    private void toggle() {
        if (player == null) return;
        try {
            if (player.isPlaying()) {
                player.pause();
                updatePlayIcon(false);
            } else {
                player.start();
                updatePlayIcon(true);
            }
        } catch (Exception ignored) { }
    }

    private void updatePlayIcon(boolean playing) {
        if (playIcon == null) return;
        playIcon.kind(playing ? LineIcon.PAUSE : LineIcon.PLAY);
        playIcon.invalidate();
    }

    private String clock(int ms) {
        int s = Math.max(0, ms / 1000);
        return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60);
    }

    @Override
    protected void onDestroy() {
        tick.removeCallbacksAndMessages(null);
        if (player != null) {
            try { player.release(); } catch (Exception ignored) { }
            player = null;
        }
        super.onDestroy();
    }

    /** Opens a file in the built-in viewer. */
    public static void open(Context c, String path, String mime, String name) {
        Intent i = new Intent(c, ViewerActivity.class);
        i.putExtra(EXTRA_PATH, path);
        i.putExtra(EXTRA_MIME, mime);
        i.putExtra(EXTRA_NAME, name);
        c.startActivity(i);
    }

    private String nameFromUri(android.net.Uri u) {
        try {
            String p = u.getLastPathSegment();
            if (p != null) {
                int i = p.lastIndexOf('/');
                return i >= 0 ? p.substring(i + 1) : p;
            }
        } catch (Throwable ignored) { }
        return null;
    }
}
