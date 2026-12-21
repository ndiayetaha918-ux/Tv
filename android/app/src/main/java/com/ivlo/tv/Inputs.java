package com.ivlo.tv;

import android.content.Context;
import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.List;

/** Sources du téléviseur : HDMI 1, HDMI 2, AV, antenne… lues dans le gestionnaire d'entrées TV d'Android. */
final class Inputs {
    static final class Input {
        String id, label;
        int type;
        boolean tuner;
    }

    private Inputs() {}

    static List<Input> load(Context c) {
        List<Input> out = new ArrayList<>();
        TvInputManager tm = (TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE);
        if (tm == null) return out;
        List<TvInputInfo> l;
        try { l = tm.getTvInputList(); } catch (Throwable t) { return out; }
        int hdmi = 0;
        List<Input> tuners = new ArrayList<>();
        for (TvInputInfo info : l) {
            if (info.isHidden(c)) continue;
            if (info.getParentId() != null && info.getType() != TvInputInfo.TYPE_HDMI) continue;
            Input in = new Input();
            in.id = info.getId();
            in.type = info.getType();
            CharSequence custom = info.loadCustomLabel(c), lb = info.loadLabel(c);
            in.label = !TextUtils.isEmpty(custom) ? custom.toString() : (lb == null ? "" : lb.toString());
            switch (in.type) {
                case TvInputInfo.TYPE_HDMI:
                    hdmi++;
                    if (TextUtils.isEmpty(in.label) || in.label.equalsIgnoreCase("hdmi")) in.label = "HDMI " + hdmi;
                    out.add(in);
                    break;
                case TvInputInfo.TYPE_TUNER:
                    in.tuner = true;
                    if (TextUtils.isEmpty(in.label)) in.label = "Antenne";
                    tuners.add(in);
                    break;
                case TvInputInfo.TYPE_COMPOSITE: if (TextUtils.isEmpty(in.label)) in.label = "AV"; out.add(in); break;
                case TvInputInfo.TYPE_COMPONENT: if (TextUtils.isEmpty(in.label)) in.label = "YPbPr"; out.add(in); break;
                case TvInputInfo.TYPE_VGA: if (TextUtils.isEmpty(in.label)) in.label = "VGA"; out.add(in); break;
                case TvInputInfo.TYPE_DISPLAY_PORT: if (TextUtils.isEmpty(in.label)) in.label = "DisplayPort"; out.add(in); break;
                case TvInputInfo.TYPE_SCART: if (TextUtils.isEmpty(in.label)) in.label = "Péritel"; out.add(in); break;
                case TvInputInfo.TYPE_SVIDEO: if (TextUtils.isEmpty(in.label)) in.label = "S-Vidéo"; out.add(in); break;
                default: break; // entrées logicielles des apps : ignorées
            }
        }
        out.sort((a, b) -> a.type == b.type ? a.label.compareToIgnoreCase(b.label) : Integer.compare(order(a.type), order(b.type)));
        out.addAll(0, tuners);
        return out;
    }

    private static int order(int t) { return t == TvInputInfo.TYPE_HDMI ? 0 : 1; }

    static void open(Context c, Input in) {
        Intent i = in.tuner
                ? new Intent(Intent.ACTION_VIEW, TvContract.buildChannelsUriForInput(in.id))
                : new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(in.id));
        if (Apps.start(c, i)) return;
        if (in.tuner) { Apps.openLiveTv(c); return; }
        Apps.toast(c, "La TV n'accepte pas le changement de source depuis une app");
        Apps.openLiveTv(c);
    }
}
