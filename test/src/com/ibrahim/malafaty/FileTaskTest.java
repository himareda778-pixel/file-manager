package com.ibrahim.malafaty;

import android.app.Activity;
import android.os.Looper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** A file operation must run off the main thread and must bring its failure back as a value. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FileTaskTest {

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        CrashLog.clear(RuntimeEnvironment.getApplication());
        CrashLog.clearTrail(RuntimeEnvironment.getApplication());
        Ui.guardFailures = 0;
    }

    private void idle() {
        for (int i = 0; i < 10; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void theWorkRunsOffTheMainThreadAndTheCallbackComesBack() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        final AtomicReference<String> workThread = new AtomicReference<>();
        final AtomicReference<String> callbackThread = new AtomicReference<>();
        final AtomicReference<Boolean> onMainLooper = new AtomicReference<>();
        final AtomicReference<FileTask.Result> got = new AtomicReference<>();
        final CountDownLatch latch = new CountDownLatch(1);

        FileTask.run(a, "thread test", () -> {
            workThread.set(Thread.currentThread().getName());
            return FileTask.Result.done();
        }, r -> {
            callbackThread.set(Thread.currentThread().getName());
            onMainLooper.set(Looper.myLooper() == Looper.getMainLooper());
            got.set(r);
            latch.countDown();
        });

        for (int i = 0; i < 50 && latch.getCount() > 0; i++) {
            Thread.sleep(20);
            idle();
        }
        assertTrue("the callback never arrived", latch.await(1, TimeUnit.SECONDS));
        idle();
        System.out.println("FILETASK work-thread=" + workThread.get() + " callback-thread=" + callbackThread.get());
        assertNotNull("the work never ran", workThread.get());
        assertFalse("the work ran on the main thread", "main".equals(workThread.get()));
        assertTrue("the callback did not come back on the main looper",
                Boolean.TRUE.equals(onMainLooper.get()));
        assertTrue("the result was lost", got.get() != null && got.get().ok);
        a.finish();
    }

    @Test
    public void aFailureComesBackWithItsReasonAndIsRecorded() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        final AtomicReference<FileTask.Result> got = new AtomicReference<>();
        final CountDownLatch latch = new CountDownLatch(1);

        FileTask.run(a, "failure test", () -> {
            throw new java.io.IOException("disk full");
        }, r -> {
            got.set(r);
            latch.countDown();
        });

        for (int i = 0; i < 50 && latch.getCount() > 0; i++) {
            Thread.sleep(20);
            idle();
        }
        assertTrue("the callback never arrived", latch.await(1, TimeUnit.SECONDS));
        FileTask.Result r = got.get();
        System.out.println("FILETASK failure ok=" + r.ok + " reason=" + r.reason);
        assertFalse("a thrown operation reported success", r.ok);
        assertTrue("the reason is empty", r.reason != null && r.reason.contains("disk full"));
        String header = CrashLog.lastHeader(a);
        assertNotNull("the failure was not recorded", header);
        assertTrue("the record does not name the failure", header.contains("IOException"));
        a.finish();
    }

    @Test
    public void deletingAFileWorksThroughTheTaskAndTheFileGoesAway() throws Exception {
        java.io.File dir = new java.io.File(RuntimeEnvironment.getApplication().getExternalFilesDir(null), "filetask");
        dir.mkdirs();
        final java.io.File victim = new java.io.File(dir, "victim.txt");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(victim)) { out.write("x".getBytes("UTF-8")); }
        assertTrue("the test file was not created", victim.exists());

        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        final AtomicReference<FileTask.Result> got = new AtomicReference<>();
        final CountDownLatch latch = new CountDownLatch(1);
        FileTask.run(a, "delete victim", () -> {
            boolean ok = FileOps.moveToTrash(RuntimeEnvironment.getApplication(), victim);
            return ok ? FileTask.Result.done() : FileTask.Result.failed("delete failed");
        }, r -> {
            got.set(r);
            latch.countDown();
        });
        for (int i = 0; i < 50 && latch.getCount() > 0; i++) {
            Thread.sleep(20);
            idle();
        }
        assertTrue("the callback never arrived", latch.await(1, TimeUnit.SECONDS));
        System.out.println("FILETASK delete ok=" + got.get().ok + " exists=" + victim.exists());
        assertTrue("the delete reported failure: " + got.get().reason, got.get().ok);
        assertFalse("the file is still there", victim.exists());
        a.finish();
    }

    @Test
    public void theBrowserDeleteRowNoLongerDoesTheWorkOnTheMainThread() throws Exception {
        java.io.File dir = new java.io.File(RuntimeEnvironment.getApplication().getExternalFilesDir(null), "rowtask");
        dir.mkdirs();
        java.io.File victim = new java.io.File(dir, "row-victim.txt");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(victim)) { out.write("x".getBytes("UTF-8")); }

        android.content.Intent i = new android.content.Intent(RuntimeEnvironment.getApplication(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, dir.getAbsolutePath());
        BrowserActivity a = Robolectric.buildActivity(BrowserActivity.class, i).setup().get();
        idle();
        java.lang.reflect.Method m = BrowserActivity.class.getDeclaredMethod("deleteDialog", FileItem.class);
        m.setAccessible(true);
        FileItem item = new FileItem();
        item.path = victim.getAbsolutePath();
        item.name = "row-victim.txt";
        item.dir = false;
        item.mime = "text/plain";
        m.invoke(a, item);
        idle();
        android.app.AlertDialog d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("the delete dialog did not open", d);
        d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        for (int k = 0; k < 50 && victim.exists(); k++) { Thread.sleep(20); idle(); }
        System.out.println("FILETASK row delete exists=" + victim.exists());
        assertFalse("the row's delete did not remove the file", victim.exists());
        assertEquals("a guarded action threw", 0, Ui.guardFailures);
        a.finish();
    }
}
