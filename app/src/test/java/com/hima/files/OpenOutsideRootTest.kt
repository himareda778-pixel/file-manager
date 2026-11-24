package com.hima.files

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpenOutsideRootTest {
    private fun launch(): MainActivity {
        MainActivity.forceStorageAccessForTests = true; Work.inlineForTests = true; Thumbs.inlineForTests = true
        return Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).setup().get()
    }

    @org.junit.After fun cleanup() { Work.inlineForTests = false; Thumbs.inlineForTests = false }

    @Test fun openOutsideFileProviderRootFailsCleanlyWithDistinctMessage() {
        val act = launch(); val sh = Shadows.shadowOf(act)
        val outside = File.createTempFile("sdcard", ".mp4", File("/tmp")) // not under external-path, like an SD card
        try {
            assertFalse(act.openExternal(outside, chooser = false))
            assertNull("nothing launched without a usable URI", sh.nextStartedActivity)
            assertEquals("creation failure message, not the no-handler one", "مقدرتش أجهّز الملف ده للفتح (ممكن يكون على كارت تخزين). جرّب تنسخه للذاكرة الداخلية.", org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        } finally { outside.delete() }
    }
}
