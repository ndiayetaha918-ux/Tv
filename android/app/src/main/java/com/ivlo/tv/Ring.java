package com.ivlo.tv;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;

/**
 * Contour de focus « console » : un filet blanc intérieur, un espace vide, puis un anneau à reflets.
 * L'anneau est fixe (le faire tourner repeindrait la tuile à chaque image).
 */
final class Ring {
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inner = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float cx = Float.NaN, cy = Float.NaN;

    Ring() {
        ring.setStyle(Paint.Style.STROKE);
        inner.setStyle(Paint.Style.STROKE);
        inner.setColor(0x9EFFFFFF);
    }

    /**
     * @param box     contour de l'élément (coordonnées de la vue)
     * @param radius  rayon de l'élément
     * @param gap     espace entre l'élément et l'anneau (maquette)
     * @param stroke  épaisseur de l'anneau (maquette)
     */
    void draw(Canvas c, RectF box, float radius, float gap, float stroke, int alpha) {
        if (alpha <= 0) return;
        float g = Ui.px(gap), s = Math.max(2f, Ui.px(stroke));
        if (box.centerX() != cx || box.centerY() != cy) {
            cx = box.centerX(); cy = box.centerY();
            SweepGradient sg = new SweepGradient(cx, cy,
                    new int[]{0x00FFFFFF, 0xFFFFFFFF, 0x8CAADCFF, 0x00FFFFFF, 0x00FFFFFF, 0xBFFFFFFF, 0x00FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 60 / 360f, 115 / 360f, 175 / 360f, 195 / 360f, 265 / 360f, 335 / 360f, 1f});
            Matrix m = new Matrix();
            m.setRotate(215 - 90, cx, cy);
            sg.setLocalMatrix(m);
            ring.setShader(sg);
        }
        ring.setStrokeWidth(s);
        ring.setAlpha(alpha);
        r.set(box);
        r.inset(-(g + s / 2f), -(g + s / 2f));
        c.drawRoundRect(r, radius + g + s / 2f, radius + g + s / 2f, ring);
        float iw = Math.max(1.5f, Ui.px(2));
        inner.setStrokeWidth(iw);
        inner.setAlpha(alpha * 0x9E / 255);
        r.set(box);
        r.inset(iw / 2f, iw / 2f);
        c.drawRoundRect(r, radius - iw / 2f, radius - iw / 2f, inner);
    }

    /** Filet irisé des panneaux de verre (bleu, violet, rose, or en haut à gauche ; vert d'eau en bas à droite). */
    static Shader iris(float cx, float cy) {
        SweepGradient sg = new SweepGradient(cx, cy,
                new int[]{0x00FFFFFF, 0x8078D2FF, 0x75AF8CFF, 0x6BFF87CD, 0x61FFD78C, 0x00FFFFFF, 0x00FFFFFF, 0x5782FFD7, 0x6678AFFF, 0x5CE18CFF, 0x00FFFFFF, 0x00FFFFFF},
                new float[]{0f, 22 / 360f, 40 / 360f, 58 / 360f, 76 / 360f, 100 / 360f, 175 / 360f, 198 / 360f, 216 / 360f, 234 / 360f, 258 / 360f, 1f});
        Matrix m = new Matrix();
        m.setRotate(200 - 90, cx, cy);
        sg.setLocalMatrix(m);
        return sg;
    }
}
