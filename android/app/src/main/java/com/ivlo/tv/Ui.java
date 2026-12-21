package com.ivlo.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Mise à l'échelle sur une maquette 1920×1080, polices et petits outils graphiques. */
final class Ui {
    static float k = 1f;
    static int screenW = 1920, screenH = 1080;
    static Typeface brand, regular, semi, clock;

    static final int INK = 0xFFF4F6FB;
    static final int MUT = 0xA8F4F6FB;

    private Ui() {}

    static void init(Context c) {
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        screenW = Math.max(m.widthPixels, m.heightPixels);
        screenH = Math.min(m.widthPixels, m.heightPixels);
        k = screenW / 1920f;
        if (brand == null) {
            brand = c.getResources().getFont(R.font.unbounded_bold);
            regular = c.getResources().getFont(R.font.inter_regular);
            semi = c.getResources().getFont(R.font.inter_semibold);
            clock = c.getResources().getFont(R.font.intertight_medium);
        }
    }

    /** Pixels de la maquette 1920×1080 vers pixels réels. */
    static int px(float d) { return Math.round(d * k); }

    static TextView text(Context c, CharSequence s, float size, Typeface tf, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size));
        t.setTypeface(tf);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    /** Position absolue (maquette) dans un FrameLayout. */
    static FrameLayout.LayoutParams at(float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                w < 0 ? FrameLayout.LayoutParams.WRAP_CONTENT : px(w),
                h < 0 ? FrameLayout.LayoutParams.WRAP_CONTENT : px(h));
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.leftMargin = px(x);
        lp.topMargin = px(y);
        return lp;
    }

    static FrameLayout.LayoutParams fill() {
        return new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
    }

    static GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(px(radius));
        return g;
    }

    /** Couleur moyenne d'un drawable, rendu sur 12×12 px (une fois par app). */
    static int avgColor(Drawable d) {
        if (d == null) return 0xFF2A2F3A;
        Bitmap b = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        d.setBounds(0, 0, 12, 12);
        d.draw(cv);
        long r = 0, g = 0, bl = 0, n = 0;
        for (int y = 0; y < 12; y++) for (int x = 0; x < 12; x++) {
            int p = b.getPixel(x, y);
            int a = Color.alpha(p);
            if (a < 60) continue;
            r += Color.red(p); g += Color.green(p); bl += Color.blue(p); n++;
        }
        b.recycle();
        if (n == 0) return 0xFF2A2F3A;
        float[] hsv = new float[3];
        Color.RGBToHSV((int) (r / n), (int) (g / n), (int) (bl / n), hsv);
        hsv[1] = Math.min(1f, hsv[1] * 1.25f);
        return Color.HSVToColor(hsv);
    }

    static int withAlpha(int color, float a) {
        return (Math.round(a * 255) << 24) | (color & 0xFFFFFF);
    }

    static int darken(int color, float f) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] *= f;
        return Color.HSVToColor(hsv);
    }

    /** Rend un drawable dans un bitmap de la taille voulue. */
    static Bitmap render(Drawable d, int w, int h, int bg) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(bg);
        if (d != null) {
            d.setBounds(0, 0, w, h);
            d.draw(cv);
        }
        return b;
    }
}
