package com.ivlo.tv;

import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Panneau de choix en verre (Sources…), centré sur un voile sombre. */
final class Panel extends FrameLayout {
    static final class Choice {
        final int icon;
        final String label;
        final Runnable run;

        Choice(int icon, String label, Runnable run) { this.icon = icon; this.label = label; this.run = run; }
    }

    private final List<RoundButton> items = new ArrayList<>();
    private final FrameLayout card;

    Panel(Context c, String title, List<Choice> choices) {
        super(c);
        setBackgroundColor(0xA6000000);
        setClickable(true);
        setClipChildren(false);
        int n = choices.size();
        float itemH = 84, gap = 12, cw = 640;
        float ch = 40 + 50 + 24 + n * itemH + (n - 1) * gap + 40;
        float cx = (1920 - cw) / 2f, cy = Math.max(60, (1080 - ch) / 2f);
        card = new FrameLayout(c);
        card.setClipChildren(false);
        card.setBackground(new Frost(card, Ui.px(40)));
        addView(card, Ui.at(cx, cy, cw, ch));
        TextView t = Ui.text(c, title, 38, Ui.semi, 0xFFF4F6FB);
        card.addView(t, Ui.at(44, 40, -1, -1));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        card.addView(col, Ui.at(40 - 14, 40 + 50 + 24 - 14, cw - 80 + 28, -1));
        for (int i = 0; i < n; i++) {
            Choice ch1 = choices.get(i);
            RoundButton b = new RoundButton(c, ch1.icon, ch1.label, 32, ch1.label);
            b.onClick = ch1.run;
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Ui.px(cw - 80 + 28), Ui.px(itemH + 28));
            if (i > 0) l.topMargin = Ui.px(gap - 28);
            col.addView(b, l);
            items.add(b);
        }
    }

    void open() {
        setAlpha(0f);
        card.setTranslationY(Ui.px(24));
        animate().alpha(1f).setDuration(220).start();
        card.animate().translationY(0).setDuration(320).setInterpolator(new DecelerateInterpolator(2f)).start();
        if (!items.isEmpty()) items.get(0).requestFocus();
    }

    void close(Runnable done) {
        animate().alpha(0f).setDuration(180).withEndAction(done).start();
    }

    boolean move(int k) {
        View f = findFocus();
        int i = items.indexOf(f);
        if (i < 0) { if (!items.isEmpty()) items.get(0).requestFocus(); return true; }
        if (k == KeyEvent.KEYCODE_DPAD_UP && i > 0) items.get(i - 1).requestFocus();
        if (k == KeyEvent.KEYCODE_DPAD_DOWN && i < items.size() - 1) items.get(i + 1).requestFocus();
        return true;
    }
}
