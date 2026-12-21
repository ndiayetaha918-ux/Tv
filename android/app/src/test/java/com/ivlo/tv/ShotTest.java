package com.ivlo.tv;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.KeyEvent;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;

import static org.robolectric.Shadows.shadowOf;

/** Captures d'écran hors appareil (rendu natif) pour vérifier la mise en page. Lancé seulement avec -Dshots=dossier. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w1920dp-h1080dp-land-mdpi")
public class ShotTest {
    private static final String[][] FAKE = {
            {"com.google.android.youtube.tv", "YouTube", "FFFF0033"},
            {"com.netflix.ninja", "Netflix", "FF141414"},
            {"com.amazon.amazonvideo.livingroom", "Prime Video", "FF1A98FF"},
            {"com.disney.disneyplus", "Disney+", "FF0E1B4D"},
            {"com.spotify.tv.android", "Spotify", "FF1DB954"},
            {"com.canal.android.canal", "myCANAL", "FF000000"},
            {"tv.molotov.app", "Molotov", "FFFFD400"},
            {"com.google.android.youtube.tvmusic", "YouTube Music", "FFFF0000"},
            {"com.android.vending", "Play Store", "FF01875F"},
            {"org.videolan.vlc", "VLC", "FFFF8800"},
            {"com.apple.atve.androidtv.appletv", "Apple TV", "FF222222"},
    };

    @Test public void home() throws Exception {
        String dir = System.getProperty("shots", "");
        if (dir.isEmpty()) return;
        android.content.Context c = RuntimeEnvironment.getApplication();
        StringBuilder hist = new StringBuilder();
        long now = System.currentTimeMillis();
        for (int i = 0; i < FAKE.length; i++) {
            String[] f = FAKE[i];
            ApplicationInfo ai = new ApplicationInfo();
            ai.packageName = f[0];
            ai.enabled = true;
            ai.nonLocalizedLabel = f[1];
            PackageInfo pi = new PackageInfo();
            pi.packageName = f[0];
            pi.applicationInfo = ai;
            ActivityInfo act = new ActivityInfo();
            act.packageName = f[0];
            act.name = f[0] + ".Main";
            act.applicationInfo = ai;
            act.enabled = true;
            act.exported = true;
            act.nonLocalizedLabel = f[1];
            pi.activities = new ActivityInfo[]{act};
            shadowOf(c.getPackageManager()).installPackage(pi);
            ResolveInfo ri = new ResolveInfo();
            ri.activityInfo = act;
            ri.nonLocalizedLabel = f[1];
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
            shadowOf(c.getPackageManager()).addResolveInfoForIntent(q, ri);
            int col = (int) Long.parseLong(f[2], 16);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setColor(col);
            shadowOf(c.getPackageManager()).setApplicationIcon(f[0], g);
            if (i < 5) hist.append(i == 0 ? "" : ",").append(f[0]).append(':').append(now - i * 3600000L);
        }
        c.getSharedPreferences("ivlo", 0).edit().putString("hist", hist.toString()).commit();

        ActivityController<HomeActivity> ac = Robolectric.buildActivity(HomeActivity.class).setup();
        HomeActivity a = ac.get();
        settle();
        System.out.println("FOCUS0 " + a.getWindow().getDecorView().findFocus());
        shot(a.getWindow().getDecorView(), new File(dir, "home-hero.png"));
        key(a, KeyEvent.KEYCODE_DPAD_DOWN);
        key(a, KeyEvent.KEYCODE_DPAD_RIGHT);
        key(a, KeyEvent.KEYCODE_DPAD_RIGHT);
        key(a, KeyEvent.KEYCODE_DPAD_RIGHT);
        settle();
        System.out.println("FOCUS1 " + a.getWindow().getDecorView().findFocus());
        shot(a.getWindow().getDecorView(), new File(dir, "home-dock.png"));
        key(a, KeyEvent.KEYCODE_DPAD_UP);
        key(a, KeyEvent.KEYCODE_DPAD_RIGHT);
        key(a, KeyEvent.KEYCODE_DPAD_DOWN);
        settle();
        shot(a.getWindow().getDecorView(), new File(dir, "home-list.png"));
        for (int i = 0; i < 5; i++) key(a, KeyEvent.KEYCODE_DPAD_DOWN);
        for (int i = 0; i < 12; i++) key(a, KeyEvent.KEYCODE_DPAD_RIGHT);
        settle();
        shot(a.getWindow().getDecorView(), new File(dir, "home-dock-end.png"));
        java.lang.reflect.Method os = HomeActivity.class.getDeclaredMethod("openSources");
        os.setAccessible(true);
        os.invoke(a);
        settle();
        shot(a.getWindow().getDecorView(), new File(dir, "sources.png"));
        a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK));
        settle();
        // veille
        java.lang.reflect.Method m = HomeActivity.class.getDeclaredMethod("showVeille");
        m.setAccessible(true);
        m.invoke(a);
        settle();
        shot(a.getWindow().getDecorView(), new File(dir, "veille.png"));
    }

    @Test public void wallpaper() throws Exception {
        String dir = System.getProperty("shots", "");
        if (dir.isEmpty()) return;
        WallpaperActivity a = Robolectric.buildActivity(WallpaperActivity.class).setup().get();
        settle();
        shot(a.getWindow().getDecorView(), new File(dir, "wallpaper.png"));
    }

    @Test public void clean() throws Exception {
        String dir = System.getProperty("shots", "");
        if (dir.isEmpty()) return;
        CleanActivity a = Robolectric.buildActivity(CleanActivity.class).setup().get();
        settle();
        shot(a.getWindow().getDecorView(), new File(dir, "clean.png"));
    }

    private static void key(android.app.Activity a, int k) {
        a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, k));
        a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, k));
        settle();
    }

    private static void settle() {
        for (int i = 0; i < 30; i++) {
            try { Thread.sleep(60); } catch (InterruptedException ignored) {}
            ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS);
        }
    }

    private static void shot(View v, File f) throws Exception {
        v.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1920, 1080);
        Bitmap b = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
