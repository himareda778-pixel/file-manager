package com.ibrahim.malafaty;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.InputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, assetDir = "/workspace/malafaty/app/assets", qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AssetProbe {

    @Test
    public void probe() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication();
        for (String name : new String[]{"arthur.jpg", "trail.jpg", "themes.json"}) {
            try {
                InputStream in = c.getAssets().open(name);
                byte[] head = new byte[8];
                int n = in.read(head);
                in.close();
                Bitmap b = BitmapFactory.decodeStream(c.getAssets().open(name));
                System.out.println("ASSET " + name + " first=" + n + " head=" + new String(head, 0, Math.max(0, n))
                        + " bitmap=" + (b == null ? "NULL" : b.getWidth() + "x" + b.getHeight()));
            } catch (Throwable t) {
                System.out.println("ASSET " + name + " FAILED " + t);
            }
        }
    }
}
