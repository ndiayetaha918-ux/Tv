package com.ivlo.tv;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Icônes de l'interface dessinées en vectoriel sur une grille de 24 (aucun fichier image). */
final class Icon extends Drawable {
    static final int SEARCH = 0, WIFI = 1, GEAR = 2, WEATHER = 3, INPUT = 4, PLUS = 5, IMAGE = 6, TV = 7, PLAY = 8, STORE = 9, CLEAN = 10;

    private final int type;
    private final Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path p = new Path();
    private final RectF r = new RectF();

    Icon(int type, int color) {
        this.type = type;
        s.setStyle(Paint.Style.STROKE);
        s.setStrokeCap(Paint.Cap.ROUND);
        s.setStrokeJoin(Paint.Join.ROUND);
        s.setColor(color);
        f.setStyle(Paint.Style.FILL);
        f.setColor(color);
    }

    @Override public void draw(Canvas c) {
        float w = getBounds().width(), h = getBounds().height(), u = Math.min(w, h) / 24f;
        c.save();
        c.translate(getBounds().left + (w - 24 * u) / 2, getBounds().top + (h - 24 * u) / 2);
        c.scale(u, u);
        s.setStrokeWidth(2f);
        s.setPathEffect(null);
        p.reset();
        switch (type) {
            case SEARCH:
                s.setStrokeWidth(2.2f);
                c.drawCircle(10.5f, 10.5f, 6.5f, s);
                c.drawLine(15.5f, 15.5f, 20f, 20f, s);
                break;
            case WIFI:
                s.setStrokeWidth(1.9f);
                arc(c, 12, 22.5f, 13.4f, -134, 88);
                arc(c, 12, 22.5f, 9.6f, -132, 84);
                arc(c, 12, 22.5f, 5.6f, -128, 76);
                c.drawCircle(12, 19.2f, 1.3f, f);
                break;
            case GEAR:
                s.setStrokeWidth(1.8f);
                c.drawCircle(12, 12, 3, s);
                c.drawCircle(12, 12, 6.4f, s);
                s.setStrokeWidth(2.6f);
                s.setStrokeCap(Paint.Cap.BUTT);
                s.setPathEffect(new DashPathEffect(new float[]{3.2f, 3.24f}, 0));
                c.drawCircle(12, 12, 8.2f, s);
                s.setStrokeCap(Paint.Cap.ROUND);
                break;
            case WEATHER:
                s.setStrokeWidth(1.4f);
                c.drawCircle(9.4f, 9f, 3.4f, s);
                c.drawLine(9.4f, 2.7f, 9.4f, 3.9f, s);
                c.drawLine(3.1f, 9f, 4.3f, 9f, s);
                c.drawLine(5f, 4.6f, 5.8f, 5.4f, s);
                c.drawLine(13.8f, 4.6f, 13f, 5.4f, s);
                p.moveTo(8.5f, 19.9f);
                p.lineTo(17.2f, 19.9f);
                p.cubicTo(19.3f, 19.9f, 20.6f, 18.2f, 20.4f, 16.3f);
                p.cubicTo(20.2f, 14.6f, 18.9f, 13.3f, 17.4f, 13f);
                p.cubicTo(16.6f, 10.6f, 14.4f, 9.2f, 12f, 9.6f);
                p.cubicTo(10f, 9.9f, 8.6f, 11.3f, 8.3f, 13.9f);
                p.cubicTo(6.6f, 14.1f, 5.5f, 15.5f, 5.6f, 17.1f);
                p.cubicTo(5.7f, 18.7f, 7f, 19.9f, 8.5f, 19.9f);
                p.close();
                int a = f.getAlpha();
                f.setAlpha(36);
                c.drawPath(p, f);
                f.setAlpha(a);
                c.drawPath(p, s);
                break;
            case INPUT:
                r.set(3, 6, 21, 18);
                c.drawRoundRect(r, 2.5f, 2.5f, s);
                p.moveTo(8, 12); p.lineTo(13.5f, 12);
                p.moveTo(11.2f, 9.6f); p.lineTo(13.7f, 12); p.lineTo(11.2f, 14.4f);
                c.drawPath(p, s);
                break;
            case PLUS:
                s.setStrokeWidth(2.4f);
                c.drawLine(12, 5, 12, 19, s);
                c.drawLine(5, 12, 19, 12, s);
                break;
            case IMAGE:
                r.set(3, 5, 21, 19);
                c.drawRoundRect(r, 2.5f, 2.5f, s);
                p.moveTo(5.5f, 16.5f); p.lineTo(10f, 11f); p.lineTo(13.5f, 14.5f); p.lineTo(15.5f, 12.5f); p.lineTo(19f, 16.5f);
                c.drawPath(p, s);
                c.drawCircle(15.8f, 8.8f, 1.5f, f);
                break;
            case TV:
                r.set(3, 7, 21, 19);
                c.drawRoundRect(r, 2.5f, 2.5f, s);
                p.moveTo(8.5f, 3); p.lineTo(12, 7); p.lineTo(15.5f, 3);
                c.drawPath(p, s);
                break;
            case PLAY:
                p.moveTo(8, 5.5f); p.lineTo(8, 18.5f); p.lineTo(18.5f, 12); p.close();
                c.drawPath(p, f);
                break;
            case STORE:
                p.moveTo(7, 4.5f); p.lineTo(7, 19.5f); p.lineTo(19.5f, 12); p.close();
                s.setStrokeWidth(1.9f);
                c.drawPath(p, s);
                c.drawLine(7, 4.5f, 14.6f, 14.8f, s);
                c.drawLine(7, 19.5f, 14.6f, 9.2f, s);
                break;
            case CLEAN:
                star(c, 10, 13, 7);
                star(c, 18.2f, 5.8f, 3.2f);
                break;
        }
        c.restore();
    }

    private void star(Canvas c, float x, float y, float r) {
        p.reset();
        float k = r * .22f;
        p.moveTo(x, y - r);
        p.quadTo(x + k, y - k, x + r, y);
        p.quadTo(x + k, y + k, x, y + r);
        p.quadTo(x - k, y + k, x - r, y);
        p.quadTo(x - k, y - k, x, y - r);
        p.close();
        c.drawPath(p, f);
    }

    private void arc(Canvas c, float cx, float cy, float rad, float start, float sweep) {
        r.set(cx - rad, cy - rad, cx + rad, cy + rad);
        c.drawArc(r, start, sweep, false, s);
    }

    @Override public void setAlpha(int a) { s.setAlpha(a); f.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter cf) { s.setColorFilter(cf); f.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
