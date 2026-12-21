package com.ivlo.tv;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.BitmapDrawable;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.Locale;

/**
 * Nettoyage sans ADB : mémoire et stockage, état de l'ADB réseau, puis les apps superflues présentes sur
 * cette TV. Une app choisie ouvre sa fiche Android, où « Désactiver » la coupe (réversible avec « Activer »).
 * Si l'ADB réseau est ouvert, tools/ivlo.sh fait tout cela automatiquement depuis un ordinateur.
 */
public final class CleanActivity extends Activity {
    private LinearLayout col;
    private TextView mem, adb;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.init(this);
        Walls.ensureHome(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackground(new BitmapDrawable(getResources(), Walls.home));
        TextView title = Ui.text(this, "Nettoyage", 56, Ui.semi, 0xFFF4F6FB);
        root.addView(title, Ui.at(96, 64, -1, -1));
        mem = Ui.text(this, "", 26, Ui.regular, 0xFFF4F6FB);
        root.addView(mem, Ui.at(98, 146, 1700, -1));
        adb = Ui.text(this, "", 22, Ui.regular, Ui.MUT);
        adb.setSingleLine(false);
        root.addView(adb, Ui.at(98, 188, 1700, -1));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setVerticalFadingEdgeEnabled(true);
        sv.setFadingEdgeLength(Ui.px(60));
        sv.setClipToPadding(false);
        sv.setPadding(0, Ui.px(10), 0, Ui.px(60));
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        col.setPadding(Ui.px(96 - 14), 0, 0, 0);
        sv.addView(col);
        root.addView(sv, Ui.at(0, 262, 1920, 1080 - 262));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        stats();
        list();
    }

    private void stats() {
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        mem.setText(String.format(Locale.FRENCH, "Mémoire libre  %d Mo sur %d Mo     ·     Stockage libre  %.1f Go sur %.1f Go",
                mi.availMem >> 20, mi.totalMem >> 20, fs.getAvailableBytes() / 1e9, fs.getTotalBytes() / 1e9));
        adb.setText("ADB réseau : vérification…");
        final String ip = ip();
        Img.BG.execute(() -> {
            boolean open = false;
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress("127.0.0.1", 5555), 400);
                open = true;
            } catch (Exception ignored) {}
            final boolean o = open;
            Img.UI.post(() -> adb.setText(o
                    ? "ADB réseau OUVERT sur " + (ip == null ? "cette TV" : ip) + ":5555  ·  nettoyage automatique possible depuis un ordinateur (tools/ivlo.sh)"
                    : "ADB réseau fermé  ·  nettoyage manuel ci-dessous : choisissez une app puis « Désactiver » sur sa fiche (réversible avec « Activer »)"));
        });
    }

    private String ip() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            LinkProperties lp = n == null ? null : cm.getLinkProperties(n);
            if (lp != null) for (LinkAddress a : lp.getLinkAddresses()) if (a.getAddress() instanceof Inet4Address) return a.getAddress().getHostAddress();
        } catch (Exception ignored) {}
        return null;
    }

    private void list() {
        col.removeAllViews();
        section("Réglages utiles");
        row(Icon.TV, "Écran d'accueil par défaut  ·  choisir IVLO TV", () -> open(new Intent(Settings.ACTION_HOME_SETTINGS)));
        row(Icon.IMAGE, "Économiseur d'écran  ·  choisir IVLO Veille", () -> open(new Intent(Settings.ACTION_DREAM_SETTINGS)));
        row(Icon.GEAR, "Options pour les développeurs  ·  animations à 0,5x", () -> open(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)));
        List<Clean.Entry> l = Clean.load(this);
        boolean any = false;
        for (int pass = 0; pass < 3; pass++) {
            boolean header = false;
            for (Clean.Entry e : l) {
                boolean show = pass == 0 ? (e.enabled && e.safe) : pass == 1 ? (e.enabled && !e.safe) : !e.enabled;
                if (!show) continue;
                if (!header) {
                    section(pass == 0 ? "Sans risque à désactiver" : pass == 1 ? "À votre choix" : "Déjà désactivées  ·  choisir pour réactiver");
                    header = true;
                }
                any = true;
                row(pass == 2 ? Icon.PLUS : Icon.CLEAN, e.label + "  ·  " + e.why, () -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + e.pkg))));
            }
        }
        if (!any) section("Aucune app superflue connue sur cette TV");
        if (col.getChildCount() > 1) col.getChildAt(1).requestFocus();
    }

    private void open(Intent i) {
        if (!Apps.start(this, i)) Apps.toast(this, "Écran indisponible sur cette TV");
    }

    private void section(String s) {
        TextView t = Ui.text(this, s, 24, Ui.semi, Ui.MUT);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.leftMargin = Ui.px(16);
        l.topMargin = Ui.px(col.getChildCount() == 0 ? 0 : 26);
        l.bottomMargin = Ui.px(16);
        col.addView(t, l);
    }

    private void row(int icon, String text, Runnable run) {
        RoundButton b = new RoundButton(this, icon, text, 28, text);
        b.scaleOn = 1.012f;
        b.onClick = run;
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Ui.px(1500 + 28), Ui.px(72 + 28));
        l.topMargin = Ui.px(10 - 28);
        col.addView(b, l);
    }
}
