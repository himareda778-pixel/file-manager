package com.ibrahim.malafaty;

import android.content.Context;
import android.content.Intent;
import android.os.Environment;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.File;

import static org.junit.Assert.assertNotNull;

/** The same screens on Android 13, the oldest Android the app is promised for. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
public class Api33Test {

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    @Test
    public void allScreensOpenOnAndroid13() {
        Context c = RuntimeEnvironment.getApplication();
        assertNotNull(Robolectric.buildActivity(MainActivity.class).setup().get());
        assertNotNull(Robolectric.buildActivity(SettingsActivity.class).setup().get());
        assertNotNull(Robolectric.buildActivity(TrashActivity.class).setup().get());
        assertNotNull(Robolectric.buildActivity(AboutActivity.class).setup().get());
        File d = new File(Environment.getExternalStorageDirectory(), "api33");
        d.mkdirs();
        Intent i = new Intent(c, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, d.getAbsolutePath());
        assertNotNull(Robolectric.buildActivity(BrowserActivity.class, i).setup().get());
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    }

    @Test
    public void scanWorksOnAndroid13() {
        Scan s = Scan.run(RuntimeEnvironment.getApplication());
        assertNotNull(s.volumes);
        assertNotNull(s.size);
    }
}
