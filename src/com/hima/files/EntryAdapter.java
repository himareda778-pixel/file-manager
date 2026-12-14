package com.hima.files;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.hima.files.core.ArabicNum;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Rows and grid cells for every file list. View mode, thumbnails, selection and the favourite star
 * live here once, so a change is never half-applied on one screen.
 */
public final class EntryAdapter extends BaseAdapter {

    public interface Host {
        void onClick(Item it, int position);
        void onLongClick(Item it, int position);
        boolean isSelected(String path);
    }

    private final Context ctx;
    private final List<Item> items = new ArrayList<>();
    private final Host host;
    private String viewMode;
    private final Set<String> favourites = new HashSet<>();
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("d MMM yyyy", new Locale("ar"));

    public EntryAdapter(Context c, Host host, String viewMode) {
        this.ctx = c;
        this.host = host;
        this.viewMode = viewMode;
    }

    public void setItems(List<Item> list) {
        items.clear();
        if (list != null) items.addAll(list);
        favourites.clear();
        favourites.addAll(Prefs.favourites(ctx));
        notifyDataSetChanged();
    }

    public void setViewMode(String mode) {
        this.viewMode = mode;
        notifyDataSetChanged();
    }

    public List<Item> items() { return items; }

    @Override public int getCount() { return items.size(); }
    @Override public Object getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override public View getView(int position, View convert, ViewGroup parent) {
        final Item it = items.get(position);
        boolean selected = host.isSelected(it.path());
        if ("list".equals(viewMode)) return listRow(it, selected);
        return gridCell(it, selected, "large".equals(viewMode));
    }

    private View listRow(final Item it, boolean selected) {
        LinearLayout row = Ui.row(ctx);
        int p = Ui.dp(ctx, 8);
        row.setPadding(p, p, p, p);
        row.setBackground(Ui.rowBg(ctx, selected));

        FrameLayout thumbBox = new FrameLayout(ctx);
        int box = Ui.dp(ctx, 44);
        thumbBox.setLayoutParams(new LinearLayout.LayoutParams(box, box));
        thumbBox.setBackground(Ui.round(ctx, Themes.track, 12f));
        ImageView iv = new ImageView(ctx);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbBox.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        row.addView(thumbBox);
        bindThumb(it, iv, thumbBox, Ui.dp(ctx, 44));
        row.addView(Ui.hgap(ctx, 10));

        LinearLayout texts = Ui.column(ctx);
        TextView name = Ui.text(ctx, it.name(), 14.5f, Themes.p.text, false);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        texts.addView(name);
        String sub = it.dir() ? "فولدر" : ArabicNum.size(it.size());
        TextView subTv = Ui.text(ctx, sub + "  ·  " + dateFmt.format(new Date(it.date() > 0 ? it.date() : System.currentTimeMillis())),
                11.5f, Themes.p.dim, false);
        subTv.setSingleLine(true);
        texts.addView(subTv);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(texts, tlp);

        if (favourites.contains(it.path())) row.addView(Ui.icon(ctx, R.drawable.ic_star, 16, Themes.p.accent));
        if (!it.dir() && !it.path().isEmpty() && !new File(it.path()).canRead() && new File(it.path()).exists()) {
            TextView warn = Ui.text(ctx, "مش مقروء", 11f, Ui.RED, true);
            warn.setPadding(Ui.dp(ctx, 6), 0, Ui.dp(ctx, 6), 0);
            row.addView(warn);
        }
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.onClick(it, 0); }
        });
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { host.onLongClick(it, 0); return true; }
        });
        return row;
    }

    private View gridCell(final Item it, boolean selected, boolean large) {
        LinearLayout cell = Ui.column(ctx);
        int p = Ui.dp(ctx, 6);
        cell.setPadding(p, p, p, p);
        cell.setBackground(Ui.rowBg(ctx, selected));

        FrameLayout thumbBox = new FrameLayout(ctx);
        thumbBox.setBackground(Ui.round(ctx, Themes.track, 14f));
        ImageView iv = new ImageView(ctx);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbBox.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        int h = Ui.dp(ctx, large ? 104 : 74);
        cell.addView(thumbBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));
        bindThumb(it, iv, thumbBox, Ui.dp(ctx, large ? 96 : 68));

        TextView name = Ui.text(ctx, it.name(), large ? 12f : 10.5f, Themes.p.text, false);
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        name.setPadding(0, Ui.dp(ctx, 4), 0, 0);
        cell.addView(name);

        cell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.onClick(it, 0); }
        });
        cell.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { host.onLongClick(it, 0); return true; }
        });
        return cell;
    }

    private void bindThumb(Item it, ImageView iv, FrameLayout box, int px) {
        String kind = it.dir() ? "folder" : Fs.kindOf(Fs.ext(it.name()));
        if ("image".equals(kind) || "video".equals(kind)) {
            final String key = it.thumbKey();
            Bitmap cached = Thumbs.cached(key);
            if (cached != null) { iv.setImageBitmap(cached); return; }
            iv.setImageResource("video".equals(kind) ? R.drawable.ic_video : R.drawable.ic_image);
            iv.setColorFilter(Themes.withAlpha(Themes.p.dim, 140));
            final ImageView target = iv;
            Thumbs.Callback cb = new Thumbs.Callback() {
                @Override public void onThumb(String path, Bitmap bmp) {
                    if (bmp == null || !key.equals(path)) return;
                    target.clearColorFilter();
                    target.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    target.setImageBitmap(bmp);
                }
            };
            if (it.storeUri() != null) Thumbs.loadStore(ctx, android.net.Uri.parse(it.storeUri()), key, px, cb);
            else Thumbs.load(ctx, it.path(), it.mime(), px, cb);
            return;
        }
        iv.setImageResource(iconFor(kind));
        iv.setColorFilter(iconTint(kind));
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int pad = px / 4;
        iv.setPadding(pad, pad, pad, pad);
        box.setBackground(Ui.round(ctx, Themes.soft(iconTint(kind)), 12f));
    }

    private int iconFor(String kind) {
        switch (kind) {
            case "folder": return R.drawable.ic_folder;
            case "image": return R.drawable.ic_image;
            case "video": return R.drawable.ic_video;
            case "audio": return R.drawable.ic_audio;
            case "doc": return R.drawable.ic_doc;
            case "archive": return R.drawable.ic_archive;
            case "apk": return R.drawable.ic_apps;
            case "download": return R.drawable.ic_download;
            default: return R.drawable.ic_file;
        }
    }

    private int iconTint(String kind) {
        switch (kind) {
            case "folder": return Themes.p.accent;
            case "image": return Ui.PURPLE;
            case "video": return Ui.RED;
            case "audio": return Ui.GREEN;
            case "doc": return Ui.BLUE;
            case "archive": return Ui.AMBER;
            case "apk": return Ui.TEAL;
            default: return Themes.p.dim;
        }
    }

    @Override public int getViewTypeCount() { return 1; }

    public int gridColumns() {
        return "large".equals(viewMode) ? 3 : 4;
    }

    static int contrastOn(int color) {
        return Ui.bestOn(color);
    }

    static final int UNUSED = Color.TRANSPARENT;
}
