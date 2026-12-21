package com.ivlo.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.animation.DecelerateInterpolator;

/**
 * Grand cadre « On reprend ? ». Toute l'image (visuel, bord en verre liquide de 14 px, voile, liserés)
 * est composée UNE fois par reprise, hors du fil principal, en un seul bitmap ; l'ambilight est un
 * minuscule bitmap flou agrandi par le GPU. Changer de reprise = un fondu entre deux bitmaps.
 */
final class HeroView extends FocusView {
    static final float W = 1128, H = 584, M = 54, R = 44, BAND = 14;

    static final class Frame {
        Bitmap card, amb;
        String k, title, sub, btn;
    }

    private Frame cur, prev;
    private float t = 1f;
    private ValueAnimator xa;
    private Recents.Item item;
    private int token;
    private final Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint ap = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final TextPaint kP = new TextPaint(Paint.ANTI_ALIAS_FLAG), tP = new TextPaint(Paint.ANTI_ALIAS_FLAG),
            sP = new TextPaint(Paint.ANTI_ALIAS_FLAG), bP = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint btnBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Icon play = new Icon(Icon.PLAY, 0xFF0B0E14);
    private final RectF rr = new RectF(), ambR = new RectF();
    private final android.util.LruCache<String, Frame> frames = new android.util.LruCache<>(4);

    HeroView(Context c) {
        super(c, M, R);
        scaleOn = 1.02f;
        gap = 8f;
        kP.setTypeface(Ui.semi); kP.setTextSize(Ui.px(28)); kP.setColor(0xD1FFFFFF);
        tP.setTypeface(Ui.semi); tP.setTextSize(Ui.px(76)); tP.setColor(0xFFFFFFFF); tP.setLetterSpacing(-.03f);
        tP.setFakeBoldText(false);
        sP.setTypeface(Ui.regular); sP.setTextSize(Ui.px(24)); sP.setColor(Ui.MUT);
        bP.setTypeface(Ui.semi); bP.setTextSize(Ui.px(24)); bP.setColor(0xFF0B0E14);
        btnBg.setColor(0xFFFFFFFF);
        setContentDescription("On reprend ?");
    }

    static int viewW() { return Ui.px(W + 2 * M); }
    static int viewH() { return Ui.px(H + 2 * M); }

    Recents.Item item() { return item; }

    /** Affiche une reprise (null = aucune encore : accueil de bienvenue). */
    void show(Recents.Item it) {
        String key = it == null ? "none" : it.key();
        if (key.equals(curKey)) return;
        item = it;
        curKey = key;
        Frame fr = frames.get(key);
        if (fr != null) { swap(fr); return; }
        final int my = ++token;
        final Context c = getContext().getApplicationContext();
        final int w = Ui.px(W), h = Ui.px(H);
        Img.BG.execute(() -> {
            Frame f2 = compose(c, it, w, h);
            Img.UI.post(() -> {
                frames.put(key, f2);
                if (my == token) swap(f2);
            });
        });
    }

    private String curKey;

