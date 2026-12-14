package com.hima.files;

import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.storage.StorageManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Installed apps with their storage use. When usage access is missing the size is reported as
 * "not available" rather than 0 (that silent zero was the COLTON/Malafaty failure in the log).
 */
public final class Apps {

    public static final class App {
        public final String pkg;
        public final String label;
        public final long size;
        public final boolean sizeKnown;
        public final Drawable icon;
        public final boolean system;

        App(String pkg, String label, long size, boolean sizeKnown, Drawable icon, boolean system) {
            this.pkg = pkg; this.label = label; this.size = size;
            this.sizeKnown = sizeKnown; this.icon = icon; this.system = system;
        }
    }

    private Apps() {}

    public static List<App> list(Context c) {
        List<App> out = new ArrayList<>();
        PackageManager pm = c.getPackageManager();
        StorageStatsManager ssm = (StorageStatsManager) c.getSystemService(Context.STORAGE_STATS_SERVICE);
        boolean usage = Access.usageAccess(c);
        List<ApplicationInfo> infos;
        try {
            infos = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        } catch (Throwable t) {
            AppLog.fail(c, "PackageManager.getInstalledApplications", t);
            return out;
        }
        for (ApplicationInfo ai : infos) {
            long size = 0;
            boolean known = false;
            if (usage && ssm != null) {
                try {
                    StorageStats st = ssm.queryStatsForUid(StorageManager.UUID_DEFAULT, ai.uid);
                    size = st.getAppBytes() + st.getDataBytes() + st.getCacheBytes();
                    known = true;
                } catch (Throwable t) {
                    known = false; // one app failing must not break the list
                }
            }
            String label;
            try { label = pm.getApplicationLabel(ai).toString(); }
            catch (Throwable t) { label = ai.packageName; }
            Drawable icon;
            try { icon = pm.getApplicationIcon(ai); } catch (Throwable t) { icon = null; }
            boolean system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            out.add(new App(ai.packageName, label, size, known, icon, system));
        }
        Collections.sort(out, new Comparator<App>() {
            @Override public int compare(App a, App b) {
                if (a.sizeKnown != b.sizeKnown) return a.sizeKnown ? -1 : 1;
                if (a.size != b.size) return Long.compare(b.size, a.size);
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return out;
    }

    public static long total(List<App> apps) {
        long t = 0;
        for (App a : apps) if (a.sizeKnown) t += a.size;
        return t;
    }
}
