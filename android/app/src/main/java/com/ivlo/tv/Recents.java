package com.ivlo.tv;

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.media.tv.TvContract;
import android.net.Uri;
import android.os.Process;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * « Reprendre » : ce qui a été regardé ou ouvert en dernier, toutes apps confondues,
 * une seule entrée par app, de la plus récente à la plus ancienne. Pas d'heure affichée.
 *
 * Trois sources, fusionnées par app :
 *  1. « À suivre » d'Android TV (programmes publiés par YouTube, Netflix…) si la TV laisse le lanceur les lire ;
 *  2. statistiques d'usage d'Android (accès accordé par ADB ou dans les réglages) ;
 *  3. historique interne du lanceur (toujours disponible).
 */
final class Recents {
    static final class Item {
        String pkg, title, sub, poster, intent;
        long time;
        Apps.App app;

        boolean isProgram() { return poster != null || intent != null; }

        String key() { return pkg + "|" + title + "|" + poster; }
    }

    private Recents() {}

    static void record(Context c, String pkg) {
        SharedPreferences p = Walls.prefs(c);
        String h = p.getString("hist", "");
        StringBuilder sb = new StringBuilder(pkg).append(':').append(System.currentTimeMillis());
        int n = 1;
        for (String e : h.split(",")) {
            if (e.isEmpty() || e.startsWith(pkg + ":")) continue;
            if (n++ >= 30) break;
            sb.append(',').append(e);
        }
        p.edit().putString("hist", sb.toString()).apply();
    }

    static boolean hasUsageAccess(Context c) {
        try {
            AppOpsManager ao = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            int m = ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
            return m == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Calcul complet (à appeler hors du fil principal). */
    static List<Item> load(Context c, List<Apps.App> apps, int max) {
        Map<String, Apps.App> byPkg = new HashMap<>();
        for (Apps.App a : apps) byPkg.put(a.pkg, a);
        Map<String, Item> best = new HashMap<>();

        // 3. historique interne
        for (String e : Walls.prefs(c).getString("hist", "").split(",")) {
            int i = e.lastIndexOf(':');
            if (i <= 0) continue;
            try { offer(best, byPkg, app(e.substring(0, i), Long.parseLong(e.substring(i + 1)))); } catch (NumberFormatException ignored) {}
        }

        // 2. statistiques d'usage
        if (hasUsageAccess(c)) {
            try {
                UsageStatsManager um = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
                long now = System.currentTimeMillis();
                List<UsageStats> l = um.queryUsageStats(UsageStatsManager.INTERVAL_BEST, now - 21L * 86400000L, now);
                if (l != null) for (UsageStats s : l) {
                    if (s.getTotalTimeInForeground() < 4000) continue;
                    offer(best, byPkg, app(s.getPackageName(), s.getLastTimeUsed()));
                }
            } catch (Throwable ignored) {}
        }

        // 1. « À suivre » (programmes précis : épisode, film…)
        try (Cursor cu = c.getContentResolver().query(TvContract.WatchNextPrograms.CONTENT_URI, null, null, null, null)) {
            if (cu != null) {
                int cP = cu.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_PACKAGE_NAME);
                int cT = cu.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_TITLE);
                int cE = cu.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_EPISODE_TITLE);
                int cA = cu.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI);
                int cTh = cu.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_THUMBNAIL_URI);
                int cI = cu.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_INTENT_URI);
                int cL = cu.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS);
                int cB = cu.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_BROWSABLE);
                while (cu.moveToNext()) {
                    if (cB >= 0 && cu.getInt(cB) == 0) continue;
                    Item it = new Item();
                    it.pkg = cP >= 0 ? cu.getString(cP) : null;
                    if (it.pkg == null) continue;
                    it.title = cT >= 0 ? cu.getString(cT) : null;
                    if (TextUtils.isEmpty(it.title)) continue;
                    it.sub = cE >= 0 ? cu.getString(cE) : null;
                    String th = cTh >= 0 ? cu.getString(cTh) : null, po = cA >= 0 ? cu.getString(cA) : null;
                    it.poster = !TextUtils.isEmpty(th) ? th : po;
                    it.intent = cI >= 0 ? cu.getString(cI) : null;
                    it.time = cL >= 0 ? cu.getLong(cL) : 0;
                    // un programme précis remplace l'entrée « app » s'il est au moins aussi récent qu'elle - 6 h
                    Item cur = best.get(it.pkg);
                    if (cur != null && !cur.isProgram() && it.time >= cur.time - 6 * 3600000L) it.time = Math.max(it.time, cur.time);
                    offer(best, byPkg, it);
                }
            }
        } catch (Throwable ignored) {
            // la TV ne partage pas « À suivre » avec un lanceur tiers : les sources 2 et 3 suffisent
        }

        List<Item> out = new ArrayList<>(best.values());
        out.sort((a, b) -> Long.compare(b.time, a.time));
        if (out.size() > max) out = new ArrayList<>(out.subList(0, max));
        return out;
    }

    private static Item app(String pkg, long t) {
        Item i = new Item();
        i.pkg = pkg;
        i.time = t;
        return i;
    }

    private static void offer(Map<String, Item> best, Map<String, Apps.App> byPkg, Item it) {
        Apps.App a = byPkg.get(it.pkg);
        if (a == null || it.time <= 0) return;
        it.app = a;
        if (it.title == null) it.title = a.label;
        Item cur = best.get(it.pkg);
        if (cur == null || (it.isProgram() && !cur.isProgram() && it.time >= cur.time) || (it.isProgram() == cur.isProgram() && it.time > cur.time)) {
            best.put(it.pkg, it);
        } else if (cur.time < it.time) {
            cur.time = it.time;
        }
    }

    static void open(Context c, Item it) {
        if (it.intent != null) {
            try {
                Intent i = Intent.parseUri(it.intent, Intent.URI_INTENT_SCHEME);
                if (Apps.start(c, i)) { record(c, it.pkg); return; }
            } catch (Exception ignored) {}
        }
        if (it.app != null && Apps.launch(c, it.app)) return;
        Apps.launchPkg(c, it.pkg);
    }

    static Uri posterUri(Item it) { return it.poster == null ? null : Uri.parse(it.poster); }
}
