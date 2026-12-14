package com.hima.files;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * In-app video player, to the spec he gave on 2026-11-25: sound and picture, video fills the screen,
 * a rotate button, and the file name small in the top-right corner inside the video, tapping it shows
 * the file details. The system chooser still decides whether this player or another app opens a video.
 */
public final class PlayerActivity extends Activity implements SurfaceHolder.Callback,
        MediaPlayer.OnPreparedListener, MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener {

    public static final String EXTRA_PATH = "path";

    private SurfaceView surface;
    private MediaPlayer player;
    private SeekBar seek;
    private TextView clock;
    private TextView nameView;
    private View controls;
    private String path;
    private boolean prepared;
    private boolean playing;
    private boolean controlsVisible = true;
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private int videoW, videoH;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        path = getIntent().getStringExtra(EXTRA_PATH);
        if (path == null && getIntent().getData() != null) {
            Uri data = getIntent().getData();
            if ("file".equals(data.getScheme())) path = data.getPath();
            else path = data.toString();
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        surface = new SurfaceView(this);
        root.addView(surface, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        surface.getHolder().addCallback(this);

        // Top overlay: back, name (top-right inside the video), rotate.
        LinearLayout top = Ui.row(this);
        top.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        TextView back = Ui.text(this, "\u2190", 20f, Color.WHITE, false);
        back.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        nameView = Ui.text(this, displayName(), 12f, Color.WHITE, false);
        nameView.setSingleLine(true);
        nameView.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        nameView.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        nameView.setBackground(Ui.round(this, 0x66000000, 10f));
        nameView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showDetails(); }
        });
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        top.addView(nameView, nameLp);
        TextView rotate = Ui.text(this, "\u21BB", 20f, Color.WHITE, false);
        rotate.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        rotate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleRotation(); }
        });
        top.addView(rotate);
        FrameLayout.LayoutParams topLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topLp.gravity = Gravity.TOP;
        root.addView(top, topLp);

        LinearLayout bottomBar = Ui.row(this);
        bottomBar.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        bottomBar.setBackgroundColor(0x88000000);
        TextView play = Ui.text(this, "\u25B6", 18f, Color.WHITE, false);
        play.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        play.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { togglePlay(); }
        });
        bottomBar.addView(play);
        seek = new SeekBar(this);
        seek.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && player != null && prepared) player.seekTo(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });
        bottomBar.addView(seek);
        clock = Ui.text(this, "0:00 / 0:00", 11f, Color.WHITE, false);
        clock.setPadding(Ui.dp(this, 8), 0, 0, 0);
        bottomBar.addView(clock);
        controls = bottomBar;
        FrameLayout.LayoutParams botLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        botLp.gravity = Gravity.BOTTOM;
        root.addView(bottomBar, botLp);

        surface.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                controlsVisible = !controlsVisible;
                controls.setVisibility(controlsVisible ? View.VISIBLE : View.GONE);
            }
        });

        setContentView(root);
        Ui.refit(root);
        ticker.postDelayed(new Runnable() {
            @Override public void run() { updateClock(); ticker.postDelayed(this, 500); }
        }, 500);
    }

    private String displayName() {
        if (path == null) return "فيديو";
        if (path.startsWith("content://")) return "فيديو";
        return new File(path).getName();
    }

    private void toggleRotation() {
        int now = getResources().getConfiguration().orientation;
        setRequestedOrientation(now == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
    }

    private void togglePlay() {
        if (player == null || !prepared) return;
        if (player.isPlaying()) { player.pause(); playing = false; }
        else { player.start(); playing = true; }
    }

    @Override public void surfaceCreated(SurfaceHolder holder) {
        open();
    }

    private void open() {
        try {
            player = new MediaPlayer();
            player.setOnPreparedListener(this);
            player.setOnCompletionListener(this);
            player.setOnErrorListener(this);
            if (path != null && path.startsWith("content://")) player.setDataSource(this, Uri.parse(path));
            else player.setDataSource(path);
            player.setSurface(surface.getHolder().getSurface());
            player.prepareAsync();
        } catch (Throwable t) {
            AppLog.fail(this, "MediaPlayer.open", t);
            Ui.toast(this, "مش قادر أشغّل الفيديو");
            finish();
        }
    }

    @Override public void onPrepared(MediaPlayer mp) {
        prepared = true;
        mp.start();
        playing = true;
        videoW = mp.getVideoWidth();
        videoH = mp.getVideoHeight();
        seek.setMax(Math.max(1, mp.getDuration()));
        applyFill();
    }

    /** Centre-crop: the video covers the whole screen, aspect kept, no black bars. */
    private void applyFill() {
        if (videoW <= 0 || videoH <= 0) return;
        int vw = surface.getWidth(), vh = surface.getHeight();
        if (vw <= 0 || vh <= 0) return;
        float scale = Math.max(vw / (float) videoW, vh / (float) videoH);
        surface.setScaleX(scale * videoW / vw);
        surface.setScaleY(scale * videoH / vh);
    }

    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        applyFill();
    }

    @Override public void surfaceDestroyed(SurfaceHolder holder) { }

    @Override public void onCompletion(MediaPlayer mp) {
        playing = false;
    }

    @Override public boolean onError(MediaPlayer mp, int what, int extra) {
        AppLog.fail(this, "MediaPlayer error", "what=" + what + " extra=" + extra);
        Ui.toast(this, "الفيديو مش قابل للتشغيل");
        return true;
    }

    private void updateClock() {
        if (player == null || !prepared) return;
        try {
            int pos = player.getCurrentPosition();
            int dur = player.getDuration();
            seek.setProgress(pos);
            clock.setText(mins(pos) + " / " + mins(dur));
        } catch (Throwable ignored) { }
    }

    private String mins(int ms) {
        int total = ms / 1000;
        return ArabicNum.digits((total / 60) + ":" + String.format(Locale.US, "%02d", total % 60));
    }

    /** Details of the playing file, opened by tapping its name inside the video. */
    private void showDetails() {
        final Dialog d = new Dialog(this);
        LinearLayout box = Ui.column(this);
        box.setBackground(Ui.round(this, Themes.p.card, 20f, Themes.line, 1f));
        int p = Ui.dp(this, 16);
        box.setPadding(p, p, p, p);
        box.addView(Ui.text(this, displayName(), 16f, Themes.p.text, true));
        box.addView(Ui.gap(this, 8));
        File f = path != null && !path.startsWith("content://") ? new File(path) : null;
        if (f != null) {
            box.addView(Ui.note(this, "الحجم: " + ArabicNum.size(f.length())));
            box.addView(Ui.note(this, "آخر تعديل: " + new SimpleDateFormat("d MMM yyyy HH:mm", new Locale("ar")).format(new Date(f.lastModified()))));
            box.addView(Ui.note(this, "المسار: " + Fs.displayPath(f.getAbsolutePath())));
        }
        if (videoW > 0) box.addView(Ui.note(this, "الدقة: " + ArabicNum.digits(videoW + "×" + videoH)));
        box.addView(Ui.gap(this, 12));
        box.addView(Ui.button(this, "إغلاق", false, new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        }));
        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.show();
    }

    @Override protected void onPause() {
        super.onPause();
        if (player != null && player.isPlaying()) { player.pause(); playing = false; }
    }

    @Override protected void onDestroy() {
        ticker.removeCallbacksAndMessages(null);
        if (player != null) {
            try { player.release(); } catch (Throwable ignored) { }
            player = null;
        }
        super.onDestroy();
    }
}
