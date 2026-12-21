package com.ivlo.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.TimeZone;

/**
 * Météo légère : une requête par heure au plus (Open-Meteo, sans clé), résultat gardé en mémoire et sur disque.
 * Position : config.xml si renseignée, sinon la ville du fuseau horaire de la TV (ex. Africa/Dakar → Dakar).
 */
final class Weather {
    interface Listener { void onWeather(int temp, String label); }

    private static final long TTL = 3600000L;
    private static boolean busy;

    private Weather() {}

    /** Donne tout de suite la dernière valeur connue, puis rafraîchit si elle a plus d'une heure. */
    static void get(Context c, Listener l) {
        SharedPreferences p = Walls.prefs(c);
        long at = p.getLong("wx_at", 0);
        if (at > 0) l.onWeather(p.getInt("wx_t", 0), p.getString("wx_l", ""));
        if (System.currentTimeMillis() - at < TTL || busy) return;
        busy = true;
        final Context ac = c.getApplicationContext();
        Img.BG.execute(() -> {
            try {
                double[] ll = where(ac);
                if (ll == null) return;
                String u = "https://api.open-meteo.com/v1/forecast?latitude=" + ll[0] + "&longitude=" + ll[1]
                        + "&current=temperature_2m,weather_code&timezone=auto";
                JSONObject cur = new JSONObject(get(u)).getJSONObject("current");
                int t = (int) Math.round(cur.getDouble("temperature_2m"));
                String lb = label(cur.optInt("weather_code", 0));
                Walls.prefs(ac).edit().putLong("wx_at", System.currentTimeMillis()).putInt("wx_t", t).putString("wx_l", lb).apply();
                Img.UI.post(() -> l.onWeather(t, lb));
            } catch (Throwable ignored) {
            } finally {
                busy = false;
            }
        });
    }

    private static double[] where(Context c) throws Exception {
        String la = c.getString(R.string.weather_lat), lo = c.getString(R.string.weather_lon);
        if (!TextUtils.isEmpty(la) && !TextUtils.isEmpty(lo)) return new double[]{Double.parseDouble(la), Double.parseDouble(lo)};
        SharedPreferences p = Walls.prefs(c);
        String tz = TimeZone.getDefault().getID();
        if (tz.equals(p.getString("geo_tz", null))) {
            return new double[]{Double.longBitsToDouble(p.getLong("geo_la", 0)), Double.longBitsToDouble(p.getLong("geo_lo", 0))};
        }
        int i = tz.lastIndexOf('/');
        if (i < 0) return null;
        String city = tz.substring(i + 1).replace('_', ' ');
        JSONArray r = new JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=fr&name="
                + URLEncoder.encode(city, "UTF-8"))).optJSONArray("results");
        if (r == null || r.length() == 0) return null;
        double a = r.getJSONObject(0).getDouble("latitude"), b = r.getJSONObject(0).getDouble("longitude");
        p.edit().putString("geo_tz", tz).putLong("geo_la", Double.doubleToLongBits(a)).putLong("geo_lo", Double.doubleToLongBits(b)).apply();
        return new double[]{a, b};
    }

    private static String get(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(6000);
        con.setReadTimeout(8000);
        try (InputStream in = con.getInputStream()) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return bo.toString("UTF-8");
        } finally {
            con.disconnect();
        }
    }

    /** Codes météo WMO → libellé court. */
    static String label(int c) {
        if (c == 0) return "ciel dégagé";
        if (c <= 2) return "éclaircies";
        if (c == 3) return "nuageux";
        if (c <= 48) return "brouillard";
        if (c <= 57) return "bruine";
        if (c <= 67) return "pluie";
        if (c <= 77) return "neige";
        if (c <= 82) return "averses";
        if (c <= 86) return "averses de neige";
        return "orages";
    }
}
