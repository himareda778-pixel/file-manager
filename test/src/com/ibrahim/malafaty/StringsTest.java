package com.ibrahim.malafaty;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertTrue;

/** Every string exists in Arabic and English, and the Arabic stays in Modern Standard Arabic. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class StringsTest {

    /** Colloquial markers that must never appear in the app's Arabic. */
    private static final String[] COLLOQUIAL = {"مش ", " عشان", "دلوقتي", "خلي ", "بتاع", "ازاي", "ليه ", "كده", "كدا", "علشان", "هنا بس"};

    @Test
    public void everyKeyHasBothLanguages() {
        List<String> problems = new ArrayList<>();
        for (String k : S.keys()) {
            String ar = S.arText(k);
            String en = S.enText(k);
            if (ar == null || ar.trim().isEmpty()) problems.add("no arabic: " + k);
            if (en == null || en.trim().isEmpty()) problems.add("no english: " + k);
            if (ar != null && en != null && ar.equals(en) && ar.matches(".*[\\u0600-\\u06FF].*"))
                problems.add("english is a copy of arabic: " + k);
        }
        assertTrue(problems.toString(), problems.isEmpty());
        assertTrue("too few strings: " + S.keys().size(), S.keys().size() > 150);
    }

    @Test
    public void arabicHasNoColloquialisms() {
        List<String> hits = new ArrayList<>();
        for (String k : S.keys()) {
            String ar = S.arText(k);
            if (ar == null) continue;
            for (String bad : COLLOQUIAL) if (ar.contains(bad)) hits.add(k + " → " + ar);
        }
        assertTrue(hits.toString(), hits.isEmpty());
    }

    @Test
    public void unitsAreWrittenInFull() {
        for (String k : new String[]{"unit_gb", "unit_mb", "unit_kb", "unit_b"}) {
            String ar = S.arText(k);
            assertTrue(k, ar != null && ar.matches("[\\u0600-\\u06FF]+"));
        }
        assertTrue(S.arText("unit_gb").contains("جيجابايت"));
    }

    /** An English screen may only show "…" where the Arabic one does. */
    @Test
    public void englishHasNoLoneEllipsis() {
        List<String> problems = new ArrayList<>();
        for (String k : S.keys()) {
            String ar = S.arText(k), en = S.enText(k);
            if (en == null) continue;
            if (en.contains("\u2026") && (ar == null || !ar.contains("\u2026"))) problems.add(k + " → " + en);
        }
        assertTrue(problems.toString(), problems.isEmpty());
    }

    /** The version shown to the user is the one the package carries, never a typed-in number. */
    @Test
    public void versionComesFromThePackage() {
        assertTrue("about_version must take the version as an argument: " + S.enText("about_version"),
                S.enText("about_version").contains("%s"));
        assertTrue("settings_about_sub must take the version as an argument: " + S.enText("settings_about_sub"),
                S.enText("settings_about_sub").contains("%s"));
        assertTrue("arabic about_version must take the version: " + S.arText("about_version"),
                S.arText("about_version").contains("%s"));
        String v = Ui.versionName(org.robolectric.RuntimeEnvironment.getApplication());
        assertTrue("version read from the package: " + v, v != null && !v.isEmpty());
        String line = S.t("about_version", v);
        assertTrue("about line must show the real version: " + line, line.contains(v));
    }
}
