package com.ivlo.tv;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * « Verre gelé » : au lieu d'un flou en direct (trop lourd pour un Mali-450), le panneau affiche la portion
 * du fond déjà floutée qui se trouve derrière lui, puis un reflet, un liseré clair et un filet irisé discret.
 * Tout est statique : rien n'est redessiné tant que le panneau ne change pas.
 */
final class Frost extends Drawable {
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tone = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iris = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint LIT = new Paint(Paint.ANTI_ALIAS_FLAG);
    static { LIT.setColor(0x1CFFFFFF); }
    private final RectF r = new RectF();
    private final Matrix m = new Matrix();
    private final View host;
    private float radius;
    private boolean lit, round;
    private Bitmap src;
    private int ox = Integer.MIN_VALUE, oy;
    private final int[] loc = new int[2];

    Frost(View host, float radius) {
        this.host = host;
        this.radius = radius;
        edge.setStyle(Paint.Style.STROKE);
        iris.setStyle(Paint.Style.STROKE);
        host.addOnLayoutChangeListener((v, l, t, rr, b, ol, ot, orr, ob) -> sync());
    }

    /** Pour les boutons ronds : rayon = moitié de la hauteur. */
    Frost round() { round = true; return this; }

    void setLit(boolean on) { if (lit != on) { lit = on; invalidateSelf(); } }

    /** Recale l'image floue sur la position du panneau à l'écran (après mise en page ou changement de fond). */
    void sync() {
        host.getLocationInWindow(loc);
        // la position mesurée inclut l'échelle de focus éventuelle : on la retire
        float sx = host.getScaleX(), sy = host.getScaleY();
        int x = Math.round(loc[0] + host.getPivotX() * (sx - 1));
        int y = Math.round(loc[1] + host.getPivotY() * (sy - 1));
        if (src != Walls.homeBlur || x != ox || y != oy) {
            ox = x; oy = y;
            src = Walls.homeBlur;
            if (src != null) {
                BitmapShader s = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                m.setScale(Walls.blurScale, Walls.blurScale);
                m.postTranslate(-ox, -oy);
                s.setLocalMatrix(m);
                bg.setShader(s);
            }
            invalidateSelf();
        }
    }

    @Override protected void onBoundsChange(Rect b) {
        float w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        float rad = round ? h / 2f : radius;
        sheen.setShader(new RadialGradient(b.left, b.top, Math.max(w, h) * .62f,
                new int[]{0x33FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        tone.setShader(new LinearGradient(0, b.top, 0, b.bottom, 0x1AFFFFFF, 0x09FFFFFF, Shader.TileMode.CLAMP));
        edge.setStrokeWidth(Math.max(1f, Ui.px(1.5f)));
        edge.setShader(new LinearGradient(b.left, b.top, b.left + w * .7f, b.bottom,
                new int[]{0x99FFFFFF, 0x14FFFFFF, 0x00FFFFFF, 0x38FFFFFF, 0x66FFFFFF},
                new float[]{0f, .3f, .55f, .85f, 1f}, Shader.TileMode.CLAMP));
        iris.setStrokeWidth(Math.max(1f, Ui.px(1.5f)));
        iris.setShader(Ring.iris(b.exactCenterX(), b.exactCenterY()));
        radius = rad;
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        r.set(b);
        if (src != Walls.homeBlur) sync();
        if (bg.getShader() != null) c.drawRoundRect(r, radius, radius, bg);
        c.drawRoundRect(r, radius, radius, sheen);
        c.drawRoundRect(r, radius, radius, tone);
        if (lit) c.drawRoundRect(r, radius, radius, LIT);
        float h = edge.getStrokeWidth() / 2f;
        r.inset(h, h);
        c.drawRoundRect(r, radius - h, radius - h, edge);
        c.drawRoundRect(r, radius - h, radius - h, iris);
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
