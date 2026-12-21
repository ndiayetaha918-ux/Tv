package com.ivlo.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;

/** Ligne « En cours sur vos apps » : vignette, titre, app. Aucune heure. */
final class RowView extends FocusView {
    static final float W = 520, H = 92, MARGIN = 14;

    final Recents.Item item;
    boolean current;
    private Bitmap thumb, logo;
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint curP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint t1 = new TextPaint(Paint.ANTI_ALIAS_FLAG), t2 = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF th = new RectF(), lg = new RectF();
    private String title, sub;

    RowView(Context c, Recents.Item it) {
        super(c, MARGIN, 22);
        item = it;
        scaleOn = 1.03f;
        t1.setTypeface(Ui.semi); t1.setTextSize(Ui.px(24)); t1.setColor(0xFFF4F6FB);
        t2.setTypeface(Ui.regular); t2.setTextSize(Ui.px(18)); t2.setColor(Ui.MUT);
        curP.setColor(0x1AFFFFFF);
        title = it.title;
        sub = it.isProgram() ? (it.sub != null && !it.sub.equals(it.title) ? it.sub + "  ·  " + it.app.label : it.app.label) : null;
        setContentDescription(title);
    }

    static int viewW() { return Ui.px(W + 2 * MARGIN); }
    static int viewH() { return Ui.px(H + 2 * MARGIN); }

    void setCurrent(boolean on) { if (current != on) { current = on; invalidate(); } }

    @Override void contentChanged() {
        float x = box.left + Ui.px(10), y = box.top + Ui.px(8);
        th.set(x, y, x + Ui.px(136), y + Ui.px(76));
        lg.set(th.left + Ui.px(6), th.bottom - Ui.px(34), th.left + Ui.px(34), th.bottom - Ui.px(6));
        if (thumb == null) load();
    }

    private void load() {
        final int w = Math.round(th.width()), h = Math.round(th.height());
        if (w <= 0) return;
        final Context c = getContext().getApplicationContext();
        Img.BG.execute(() -> {
            Bitmap b = null;
            if (item.poster != null) {
                Bitmap p = Img.poster(c, item.poster, w * 2, h * 2);
                if (p != null) b = Walls.cover(p, w, h, .35f);
            }
            Bitmap lgB = null;
            if (b == null) {
                Drawable ban = item.app.banner(c);
                if (ban != null) b = Ui.render(ban, w, h, item.app.color(c));
                else {
                    b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    Canvas cv = new Canvas(b);
                    cv.drawColor(Ui.darken(item.app.color(c), .5f));
                    Drawable ic = item.app.icon(c);
                    if (ic != null) { int s = Math.round(h * .7f); ic.setBounds((w - s) / 2, (h - s) / 2, (w + s) / 2, (h + s) / 2); ic.draw(cv); }
                }
            } else {
                int s = Ui.px(28);
                lgB = DockTile.appFace(c, item.app, s * 2);
            }
            final Bitmap fb = b, fl = lgB;
            Img.UI.post(() -> { setThumb(fb, fl); });
        });
    }

    private void setThumb(Bitmap b, Bitmap l) {
        thumb = b;
        logo = l;
        BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(th.width() / b.getWidth(), th.height() / b.getHeight());
        m.postTranslate(th.left, th.top);
        s.setLocalMatrix(m);
        tp.setShader(s);
        if (l != null) {
            BitmapShader ls = new BitmapShader(l, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix lm = new Matrix();
            lm.setScale(lg.width() / l.getWidth(), lg.height() / l.getHeight());
            lm.postTranslate(lg.left, lg.top);
            ls.setLocalMatrix(lm);
            lp.setShader(ls);
        }
        invalidate();
    }

    @Override void drawContent(Canvas c) {
        float r = Ui.px(22);
        if (current || f > 0) {
            curP.setAlpha(Math.round(26 + 14 * f));
            c.drawRoundRect(box, r, r, curP);
        }
        if (thumb != null) c.drawRoundRect(th, Ui.px(14), Ui.px(14), tp);
        if (logo != null) c.drawRoundRect(lg, Ui.px(7), Ui.px(7), lp);
        float x = th.right + Ui.px(20), maxW = box.right - Ui.px(14) - x;
        Paint.FontMetrics a = t1.getFontMetrics(), b = t2.getFontMetrics();
        float total = (a.descent - a.ascent) + (sub == null ? 0 : Ui.px(4) + (b.descent - b.ascent));
        float y0 = box.centerY() - total / 2f;
        c.drawText(TextUtils.ellipsize(title, t1, maxW, TextUtils.TruncateAt.END).toString(), x, y0 - a.ascent, t1);
        if (sub != null) c.drawText(TextUtils.ellipsize(sub, t2, maxW, TextUtils.TruncateAt.END).toString(), x, y0 + (a.descent - a.ascent) + Ui.px(4) - b.ascent, t2);
    }
}
