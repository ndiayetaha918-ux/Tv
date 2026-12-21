package com.ivlo.tv;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.media.tv.TvContract;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Applications réellement installées (lanceur TV en priorité), et les raccourcis système. */
final class Apps {
    static final class App {
        String pkg, label;
        ComponentName cn;
        boolean leanback;
        private Drawable icon, banner;
        int color;

        Drawable icon(Context c) {
            if (icon == null) {
                PackageManager pm = c.getPackageManager();
                try {
                    ActivityInfo ai = pm.getActivityInfo(cn, 0);
                    icon = ai.loadIcon(pm);
                } catch (Exception e) {
                    try { icon = pm.getApplicationIcon(pkg); } catch (Exception ignored) {}
                }
            }
            return icon;
        }

        /** Bannière 16:9 du lanceur TV (null si l'app n'en a pas). */
        Drawable banner(Context c) {
            if (banner == null) {
                PackageManager pm = c.getPackageManager();
                try {
                    ActivityInfo ai = pm.getActivityInfo(cn, 0);
                    banner = ai.loadBanner(pm);
                    if (banner == null) banner = pm.getApplicationBanner(pkg);
                } catch (Exception ignored) {}
            }
            return banner;
        }

        int color(Context c) {
            if (color == 0) color = Ui.avgColor(banner(c) != null ? banner(c) : icon(c)) | 0xFF000000;
            return color;
        }
    }

    static final String STORE = "com.android.vending";

    private Apps() {}

    /** Liste des apps lançables : lanceur TV d'abord, puis apps « téléphone » qui n'ont pas d'entrée TV. */
    static List<App> load(Context c) {
        PackageManager pm = c.getPackageManager();
        Map<String, App> byPkg = new HashMap<>();
        List<App> out = new ArrayList<>();
        Set<String> hidden = new HashSet<>(split(c.getString(R.string.dock_hidden)));
        hidden.add(c.getPackageName());
        for (int pass = 0; pass < 2; pass++) {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(pass == 0 ? Intent.CATEGORY_LEANBACK_LAUNCHER : Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> l = pm.queryIntentActivities(i, 0);
            for (ResolveInfo r : l) {
                String p = r.activityInfo.packageName;
                if (hidden.contains(p) || byPkg.containsKey(p)) continue;
                if (!r.activityInfo.enabled || !r.activityInfo.applicationInfo.enabled) continue;
                App a = new App();
                a.pkg = p;
                a.cn = new ComponentName(p, r.activityInfo.name);
                a.leanback = pass == 0;
                CharSequence lb = r.loadLabel(pm);
                a.label = lb == null ? p : lb.toString();
                byPkg.put(p, a);
                out.add(a);
            }
        }
        out.sort((x, y) -> x.label.toLowerCase(Locale.FRENCH).compareTo(y.label.toLowerCase(Locale.FRENCH)));
        return out;
    }

    /** Ordre du dock : apps de config.xml, puis usage récent, puis alphabétique. */
    static List<App> dockOrder(Context c, List<App> all, List<String> recentPkgs) {
        List<App> out = new ArrayList<>();
        Map<String, App> m = new HashMap<>();
        for (App a : all) m.put(a.pkg, a);
        for (String p : split(c.getString(R.string.dock_first))) add(out, m.get(p));
        for (String p : recentPkgs) add(out, m.get(p));
        for (App a : all) if (a.leanback) add(out, a);
        for (App a : all) add(out, a);
        return out;
    }

    private static void add(List<App> out, App a) { if (a != null && !out.contains(a)) out.add(a); }

    static List<String> split(String s) {
        List<String> l = new ArrayList<>();
        if (s == null) return l;
        for (String t : s.split(",")) { t = t.trim(); if (!t.isEmpty()) l.add(t); }
        return l;
    }

    static boolean launch(Context c, App a) {
        Intent i = new Intent(Intent.ACTION_MAIN)
                .addCategory(a.leanback ? Intent.CATEGORY_LEANBACK_LAUNCHER : Intent.CATEGORY_LAUNCHER)
                .setComponent(a.cn)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (start(c, i)) { Recents.record(c, a.pkg); return true; }
        return false;
    }

    static boolean launchPkg(Context c, String pkg) {
        PackageManager pm = c.getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        if (i == null) return false;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (start(c, i)) { Recents.record(c, pkg); return true; }
        return false;
    }

    static boolean start(Context c, Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    static void openStore(Context c) {
        if (launchPkg(c, STORE)) return;
        if (start(c, new Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=")))) return;
        toast(c, "Aucune boutique d'applications trouvée");
    }

    static void openSettings(Context c) {
        if (!start(c, new Intent(Settings.ACTION_SETTINGS))) toast(c, "Paramètres indisponibles");
    }

    static void openWifi(Context c) {
        if (start(c, new Intent(Settings.ACTION_WIFI_SETTINGS))) return;
        openSettings(c);
    }

    /** Apps de télévision connues des TV Android (Live Channels Google, AOSP, interfaces HiSilicon). */
    private static final List<String> TV_APPS = Arrays.asList(
            "com.google.android.tv", "com.android.tv", "com.droidlogic.tvsource", "com.hisilicon.tvui",
            "com.hisilicon.android.tvui", "com.hisilicon.dtv", "com.mediatek.wwtv.tvcenter", "com.tcl.tv", "com.android.tv.dtv");

    /** « Chaînes TV » : ouvre la télévision du téléviseur (dernière chaîne regardée). */
    static void openLiveTv(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent v = new Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI);
        ResolveInfo r = pm.resolveActivity(v, 0);
        if (r != null && r.activityInfo != null && !"android".equals(r.activityInfo.packageName)
                && start(c, v)) return;
        Intent v2 = new Intent(Intent.ACTION_VIEW).setType(TvContract.Channels.CONTENT_TYPE);
        if (pm.resolveActivity(v2, 0) != null && start(c, v2)) return;
        for (String p : TV_APPS) if (launchPkg(c, p)) return;
        // dernier recours : une app dont le paquet évoque le tuner TV
        for (ResolveInfo ri : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0)) {
            String p = ri.activityInfo.packageName.toLowerCase(Locale.ROOT);
            if (p.contains("livetv") || p.contains("tvplayer") || p.contains("dtv") || p.endsWith(".tvui")) {
                if (launchPkg(c, ri.activityInfo.packageName)) return;
            }
        }
        toast(c, "Aucune application de chaînes TV trouvée");
    }

    static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_SHORT).show(); }
}
