package com.hima.files

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShareIntentTest {

    private fun launchWith(text: String?): MainActivity {
        MainActivity.forceStorageAccessForTests = true
        val i = Intent(Intent.ACTION_SEND).setType("text/plain")
        if (text != null) i.putExtra(Intent.EXTRA_TEXT, text)
        return Robolectric.buildActivity(MainActivity::class.java, i).setup().get()
    }

    @Test fun urlExtractedFromSharedText() {
        val act = launchWith("بص على الملف ده https://example.com/docs/تقرير.pdf?x=1 وقولي")
        assertEquals("https://example.com/docs/تقرير.pdf?x=1", act.pendingShareUrl)
    }

    @Test fun plainTextWithoutUrlUsedAsIs() {
        val act = launchWith("example.com/file.zip")
        assertEquals("example.com/file.zip", act.pendingShareUrl)
    }

    @Test fun blankShareIgnored() {
        val act = launchWith("   ")
        assertNull(act.pendingShareUrl)
    }

    @Test fun noExtraIgnored() {
        val act = launchWith(null)
        assertNull(act.pendingShareUrl)
    }
}
