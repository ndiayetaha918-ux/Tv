package com.ivlo.tv;

import android.service.dreams.DreamService;

/** Écran de veille système « IVLO Veille » (Paramètres > Préférences de l'appareil > Économiseur d'écran). */
public final class VeilleDream extends DreamService {
    private VeilleView v;

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        Ui.init(this);
        v = new VeilleView(this);
        setContentView(v);
    }

    @Override public void onDreamingStarted() {
        super.onDreamingStarted();
        if (v != null) v.start();
    }

    @Override public void onDreamingStopped() {
        if (v != null) v.stop();
        super.onDreamingStopped();
    }
}
