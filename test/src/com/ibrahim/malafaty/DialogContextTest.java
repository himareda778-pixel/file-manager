package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * A dialog window is only allowed on screen when the context it was built from carries the
 * Activity's window token. App.arabic() is a plain configuration context with no window, so a
 * dialog built from it throws BadTokenException on a real phone, gets swallowed by the guard, and
 * the row looks dead. These tests fail on that code and pass on the fix.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DialogContextTest {

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
    }

    @Test
    public void theArabicConfigurationContextHasNoActivityInItsChain() {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        assertNull("App.arabic now carries the activity, the diagnosis would need revisiting",
                Ui.activityOf(App.arabic(a)));
        a.finish();
    }

    @Test
    public void theDialogContextCarriesTheActivityInBothThemes() {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        Theme dark = Theme.current(a);
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "light");
        Theme light = Theme.current(a);
        assertSame("dark dialog context lost the activity", a, Ui.activityOf(Ui.dialogContext(a, dark)));
        assertSame("light dialog context lost the activity", a, Ui.activityOf(Ui.dialogContext(a, light)));
        a.finish();
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
    }

    @Test
    public void everyScreensDialogIsBuiltFromAContextWithAnActivity() throws Exception {
        assertDialogHasActivity(SettingsActivity.class, "SettingsActivity");
        assertDialogHasActivity(BrowserActivity.class, "BrowserActivity");
        assertDialogHasActivity(TrashActivity.class, "TrashActivity");
    }

    private void assertDialogHasActivity(Class<? extends Activity> cls, String name) throws Exception {
        Activity a = Robolectric.buildActivity(cls).setup().get();
        java.lang.reflect.Method m = cls.getDeclaredMethod("dlg");
        m.setAccessible(true);
        AlertDialog.Builder b = (AlertDialog.Builder) m.invoke(a);
        assertNotNull(name + " has no dialog builder", b);
        AlertDialog d = b.setTitle("test").setMessage("test").create();
        Activity owner = Ui.activityOf(d.getContext());
        System.out.println("DLGCTX " + name + " owner=" + (owner == null ? "NONE" : owner.getClass().getSimpleName()));
        assertNotNull(name + " builds its dialog from a context with no Activity: it would throw "
                + "BadTokenException on a real phone", owner);
        d.show();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        d.dismiss();
        a.finish();
    }

    @Test
    public void noSourceFileBuildsADialogFromTheArabicContext() throws Exception {
        File root = new File("/workspace/malafaty/app/src/com/ibrahim/malafaty");
        List<String> bad = new ArrayList<>();
        int builders = 0;
        for (File f : root.listFiles()) {
            if (f == null || !f.getName().endsWith(".java")) continue;
            List<String> lines = Files.readAllLines(f.toPath());
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                if (line.contains("new AlertDialog.Builder(")) {
                    builders++;
                    if (!line.contains("Ui.dialogContext")) {
                        bad.add(f.getName() + ":" + (i + 1) + "  " + line.trim());
                    }
                }
                if (line.contains("new Dialog(") && line.contains("arabic")) {
                    bad.add(f.getName() + ":" + (i + 1) + "  " + line.trim());
                }
            }
        }
        System.out.println("DLGCTX builders=" + builders + " bad=" + bad.size());
        assertTrue("dialog builders found: " + builders, builders >= 3);
        assertTrue("a dialog is built from a context without the Activity window token:\n"
                + String.join("\n", bad), bad.isEmpty());
    }
}
