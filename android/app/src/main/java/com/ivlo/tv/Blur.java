package com.ivlo.tv;

import android.graphics.Bitmap;

/** Flou par boîtes (3 passes ≈ gaussien) sur un petit bitmap. Calculé une seule fois par image, jamais en direct. */
final class Blur {
    private Blur() {}

    static Bitmap blur(Bitmap src, int w, int h, int radius) {
        Bitmap b = Bitmap.createScaledBitmap(src, w, h, true);
        if (b == src) b = src.copy(Bitmap.Config.ARGB_8888, true);
        if (radius < 1) return b;
        int[] px = new int[w * h], tmp = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < 3; i++) {
            pass(px, tmp, w, h, radius);
            pass(tmp, px, h, w, radius);
        }
        if (!b.isMutable()) b = b.copy(Bitmap.Config.ARGB_8888, true);
        b.setPixels(px, 0, w, 0, 0, w, h);
        return b;
    }

    /** Passe horizontale de in vers out, transposée (out est lu en colonnes à la passe suivante). */
    private static void pass(int[] in, int[] out, int w, int h, int r) {
        int div = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w, a = 0, rr = 0, g = 0, bb = 0;
            for (int i = -r; i <= r; i++) {
                int p = in[row + clamp(i, w)];
                a += p >>> 24; rr += (p >> 16) & 255; g += (p >> 8) & 255; bb += p & 255;
            }
            for (int x = 0; x < w; x++) {
                out[x * h + y] = ((a / div) << 24) | ((rr / div) << 16) | ((g / div) << 8) | (bb / div);
                int p1 = in[row + clamp(x + r + 1, w)], p0 = in[row + clamp(x - r, w)];
                a += (p1 >>> 24) - (p0 >>> 24);
                rr += ((p1 >> 16) & 255) - ((p0 >> 16) & 255);
                g += ((p1 >> 8) & 255) - ((p0 >> 8) & 255);
                bb += (p1 & 255) - (p0 & 255);
            }
        }
    }

    private static int clamp(int i, int n) { return i < 0 ? 0 : (i >= n ? n - 1 : i); }
}
