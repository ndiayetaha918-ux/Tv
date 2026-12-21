package com.ivlo.tv;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Veille : la photo en plein écran, l'heure, la date et la météo en bas à gauche, « Appuyez sur OK » en bas à droite.
 * Écran fixe : l'horloge n'est réécrite qu'au changement de minute (signal système), aucune image n'est animée
 * en continu ; la pastille « OK » respire seulement quelques secondes puis se fige.
 */
final class VeilleView extends FrameLayout {
    private final TextView date, clock, wx;
    private final View pill;
    private Bitmap photo;
    private final Paint pp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint scrim = new Paint();
    private final Paint scrim2 = new Paint();
    private final Paint scrim3 = new Paint();
    private ObjectAnimator breathe;
    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateClock(); }
    };
    private boolean registered;

    VeilleView(Context c) {
        super(c);
        setWillNotDraw(false);
        setBackgroundColor(0xFF05070A);

        LinearLayout brand = brand(c, 30, .85f);
        addView(brand, Ui.at(96, 64, -1, -1));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        date = Ui.text(c, "", 32, Ui.clock, 0xE0FFFFFF);
        clock = Ui.text(c, "", 210, Ui.clock, 0xFFFFFFFF);
        clock.setLetterSpacing(-.045f);
        clock.setShadowLayer(Ui.px(40), 0, Ui.px(6), 0x59000000);
        clock.setFontFeatureSettings("tnum");
        wx = Ui.text(c, "", 26, Ui.regular, 0xE6FFFFFF);
        wx.setCompoundDrawablePadding(Ui.px(14));
        col.addView(date);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
        cl.topMargin = Ui.px(2);
        cl.leftMargin = -Ui.px(4);
        col.addView(clock, cl);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-2, -2);
        wl.topMargin = Ui.px(14);
        col.addView(wx, wl);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        lp.leftMargin = Ui.px(96);
        lp.bottomMargin = Ui.px(70);
        addView(col, lp);

        pill = new Pill(c);
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(Ui.px(300), Ui.px(70), Gravity.BOTTOM | Gravity.END);
        pl.rightMargin = Ui.px(96);
        pl.bottomMargin = Ui.px(80);
        addView(pill, pl);
        updateClock();
    }

    static LinearLayout brand(Context c, float size, float alpha) {
        LinearLayout b = new LinearLayout(c);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = Ui.text(c, "IVLO", size, Ui.brand, 0xFFFFFFFF);
        t.setLetterSpacing(.03f);
        b.addView(t);
        TextView tv = Ui.text(c, "TV", size * .375f, Ui.brand, 0xFFFFFFFF);
        tv.setLetterSpacing(.22f);
        tv.setPadding(Ui.px(size * .27f), Ui.px(size * .17f), Ui.px(size * .2f), Ui.px(size * .17f));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setCornerRadius(Ui.px(size * .22f));
        g.setStroke(Math.max(1, Ui.px(1.5f)), 0xBFFFFFFF);
        tv.setBackground(g);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.leftMargin = Ui.px(size * .35f);
        b.addView(tv, l);
        b.setAlpha(alpha);
        return b;
    }

    /** Charge la photo et démarre (à appeler quand la veille s'affiche). */
    void start() {
        if (photo == null) {
            final Context ac = getContext().getApplicationContext();
            Img.BG.execute(() -> {
                Bitmap b = Walls.veille(ac);
                Img.UI.post(() -> { if (registered) { photo = b; invalidate(); } });
            });
        }
        updateClock();
        Weather.get(getContext(), (t, l) -> {
            wx.setText(t + "°   " + l);
            Icon ic = new Icon(Icon.WEATHER, 0xF2FFFFFF);
            ic.setBounds(0, 0, Ui.px(38), Ui.px(38));
            wx.setCompoundDrawables(ic, null, null, null);
        });
        if (!registered) {
            getContext().registerReceiver(tick, new IntentFilter(Intent.ACTION_TIME_TICK));
            registered = true;
        }
        breathe(4);
        invalidate();
    }

    /** Libère la photo (la mémoire de la TV est comptée). */
    void stop() {
        if (registered) { try { getContext().unregisterReceiver(tick); } catch (Exception ignored) {} registered = false; }
        if (breathe != null) breathe.cancel();
        photo = null;
    }

    /** Petit saut de la pastille quand une touche autre que OK est pressée. */
    void nudge() {
        pill.animate().translationY(-Ui.px(10)).setDuration(150).setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> pill.animate().translationY(0).setDuration(300).start()).start();
        breathe(2);
    }

    private void breathe(int cycles) {
        if (breathe != null) breathe.cancel();
        pill.setAlpha(1f);
        breathe = ObjectAnimator.ofFloat(pill, View.ALPHA, 1f, .5f);
        breathe.setDuration(1400);
        breathe.setRepeatMode(ValueAnimator.REVERSE);
        breathe.setRepeatCount(cycles * 2 - 1);
        breathe.start();
    }

    void updateClock() {
        Date d = new Date();
        clock.setText(new SimpleDateFormat("HH:mm", Locale.FRENCH).format(d));
        String s = new SimpleDateFormat("EEEE d MMMM", Locale.FRENCH).format(d);
        date.setText(Character.toUpperCase(s.charAt(0)) + s.substring(1));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        scrim.setShader(new LinearGradient(0, h, 0, 0, new int[]{0x9E000000, 0x38000000, 0}, new float[]{0, .32f, .52f}, Shader.TileMode.CLAMP));
        scrim2.setShader(new LinearGradient(0, 0, w, 0, new int[]{0x59000000, 0}, new float[]{0, .4f}, Shader.TileMode.CLAMP));
        scrim3.setShader(new LinearGradient(0, 0, 0, h, new int[]{0x59000000, 0}, new float[]{0, .18f}, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas c) {
        if (photo != null) c.drawBitmap(photo, null, new RectF(0, 0, getWidth(), getHeight()), pp);
        c.drawRect(0, 0, getWidth(), getHeight(), scrim);
        c.drawRect(0, 0, getWidth(), getHeight(), scrim2);
        c.drawRect(0, 0, getWidth(), getHeight(), scrim3);
    }

    /** Pastille « Appuyez sur OK ». */
    static final class Pill extends View {
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG),
                txt = new Paint(Paint.ANTI_ALIAS_FLAG), kbd = new Paint(Paint.ANTI_ALIAS_FLAG), kt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Pill(Context c) {
            super(c);
            bg.setColor(0x47000000);
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(Math.max(1, Ui.px(1.2f)));
            edge.setColor(0x4DFFFFFF);
            txt.setTypeface(Ui.regular); txt.setTextSize(Ui.px(24)); txt.setColor(0xFFF4F6FB);
            kbd.setColor(0xFFFFFFFF);
            kt.setTypeface(Ui.semi); kt.setTextSize(Ui.px(19)); kt.setColor(0xFF0B0E14);
        }

        @Override protected void onDraw(Canvas c) {
            String s = "Appuyez sur", k = "OK";
            float tw = txt.measureText(s), kw = kt.measureText(k) + Ui.px(30), gap = Ui.px(16);
            float w = Ui.px(30) + tw + gap + kw + Ui.px(26), h = getHeight();
            float x0 = getWidth() - w;
            r.set(x0, 0, getWidth(), h);
            c.drawRoundRect(r, h / 2, h / 2, bg);
            r.inset(edge.getStrokeWidth() / 2, edge.getStrokeWidth() / 2);
            c.drawRoundRect(r, h / 2, h / 2, edge);
            Paint.FontMetrics fm = txt.getFontMetrics();
            c.drawText(s, x0 + Ui.px(30), h / 2 - (fm.ascent + fm.descent) / 2, txt);
            float kx = x0 + Ui.px(30) + tw + gap, kh = Ui.px(38);
            r.set(kx, (h - kh) / 2, kx + kw, (h + kh) / 2);
            c.drawRoundRect(r, Ui.px(12), Ui.px(12), kbd);
            Paint.FontMetrics km = kt.getFontMetrics();
            c.drawText(k, kx + Ui.px(15), h / 2 - (km.ascent + km.descent) / 2, kt);
        }
    }
}
