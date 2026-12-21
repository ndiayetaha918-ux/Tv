package com.ivlo.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;

/** Bouton de verre : rond (icône seule) ou pilule (icône + texte, pour les listes de choix). */
final class RoundButton extends FocusView {
    private final Icon icon;
    private final Frost frost;
    private final String text;
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final float iconSize;
    private final RectF ib = new RectF();

    RoundButton(Context c, int iconType, String label, float iconSize) {
        this(c, iconType, label, iconSize, null);
    }

    RoundButton(Context c, int iconType, String label, float iconSize, String text) {
        super(c, 14, 32);
        this.text = text;
        this.iconSize = iconSize;
        icon = iconType < 0 ? null : new Icon(iconType, 0xFFF4F6FB);
        frost = new Frost(this, Ui.px(text == null ? 32 : 26));
        if (text == null) frost.round();
        scaleOn = text == null ? 1.08f : 1.03f;
        setContentDescription(label);
        tp.setTypeface(Ui.semi);
        tp.setTextSize(Ui.px(28));
        tp.setColor(0xFFF4F6FB);
    }

    @Override void contentChanged() {
        frost.setBounds(Math.round(box.left), Math.round(box.top), Math.round(box.right), Math.round(box.bottom));
        if (text == null) radius = box.height() / 2f / Ui.k;
        else radius = 26;
        frost.setCallback(this);
    }

    @Override protected boolean verifyDrawable(android.graphics.drawable.Drawable who) { return who == frost || super.verifyDrawable(who); }

    @Override void onOn(boolean on) { frost.setLit(on); }

    void resync() { frost.sync(); invalidate(); }

    @Override void drawContent(Canvas c) {
        frost.draw(c);
        float s = Ui.px(iconSize);
        if (text == null) {
            if (icon != null) {
                icon.setBounds(Math.round(box.centerX() - s / 2), Math.round(box.centerY() - s / 2), Math.round(box.centerX() + s / 2), Math.round(box.centerY() + s / 2));
                icon.draw(c);
            }
        } else {
            float x = box.left + Ui.px(30);
            if (icon != null) {
                icon.setBounds(Math.round(x), Math.round(box.centerY() - s / 2), Math.round(x + s), Math.round(box.centerY() + s / 2));
                icon.draw(c);
                x += s + Ui.px(20);
            }
            Paint.FontMetrics fm = tp.getFontMetrics();
            c.drawText(text, x, box.centerY() - (fm.ascent + fm.descent) / 2, tp);
        }
    }
}
