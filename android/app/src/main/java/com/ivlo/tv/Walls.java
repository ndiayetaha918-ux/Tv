package com.ivlo.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Fonds d'écran. Le fond de l'accueil est composé une fois (image + voile sombre) à la taille de l'écran,
 * et sa version floue (1/4) sert au « verre gelé » des panneaux : aucun flou n'est calculé en direct.
 */
final class Walls {
    static final String[] RES_NAMES = {"montagne", "prisme", "bulle", "ruban"};
    static final String[] RES_LABELS = {"Montagne", "Prisme", "Bulle", "Ruban"};
    static final int[] RES_IDS = {R.drawable.fond_montagne, R.drawable.fond_prisme, R.drawable.fond_bulle, R.drawable.fond_ruban};

    static final String HOME = "home", VEILLE = "veille";

    /** Fond de l'accueil, voile compris, et sa version floue au quart. */
    static Bitmap home, homeBlur;
    static float blurScale = 4f;
    private static int loadedVer = -1;

    private Walls() {}

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("ivlo", Context.MODE_PRIVATE); }

    static int version(Context c) { return prefs(c).getInt("wall_ver", 0); }

    static void bump(Context c) { prefs(c).edit().putInt("wall_ver", version(c) + 1).apply(); }

    /** Choix courant : "res:montagne" ou "file". */
    static String choice(Context c, String target) {
        return prefs(c).getString("wall_" + target, HOME.equals(target) ? "res:montagne" : "default");
    }

    static File file(Context c, String target) { return new File(c.getFilesDir(), "wall_" + target + ".jpg"); }

    /** Charge le fond de l'accueil si le choix a changé. Retourne true si de nouveaux bitmaps sont prêts. */
    static synchronized boolean ensureHome(Context c) {
        int v = version(c);
        if (home != null && v == loadedVer) return false;
        int w = Ui.screenW, h = Ui.screenH;
        Bitmap src = decode(c, choice(c, HOME), w, h);
        if (src == null) src = decodeRes(c, RES_IDS[0], w, h);
        Bitmap comp = cover(src, w, h);
        if (comp != src) src.recycle();
        if (!comp.isMutable()) { Bitmap m = comp.copy(Bitmap.Config.ARGB_8888, true); comp.recycle(); comp = m; }
        Canvas cv = new Canvas(comp);
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x7303060C, 0x4D03060C, 0x9E03060C}, new float[]{0f, .45f, 1f}, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h, p);
        Bitmap blur = Blur.blur(comp, Math.round(w / blurScale), Math.round(h / blurScale), Math.max(2, Math.round(6 * w / 1920f)));
        home = comp;
        homeBlur = blur;
        loadedVer = v;
        return true;
    }

    /** Photo de la veille à la taille de l'écran (à libérer après usage). */
    static Bitmap veille(Context c) {
        int w = Ui.screenW, h = Ui.screenH;
        String ch = choice(c, VEILLE);
        Bitmap b = null;
        if (!"default".equals(ch)) b = decode(c, ch, w, h);
        if (b == null) {
            try (InputStream in = c.getAssets().open("veille.jpg")) {
                b = BitmapFactory.decodeStream(in);
            } catch (Exception ignored) {}
        }
        if (b == null) b = decode(c, choice(c, HOME), w, h);
        if (b == null) b = decodeRes(c, RES_IDS[0], w, h);
        Bitmap out = cover(b, w, h, .35f);
        if (out != b) b.recycle();
        return out;
    }

    static Bitmap decode(Context c, String choice, int w, int h) {
        if (choice == null) return null;
        if (choice.startsWith("res:")) {
            String n = choice.substring(4);
            for (int i = 0; i < RES_NAMES.length; i++) if (RES_NAMES[i].equals(n)) return decodeRes(c, RES_IDS[i], w, h);
            return null;
        }
        if (choice.equals("file")) return null;
        File f = new File(c.getFilesDir(), choice);
        if (!f.exists()) return null;
        return decodeUri(c, Uri.fromFile(f), w, h);
    }

    static Bitmap decodeRes(Context c, int id, int w, int h) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeResource(c.getResources(), id, o);
        o.inSampleSize = sample(o.outWidth, o.outHeight, w, h);
        o.inJustDecodeBounds = false;
        o.inScaled = false;
        return BitmapFactory.decodeResource(c.getResources(), id, o);
    }

    /** Décode une image (fichier, MediaStore, clé USB) en limitant la mémoire. */
    static Bitmap decodeUri(Context c, Uri u, int w, int h) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); }
            if (o.outWidth <= 0) return null;
            o.inSampleSize = sample(o.outWidth, o.outHeight, w, h);
            o.inJustDecodeBounds = false;
            Bitmap b;
            try (InputStream in = c.getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in, null, o); }
            if (b == null) return null;
            int rot = Exif.rotation(c, u);
            if (rot != 0) {
                Matrix m = new Matrix();
                m.postRotate(rot);
                Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
                if (r != b) b.recycle();
                b = r;
            }
            return b;
        } catch (Throwable t) {
            return null;
        }
    }

    static int sample(int sw, int sh, int w, int h) {
        int s = 1;
        while (sw / (s * 2) >= w && sh / (s * 2) >= h) s *= 2;
        return s;
    }

    static Bitmap cover(Bitmap b, int w, int h) { return cover(b, w, h, .5f); }

    /** Recadrage « cover » ; fy place le cadrage vertical (0 haut, .5 centre). */
    static Bitmap cover(Bitmap b, int w, int h, float fy) {
        if (b.getWidth() == w && b.getHeight() == h) return b;
        float s = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight());
        float dw = b.getWidth() * s, dh = b.getHeight() * s;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Matrix m = new Matrix();
        m.setScale(s, s);
        m.postTranslate((w - dw) / 2f, (h - dh) * fy);
        cv.drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        return out;
    }

    /** Enregistre l'image choisie pour l'accueil ou la veille (recadrée à 1920×1080 au plus). */
    static boolean save(Context c, Uri u, String target) {
        int w = Math.min(1920, Ui.screenW), h = Math.min(1080, Ui.screenH);
        Bitmap b = decodeUri(c, u, w, h);
        if (b == null) return false;
        Bitmap out = HOME.equals(target) ? cover(b, w, h) : b;
        File f = file(c, target);
        try (FileOutputStream fo = new FileOutputStream(f)) {
            out.compress(Bitmap.CompressFormat.JPEG, 90, fo);
        } catch (Exception e) {
            return false;
        } finally {
            if (out != b) out.recycle();
            b.recycle();
        }
        prefs(c).edit().putString("wall_" + target, f.getName()).apply();
        bump(c);
        return true;
    }

    static void choose(Context c, String target, String value) {
        prefs(c).edit().putString("wall_" + target, value).apply();
        bump(c);
    }
}
