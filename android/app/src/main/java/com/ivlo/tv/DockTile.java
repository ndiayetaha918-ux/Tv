package com.ivlo.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;

/**
 * Tuile du dock « Mes applications » : la tuile choisie monte et grossit avec un léger rebond,
 * un reflet la traverse une fois, un point s'allume dessous. La face est rendue une seule fois en bitmap.
 */
final class DockTile extends FocusView {
    static final float SIZE = 124, MARGIN = 22, R = 30;

    final Apps.App app;
    final int iconType;
    private Bitmap face;
    private final Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint gloss = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmp = new RectF();
    private float sheenX = -1f;
    private android.animation.ValueAnimator sa;

    /** Tuile d'app. */
    DockTile(Context c, Apps.App app) { this(c, app, -1); }

    /** Tuile système (Sources, Chaînes TV, Fond d'écran, Nettoyage, +). */
    DockTile(Context c, int iconType) { this(c, null, iconType); }

    private DockTile(Context c, Apps.App app, int iconType) {
        super(c, MARGIN, R);
        this.app = app;
        this.iconType = iconType;
        scaleOn = 1.1f;
        liftOn = 8f;
        spring = true;
        stroke = 2.5f;
        gap = 8f;
        gloss.setStyle(Paint.Style.STROKE);
        dot.setColor(0xFFFFFFFF);
        setContentDescription(app != null ? app.label : null);
    }

    static int viewSize() { return Ui.px(SIZE + 2 * MARGIN); }

    @Override void contentChanged() {
        if (face != null || box.width() <= 0) return;
        int s = Math.round(box.width());
        face = app != null ? appFace(getContext(), app, s) : sysFace(iconType, s);
        BitmapShader bs = new BitmapShader(face, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setTranslate(box.left, box.top);
        bs.setLocalMatrix(m);
        fp.setShader(bs);
        gloss.setStrokeWidth(Math.max(1f, Ui.px(1.2f)));
        gloss.setShader(new LinearGradient(0, box.top, 0, box.bottom, new int[]{0x8CFFFFFF, 0x24FFFFFF, 0x14FFFFFF}, new float[]{0, .25f, 1}, Shader.TileMode.CLAMP));
    }

    @Override long focusDuration() { return 320; }

    @Override void onOn(boolean on) {
        if (sa != null) sa.cancel();
        if (on) {
            // reflet qui traverse la tuile une fois (1,2 s, seulement cette petite vue est repeinte)
            sa = android.animation.ValueAnimator.ofFloat(0f, 1f);
            sa.setStartDelay(80);
            sa.setDuration(1100);
            sa.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
            sa.addUpdateListener(a -> { sheenX = (float) a.getAnimatedValue(); invalidate(); });
            sa.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) { sheenX = -1f; invalidate(); }
            });
            sa.start();
        } else {
            sheenX = -1f;
        }
    }

    @Override void drawContent(Canvas c) {
        float r = Ui.px(R);
        if (face != null) c.drawRoundRect(box, r, r, fp);
        c.drawRoundRect(box, r, r, gloss);
        if (sheenX >= 0f) {
            float w = box.width(), x = box.left + w * (1.3f - 1.7f * sheenX);
            sheen.setShader(new LinearGradient(x - w * .35f, box.top, x + w * .35f, box.bottom,
                    new int[]{0x00FFFFFF, 0x57FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(box, r, r, sheen);
        }
        if (f > 0.01f) {
            dot.setAlpha(Math.round(230 * f));
            float d = Ui.px(3) * (.3f + .7f * f);
            c.drawCircle(box.centerX(), box.bottom + Ui.px(14), d, dot);
        }
    }

    // ---------- faces ----------

    static Bitmap appFace(Context c, Apps.App a, int s) {
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Path clip = new Path();
        float r = Ui.px(R);
        clip.addRoundRect(new RectF(0, 0, s, s), r, r, Path.Direction.CW);
        cv.clipPath(clip);
        Drawable ic = a.icon(c);
        if (ic instanceof AdaptiveIconDrawable) {
            // icône adaptative : calques étendus à pleine tuile (zone visible 72/108)
            AdaptiveIconDrawable ad = (AdaptiveIconDrawable) ic;
            int e = Math.round(s * .25f);
            Drawable bg = ad.getBackground(), fg = ad.getForeground();
            if (bg != null) { bg.setBounds(-e, -e, s + e, s + e); bg.draw(cv); } else cv.drawColor(0xFF22262E);
            if (fg != null) { fg.setBounds(-e, -e, s + e, s + e); fg.draw(cv); }
        } else {
            Drawable ban = a.banner(c);
            int col = a.color(c);
            Paint p = new Paint();
            p.setShader(new LinearGradient(0, 0, 0, s, Ui.darken(col, .78f), Ui.darken(col, .42f), Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, s, s, p);
            if (ic != null) {
                int is = Math.round(s * .64f), o = (s - is) / 2;
                ic.setBounds(o, o, o + is, o + is);
                ic.draw(cv);
            } else if (ban != null) {
                int bh = Math.round(s * .5625f), o = (s - bh) / 2;
                ban.setBounds(0, o, s, o + bh);
                ban.draw(cv);
            }
        }
        return b;
    }

    static Bitmap sysFace(int type, int s) {
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, s, s, 0x47FFFFFF, 0x14FFFFFF, Shader.TileMode.CLAMP));
        float r = Ui.px(R);
        cv.drawRoundRect(new RectF(0, 0, s, s), r, r, p);
        Icon ic = new Icon(type, 0xFFF4F6FB);
        int is = Math.round(s * .42f), o = (s - is) / 2;
        ic.setBounds(o, o, o + is, o + is);
        ic.draw(cv);
        return b;
    }
}
