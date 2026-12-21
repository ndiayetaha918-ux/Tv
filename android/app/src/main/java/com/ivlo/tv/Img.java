package com.ivlo.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.LruCache;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Un seul fil de travail en basse priorité pour tout ce qui est lourd (décodage, flou, composition). */
final class Img {
    static final ExecutorService BG = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(() -> { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); r.run(); }, "ivlo-bg");
        t.setDaemon(true);
        return t;
    });
    static final Handler UI = new Handler(Looper.getMainLooper());

    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    private Img() {}

    static Bitmap cached(String k) { return CACHE.get(k); }

    static void put(String k, Bitmap b) { if (k != null && b != null) CACHE.put(k, b); }

    /** Image distante ou locale (affiche « À suivre ») décodée près de la taille voulue. */
    static Bitmap poster(Context c, String uri, int w, int h) {
        if (uri == null) return null;
        String k = uri + "@" + w;
        Bitmap b = CACHE.get(k);
        if (b != null) return b;
        try {
            Uri u = Uri.parse(uri);
            String sc = u.getScheme();
            if ("http".equals(sc) || "https".equals(sc)) {
                byte[] data = fetch(uri);
                if (data == null) return null;
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(data, 0, data.length, o);
                o.inSampleSize = Walls.sample(o.outWidth, o.outHeight, w, h);
                o.inJustDecodeBounds = false;
                b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
            } else {
                b = Walls.decodeUri(c, u, w, h);
            }
        } catch (Throwable t) {
            b = null;
        }
        if (b != null) CACHE.put(k, b);
        return b;
    }

    private static byte[] fetch(String url) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(5000);
            con.setReadTimeout(8000);
            if (con.getResponseCode() != 200) return null;
            try (InputStream in = con.getInputStream()) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n, total = 0;
                while ((n = in.read(buf)) > 0) {
                    bo.write(buf, 0, n);
                    total += n;
                    if (total > 6 * 1024 * 1024) return null;
                }
                return bo.toByteArray();
            }
        } catch (Throwable t) {
            return null;
        } finally {
            if (con != null) con.disconnect();
        }
    }
}
