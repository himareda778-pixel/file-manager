package com.hima.files;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Opening files through Android's own app chooser (his rule, 2026-11-25): the system asks which app
 * to use, like Samsung does. A per-file read grant goes with the intent; nothing is exported.
 */
public final class OpenWith {

    private OpenWith() {}

    public static boolean open(Context c, String path) {
        File f = new File(path);
        if (!f.isFile()) { AppLog.fail(c, "OpenWith.open", "not a file"); return false; }
        String mime = Fs.mimeOf(f.getName());
        Uri uri = MfProvider.uriFor(path);
        Intent view = new Intent(Intent.ACTION_VIEW);
        view.setDataAndType(uri, mime);
        view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent chooser = Intent.createChooser(view, "افتح بواسطة");
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(chooser);
            return true;
        } catch (Throwable t) {
            AppLog.fail(c, "startActivity(ACTION_VIEW " + mime + ")", t);
            return false;
        }
    }

    public static boolean share(Context c, List<String> paths) {
        if (paths == null || paths.isEmpty()) return false;
        ArrayList<Uri> uris = new ArrayList<>();
        for (String p : paths) {
            File f = new File(p);
            if (f.isFile()) uris.add(MfProvider.uriFor(p));
        }
        if (uris.isEmpty()) return false;
        Intent send;
        if (uris.size() == 1) {
            send = new Intent(Intent.ACTION_SEND);
            send.setType(Fs.mimeOf(new File(paths.get(0)).getName()));
            send.putExtra(Intent.EXTRA_STREAM, uris.get(0));
        } else {
            send = new Intent(Intent.ACTION_SEND_MULTIPLE);
            send.setType("*/*");
            send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent chooser = Intent.createChooser(send, "شارك");
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(chooser);
            return true;
        } catch (Throwable t) {
            AppLog.fail(c, "startActivity(ACTION_SEND)", t);
            return false;
        }
    }

    public static boolean openUrl(Context c, String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            AppLog.fail(c, "startActivity(VIEW " + url + ")", t);
            return false;
        }
    }
}
