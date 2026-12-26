package com.ibrahim.malafaty;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertTrue;

/** Every string exists in Arabic and English, and the Arabic stays in Modern Standard Arabic. */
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
}
