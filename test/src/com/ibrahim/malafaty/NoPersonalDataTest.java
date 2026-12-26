package com.ibrahim.malafaty;

import android.app.Activity;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.assertTrue;

/**
 * The app is published on GitHub, so nothing it shows may carry the owner's private contact data.
 * His name and the three accounts he asked for are fine; a phone number or a personal email is not.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NoPersonalDataTest {

    /** +20 101 052 2958, 01010522958, 00201010522958 and the like. */
    private static final Pattern PHONE = Pattern.compile("(\\+?\\d[\\d\\s()\\-]{7,}\\d)|(\\b0\\d{9,11}\\b)");
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}");

    private static String find(String text) {
        if (text == null) return null;
        Matcher m = PHONE.matcher(text);
        while (m.find()) {
            String hit = m.group();
            String digits = hit.replaceAll("\\D", "");
            // a phone number has 9 or more digits; "1.0.9" or "4.0 GB" never does
            if (digits.length() >= 9) return "phone: " + hit;
        }
        Matcher e = EMAIL.matcher(text);
        if (e.find()) return "email: " + e.group();
        return null;
    }

    @Test
    public void everyStringIsFreeOfContactData() {
        List<String> problems = new ArrayList<>();
        for (String k : S.keys()) {
            for (String text : new String[]{S.arText(k), S.enText(k)}) {
                String hit = find(text);
                if (hit != null) problems.add(k + " → " + hit + " in «" + text + "»");
            }
        }
        assertTrue(problems.toString(), problems.isEmpty());
    }

    @Test
    public void aboutScreenShowsNoContactData() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Activity a = Robolectric.buildActivity(AboutActivity.class).setup().get();
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
        List<String> texts = new ArrayList<>();
        collect(a.getWindow().getDecorView(), texts);
        List<String> problems = new ArrayList<>();
        for (String t : texts) {
            String hit = find(t);
            if (hit != null) problems.add(hit + " in «" + t + "»");
        }
        assertTrue("the about screen must not show private contact data: " + problems, problems.isEmpty());
        a.finish();
    }

    @Test
    public void whatsappRowIsGoneFromTheAboutScreen() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        Activity a = Robolectric.buildActivity(AboutActivity.class).setup().get();
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
        List<String> texts = new ArrayList<>();
        collect(a.getWindow().getDecorView(), texts);
        for (String t : texts) {
            assertTrue("about screen still mentions WhatsApp: " + t, !"WhatsApp".equalsIgnoreCase(t.trim()));
        }
        a.finish();
    }

    private void collect(View v, List<String> out) {
        if (v instanceof TextView) out.add(((TextView) v).getText().toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }
}