    private void swap(Frame f2) {
        prev = cur;
        cur = f2;
        if (xa != null) xa.cancel();
        if (prev == null || !isShown()) { t = 1f; prev = null; invalidate(); return; }
        t = 0f;
        xa = ValueAnimator.ofFloat(0f, 1f);
        xa.setDuration(420);
        xa.setInterpolator(new DecelerateInterpolator(1.5f));
        xa.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); invalidate(); });
        xa.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { prev = null; invalidate(); }
        });
        xa.start();
    }

    /** Vide le cache (changement de fond, d'apps…). */
    void reset() { frames.evictAll(); curKey = null; }

    @Override void drawContent(Canvas c) {
        if (prev != null && t < 1f) drawFrame(c, prev, 1f - t);
        if (cur != null) drawFrame(c, cur, prev != null ? t : 1f);
    }

    private void drawFrame(Canvas c, Frame fr, float a) {
        int al = Math.round(255 * a);
        if (fr.amb != null) {
            ap.setAlpha(Math.round(al * .32f));
            ambR.set(box.left - Ui.px(54), box.top - Ui.px(46), box.right + Ui.px(54), box.bottom + Ui.px(46));
            c.drawBitmap(fr.amb, null, ambR, ap);
        }
        bp.setAlpha(al);
        c.drawBitmap(fr.card, box.left, box.top, bp);

        // textes
        float x = box.left + Ui.px(56), maxW = Ui.px(fr.title != null && item != null && item.isProgram() ? 900 : 560);
        float btnH = Ui.px(60), btnY = box.bottom - Ui.px(46) - btnH;
        float subY = btnY - Ui.px(28);
        float titleY = subY - (fr.sub != null ? Ui.px(12) + Ui.px(24) : 0) - Ui.px(4);
        float kY = titleY - Ui.px(76) * .98f - Ui.px(6);
        kP.setAlpha(Math.round(.82f * al));
        c.drawText(fr.k, x, kY, kP);
        tP.setAlpha(al);
        c.drawText(TextUtils.ellipsize(fr.title, tP, maxW, TextUtils.TruncateAt.END).toString(), x, titleY, tP);
        if (fr.sub != null) {
            sP.setAlpha(Math.round(.66f * al));
            c.drawText(TextUtils.ellipsize(fr.sub, sP, maxW, TextUtils.TruncateAt.END).toString(), x, subY, sP);
        }
        float tw = bP.measureText(fr.btn);
        rr.set(x, btnY, x + Ui.px(24 + 26 + 14 + 30) + tw, btnY + btnH);
        btnBg.setAlpha(al);
        c.drawRoundRect(rr, Ui.px(20), Ui.px(20), btnBg);
        play.setAlpha(al);
        int is = Ui.px(26), iy = Math.round(rr.centerY() - is / 2f), ix = Math.round(x + Ui.px(24));
        play.setBounds(ix, iy, ix + is, iy + is);
        play.draw(c);
        bP.setAlpha(al);
        Paint.FontMetrics fm = bP.getFontMetrics();
        c.drawText(fr.btn, ix + is + Ui.px(14), rr.centerY() - (fm.ascent + fm.descent) / 2f, bP);
    }

    // ---------- composition (fil de travail) ----------

    static Frame compose(Context c, Recents.Item it, int w, int h) {
        Frame fr = new Frame();
        Bitmap art = null;
        boolean program = it != null && it.isProgram() && it.poster != null;
        if (program) {
            Bitmap p = Img.poster(c, it.poster, w, h);
            if (p != null) art = Walls.cover(p, w, h, .35f);
        }
        int col = it != null && it.app != null ? it.app.color(c) : 0xFF39465C;
        if (art == null) art = appArt(c, it, w, h, col);

        if (it == null) {
            fr.k = "IVLO TV";
            fr.title = "Bienvenue";
            fr.sub = "Vos dernières apps et vidéos apparaîtront ici";
            fr.btn = "Ouvrir le Play Store";
        } else {
            fr.k = "On reprend ?";
            fr.title = it.title;
            if (it.isProgram()) fr.sub = it.sub != null && !it.sub.equals(it.title) ? it.sub + "  ·  " + it.app.label : it.app.label;
            else fr.sub = null;
            fr.btn = "Reprendre";
        }

        Bitmap card = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(card);
        float R0 = Ui.px(R), b = Ui.px(BAND), R1 = Ui.px(30);
        RectF outer = new RectF(0, 0, w, h), inner = new RectF(b, b, w - b, h - b);

        // bord en verre liquide : le visuel flouté et éclairci, visible sur 14 px autour
        Bitmap soft = Blur.blur(art, Math.max(8, w / 10), Math.max(8, h / 10), 3);
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        android.graphics.BitmapShader bs = new android.graphics.BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(w / (float) soft.getWidth(), h / (float) soft.getHeight());
        bs.setLocalMatrix(m);
        sp.setShader(bs);
        cv.drawRoundRect(outer, R0, R0, sp);
        Paint lift = new Paint(Paint.ANTI_ALIAS_FLAG);
        lift.setShader(new LinearGradient(0, 0, w * .4f, h, new int[]{0x38FFFFFF, 0x0DFFFFFF, 0x1FFFFFFF}, new float[]{0, .45f, 1}, Shader.TileMode.CLAMP));
        cv.drawRoundRect(outer, R0, R0, lift);

        // visuel net à l'intérieur
        cv.save();
        Path clip = new Path();
        clip.addRoundRect(inner, R1, R1, Path.Direction.CW);
        cv.clipPath(clip);
        android.graphics.Matrix am = new android.graphics.Matrix();
        float s = Math.max(inner.width() / art.getWidth(), inner.height() / art.getHeight());
        am.setScale(s, s);
        am.postTranslate(inner.left + (inner.width() - art.getWidth() * s) / 2f, inner.top + (inner.height() - art.getHeight() * s) / 2f);
        cv.drawBitmap(art, am, new Paint(Paint.FILTER_BITMAP_FLAG));
        // voile pour la lisibilité du texte
        Paint sh = new Paint();
        sh.setShader(new LinearGradient(inner.left, 0, inner.right, 0, new int[]{0xDB06080E, 0x4006080E, 0x0006080E}, new float[]{0, .6f, 1}, Shader.TileMode.CLAMP));
        cv.drawRect(inner, sh);
        sh.setShader(new LinearGradient(0, inner.bottom, 0, inner.top, new int[]{0xB306080E, 0x0006080E}, new float[]{0, .55f}, Shader.TileMode.CLAMP));
        cv.drawRect(inner, sh);
        cv.restore();

        // liserés : filet clair + reflet irisé à l'extérieur, filet fin à l'intérieur
        Paint e = new Paint(Paint.ANTI_ALIAS_FLAG);
        e.setStyle(Paint.Style.STROKE);
        float sw = Math.max(1f, Ui.px(1.5f));
        e.setStrokeWidth(sw);
        RectF o2 = new RectF(outer);
        o2.inset(sw / 2, sw / 2);
        e.setShader(new LinearGradient(0, 0, w * .7f, h, new int[]{0xB3FFFFFF, 0x1AFFFFFF, 0x0DFFFFFF, 0x73FFFFFF}, new float[]{0, .35f, .6f, 1}, Shader.TileMode.CLAMP));
        cv.drawRoundRect(o2, R0, R0, e);
        e.setShader(Ring.iris(w / 2f, h / 2f));
        cv.drawRoundRect(o2, R0, R0, e);
        e.setShader(null);
        e.setStrokeWidth(Math.max(1f, Ui.px(1)));
        e.setColor(0x33FFFFFF);
        RectF i2 = new RectF(inner);
        i2.inset(-Ui.px(.5f), -Ui.px(.5f));
        cv.drawRoundRect(i2, R1 + 1, R1 + 1, e);
        fr.card = card;

        // ambilight : couleurs du visuel, très floues, bords fondus
        int aw = Math.max(16, Math.round((w + Ui.px(108)) / 10f)), ah = Math.max(12, Math.round((h + Ui.px(92)) / 10f));
        Bitmap amb = Bitmap.createBitmap(aw, ah, Bitmap.Config.ARGB_8888);
        Canvas ac = new Canvas(amb);
        ac.drawBitmap(soft, null, new RectF(0, 0, aw, ah), new Paint(Paint.FILTER_BITMAP_FLAG));
        amb = Blur.blur(amb, aw, ah, 2);
        ac = new Canvas(amb);
        Paint mk = new Paint();
        mk.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        float fx = aw * 70f / (W + 108), fy = ah * 60f / (H + 92);
        mk.setShader(new LinearGradient(0, 0, aw, 0, new int[]{0, 0xFF000000, 0xFF000000, 0}, new float[]{0, fx / aw, 1 - fx / aw, 1}, Shader.TileMode.CLAMP));
        ac.drawRect(0, 0, aw, ah, mk);
        mk.setShader(new LinearGradient(0, 0, 0, ah, new int[]{0, 0xFF000000, 0xFF000000, 0}, new float[]{0, fy / ah, 1 - fy / ah, 1}, Shader.TileMode.CLAMP));
        ac.drawRect(0, 0, aw, ah, mk);
        fr.amb = amb;
        soft.recycle();
        return fr;
    }

    /** Visuel d'une app sans affiche : sa couleur, sa bannière floutée en fond et nette à droite. */
    private static Bitmap appArt(Context c, Recents.Item it, int w, int h, int col) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, w, h, Ui.darken(col, .55f), Ui.darken(col, .16f), Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h, p);
        if (it == null || it.app == null) return b;
        Drawable ban = it.app.banner(c);
        Drawable ic = it.app.icon(c);
        if (ban != null) {
            Bitmap small = Ui.render(ban, 160, 90, 0);
            Bitmap bl = Blur.blur(small, 80, 45, 4);
            Paint fp = new Paint(Paint.FILTER_BITMAP_FLAG);
            fp.setAlpha(150);
            cv.drawBitmap(bl, null, new RectF(-w * .1f, -h * .1f, w * 1.1f, h * 1.1f), fp);
            small.recycle();
            bl.recycle();
            p.setShader(new LinearGradient(0, 0, w, 0, 0x99000000, 0x22000000, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, h, p);
            float bw = Ui.px(500), bh = bw * 9 / 16f, x = w - Ui.px(70) - bw, y = (h - bh) / 2f - Ui.px(20);
            Bitmap crisp = Ui.render(ban, Math.round(bw), Math.round(bh), 0);
            Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
            android.graphics.BitmapShader s = new android.graphics.BitmapShader(crisp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.setTranslate(x, y);
            s.setLocalMatrix(m);
            cp.setShader(s);
            cv.drawRoundRect(new RectF(x, y, x + bw, y + bh), Ui.px(26), Ui.px(26), cp);
        } else if (ic != null) {
            int is = Ui.px(260);
            int x = w - Ui.px(150) - is, y = (h - is) / 2 - Ui.px(20);
            ic.setBounds(x, y, x + is, y + is);
            ic.draw(cv);
        }
        return b;
    }
}
