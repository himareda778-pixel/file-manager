package com.ibrahim.malafaty;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowContentResolver;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A picture handed over by another app arrives as content://, and the only way to read it is the
 * resolver with the grant that came with the intent. This test stands in for that app.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ChooserContentUriTest {

    static final String AUTHORITY = "com.example.sender.files";
    static int opens = 0;
    static File picture;

    /** A stand-in for the sending app's FileProvider. */
    public static class SenderProvider extends ContentProvider {
        @Override public boolean onCreate() { return true; }
        @Override public Cursor query(Uri uri, String[] projection, String sel, String[] args, String sort) {
            MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
            c.addRow(new Object[]{"holiday.png", picture == null ? 0 : picture.length()});
            return c;
        }
        @Override public String getType(Uri uri) { return "image/png"; }
        @Override public Uri insert(Uri uri, ContentValues v) { return null; }
        @Override public int delete(Uri uri, String s, String[] a) { return 0; }
        @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
        @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws java.io.FileNotFoundException {
            opens++;
            return ParcelFileDescriptor.open(picture, ParcelFileDescriptor.MODE_READ_ONLY);
        }
    }

    @Before
    public void setUp() throws Exception {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        picture = new File(RuntimeEnvironment.getApplication().getCacheDir(), "holiday.png");
        Bitmap bmp = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(0xFF33AAFF);
        try (FileOutputStream out = new FileOutputStream(picture)) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
        opens = 0;
        ShadowContentResolver scr = Shadows.shadowOf(RuntimeEnvironment.getApplication().getContentResolver());
        SenderProvider provider = new SenderProvider();
        android.content.pm.ProviderInfo pi = new android.content.pm.ProviderInfo();
        pi.authority = AUTHORITY;
        pi.packageName = "com.example.sender";
        pi.applicationInfo = RuntimeEnvironment.getApplication().getApplicationInfo();
        provider.attachInfo(RuntimeEnvironment.getApplication(), pi);
        scr.registerProviderInternal(AUTHORITY, provider);
        Ui.guardFailures = 0;
    }

    private void idle() {
        for (int i = 0; i < 5; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void aPictureFromAnotherAppOpensThroughTheResolver() throws Exception {
        // first, prove the stand-in provider really serves the bytes through the resolver
        Uri probeUri = Uri.parse("content://" + AUTHORITY + "/image/1");
        android.graphics.Bitmap direct;
        try (java.io.InputStream in = RuntimeEnvironment.getApplication().getContentResolver().openInputStream(probeUri)) {
            direct = android.graphics.BitmapFactory.decodeStream(in);
        }
        System.out.println("CONTENT direct-read bitmap=" + (direct != null) + " opens=" + opens);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(Uri.parse("content://" + AUTHORITY + "/image/1"), "image/png");
        ViewerActivity a = Robolectric.buildActivity(ViewerActivity.class, i).setup().get();
        idle();
        assertTrue("the viewer closed on a picture from another app", !a.isFinishing());
        ImageView iv = findImage(a.getWindow().getDecorView());
        assertTrue("the viewer drew no picture", iv != null && iv.getDrawable() != null);
        TextView title = findText(a.getWindow().getDecorView());
        String shown = title == null ? "" : title.getText().toString();
        System.out.println("CONTENT opens=" + opens + " title=" + shown);
        assertTrue("the provider was never asked for the file", opens > 0);
        assertTrue("the file name from the provider is not on screen", shown.contains("holiday.png"));
        a.finish();
    }

    @Test
    public void aVideoOrSoundFromAnotherAppDoesNotCloseTheViewer() {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(Uri.parse("content://" + AUTHORITY + "/video/7"), "video/mp4");
        ViewerActivity a = Robolectric.buildActivity(ViewerActivity.class, i).setup().get();
        idle();
        System.out.println("CONTENT video alive=" + !a.isFinishing());
        assertTrue("the viewer closed on a video from another app", !a.isFinishing());
        a.finish();

        Intent s = new Intent(Intent.ACTION_VIEW);
        s.setDataAndType(Uri.parse("content://" + AUTHORITY + "/audio/9"), "audio/mpeg");
        ViewerActivity b = Robolectric.buildActivity(ViewerActivity.class, s).setup().get();
        idle();
        System.out.println("CONTENT audio alive=" + !b.isFinishing());
        assertTrue("the viewer closed on a sound from another app", !b.isFinishing());
        b.finish();
    }

    private ImageView findImage(View v) {
        if (v instanceof ImageView) return (ImageView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                ImageView r = findImage(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private TextView findText(View v) {
        if (v instanceof TextView) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && cs.toString().contains("holiday")) return (TextView) v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView r = findText(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }
}
