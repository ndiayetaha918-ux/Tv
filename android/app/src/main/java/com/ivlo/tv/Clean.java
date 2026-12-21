package com.ivlo.tv;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Liste de nettoyage (res/raw/clean_list.txt) filtrée par les règles de protection. */
final class Clean {
    static final class Entry {
        String pkg, label, why;
        boolean safe, enabled;
    }

    /** Jamais désactivés, quoi que dise la liste. */
    private static final String[] EXACT = {
            "android", "com.android.systemui", "com.android.shell", "com.android.phone", "com.android.settings",
            "com.android.tv.settings", "com.android.vending", "com.google.android.gms", "com.google.android.gsf",
            "com.android.permissioncontroller", "com.google.android.permissioncontroller",
            "com.android.packageinstaller", "com.google.android.packageinstaller",
            "com.android.ext.services", "com.google.android.ext.services", "com.android.ext.shared", "com.google.android.ext.shared",
            "com.android.modulemetadata", "com.google.android.modulemetadata", "com.android.documentsui", "com.google.android.documentsui",
            "com.android.statementservice", "com.google.android.tungsten.setupwraith", "com.google.android.apps.tv.launcherx.coreservices",
            "com.ivlo.tv"};
    private static final String[] PREFIX = {"com.google.android.overlay.modules", "com.android.inputmethod", "com.hisilicon", "com.hisi"};
    private static final String[] PROVIDER_OK = {"com.android.providers.calendar", "com.android.providers.contacts",
            "com.android.providers.userdictionary", "com.android.providers.blockednumber"};
    private static final String[] WORDS = {"tvinput", "hdmi", "tuner", "remote", "bluetooth", "keyboard", ".ime", "inputmethod",
            "middleware", "factory", ".fac", "tvserver", "tvservice", "cec", "dtv", "atv", "livetv", "tv.settings", "setupwizard", "setupwraith"};

    private Clean() {}

    static boolean isProtected(String p) {
        String l = p.toLowerCase(Locale.ROOT);
        for (String e : EXACT) if (l.equals(e)) return true;
        for (String e : PREFIX) if (l.startsWith(e)) return true;
        if (l.startsWith("com.android.providers.")) {
            for (String ok : PROVIDER_OK) if (l.equals(ok)) return false;
            return true;
        }
        for (String w : WORDS) if (l.contains(w)) return true;
        return false;
    }

    static List<Entry> load(Context c) {
        List<Entry> out = new ArrayList<>();
        PackageManager pm = c.getPackageManager();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getResources().openRawResource(R.raw.clean_list), "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] f = line.split("\\|", 3);
                if (f.length < 3 || isProtected(f[0])) continue;
                ApplicationInfo ai;
                try {
                    ai = pm.getApplicationInfo(f[0], PackageManager.MATCH_DISABLED_COMPONENTS | PackageManager.MATCH_DISABLED_UNTIL_USED_COMPONENTS);
                } catch (PackageManager.NameNotFoundException e) {
                    continue;
                }
                Entry e = new Entry();
                e.pkg = f[0];
                e.safe = "sur".equals(f[1]);
                e.why = f[2];
                e.enabled = ai.enabled;
                CharSequence lb = ai.loadLabel(pm);
                e.label = lb == null ? f[0] : lb.toString();
                out.add(e);
            }
        } catch (Exception ignored) {}
        return out;
    }
}
