package com.ivlo.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Élément focalisable. La vue est plus grande que l'élément (marge) pour que l'anneau de focus,
 * le point et l'agrandissement restent dans ses limites : pas de zone « sale » hors vue, pas d'artefact.
 * L'agrandissement passe par la transformation de la vue (le GPU recompose, rien n'est redessiné).
 */
abstract class FocusView extends View {
    final RectF box = new RectF();
    final Ring ring = new Ring();
    float margin, radius, scaleOn = 1.05f, liftOn = 0f, gap = 8f, stroke = 3f;
    boolean spring;
    float f; // 0 = repos, 1 = focus (anime l'anneau)
    private ValueAnimator fa;
    Runnable onClick;
    OnFocus onFocus;

    interface OnFocus { void focused(FocusView v); }

    FocusView(Context c, float margin, float radius) {
        super(c);
        this.margin = margin;
        this.radius = radius;
        setFocusable(true);
        setFocusableInTouchMode(true); // souris/air-mouse : le focus reste possible
        setClickable(true);
        setDefaultFocusHighlightEnabled(false);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        float m = Ui.px(margin);
        box.set(m, m, w - m, h - m);
        setPivotX(w / 2f);
        setPivotY(spring ? box.bottom : h / 2f);
        contentChanged();
    }

    void contentChanged() {}

    private boolean shownOn;

    @Override protected void onFocusChanged(boolean on, int dir, Rect prev) {
        super.onFocusChanged(on, dir, prev);
        setOn(on);
    }

    /** État visuel de focus (appelé aussi par les grilles, dont les cases ne prennent pas le focus elles-mêmes). */
    void setOn(boolean on) {
        if (on == shownOn) return;
        shownOn = on;
        animate().cancel();
        animate().scaleX(on ? scaleOn : 1f).scaleY(on ? scaleOn : 1f).translationY(on ? -Ui.px(liftOn) : 0)
                .setDuration(spring ? 380 : 260)
                .setInterpolator(spring && on ? new OvershootInterpolator(1.6f) : new DecelerateInterpolator(2f))
                .start();
        if (fa != null) fa.cancel();
        fa = ValueAnimator.ofFloat(f, on ? 1f : 0f);
        fa.setDuration(on ? focusDuration() : 220);
        fa.setInterpolator(new DecelerateInterpolator(2f));
        fa.addUpdateListener(a -> { f = (float) a.getAnimatedValue(); invalidate(); });
        fa.start();
        onOn(on);
        if (on && onFocus != null) onFocus.focused(this);
    }

    void onOn(boolean on) {}

    boolean isOn() { return shownOn; }

    long focusDuration() { return 280; }

    @Override public boolean onKeyUp(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BUTTON_A) {
            if (onClick != null) {
                press();
                onClick.run();
            }
            return true;
        }
        return super.onKeyUp(code, e);
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BUTTON_A) return true;
        return super.onKeyDown(code, e);
    }

    @Override public boolean performClick() {
        super.performClick();
        if (onClick != null) onClick.run();
        return true;
    }

    void press() {
        float s = shownOn ? scaleOn : 1f;
        animate().scaleX(s * .96f).scaleY(s * .96f).setDuration(90).setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> animate().scaleX(shownOn ? scaleOn : 1f).scaleY(shownOn ? scaleOn : 1f).setDuration(200).start()).start();
    }

    @Override protected void onDraw(Canvas c) {
        drawContent(c);
        if (f > 0.01f) drawRing(c);
    }

    void drawRing(Canvas c) {
        // l'anneau arrive en se resserrant légèrement (0,96 → 1)
        float k = .96f + .04f * f;
        c.save();
        c.scale(k, k, box.centerX(), box.centerY());
        ring.draw(c, box, Ui.px(radius), gap, stroke, Math.round(255 * f));
        c.restore();
    }

    abstract void drawContent(Canvas c);
}
