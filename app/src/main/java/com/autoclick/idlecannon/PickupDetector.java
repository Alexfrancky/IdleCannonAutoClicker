package com.autoclick.idlecannon;

import java.util.ArrayList;
import java.util.List;

/**
 * Détecte les "pickups" (power-ups et bonus) d'Idle Cannon dans une capture d'écran.
 *
 * Les pickups sont des losanges (carrés tournés à 45°) de couleur unie avec une icône blanche :
 *   - Money up   : jaune/or
 *   - Speed up   : gris-bleu clair
 *   - Attack up  : violet
 *   - Stop time  : bleu vif
 *   - Fiole      : vert
 *   - Diamant    : rose
 *
 * Classe 100 % Java (aucune dépendance Android) pour pouvoir être testée sur PC.
 * Toutes les positions sont renvoyées en fractions (0..1) de la largeur / hauteur de l'image.
 */
public final class PickupDetector {

    public static final class Target {
        public final String key;
        public final String label;
        public final int r, g, b;
        public final int tol;

        Target(String key, String label, int r, int g, int b, int tol) {
            this.key = key;
            this.label = label;
            this.r = r;
            this.g = g;
            this.b = b;
            this.tol = tol;
        }
    }

    public static final class Hit {
        public final Target target;
        /** Centre du pickup, en fraction de la largeur (0..1). */
        public final float x;
        /** Centre du pickup, en fraction de la hauteur (0..1). */
        public final float y;

        Hit(Target target, float x, float y) {
            this.target = target;
            this.x = x;
            this.y = y;
        }
    }

    /** Couleurs mesurées sur les captures (720x1600). */
    public static final Target[] TARGETS = new Target[] {
            new Target("gold", "Money up (pièces)", 242, 177, 47, 38),
            new Target("speed", "Speed up", 179, 195, 229, 26),
            new Target("attack", "Attack up", 116, 51, 231, 38),
            new Target("stop", "Stop time", 47, 93, 230, 20),
            new Target("flask", "Fiole", 43, 218, 151, 38),
            new Target("gem", "Diamant", 239, 50, 118, 38),
    };

    // Toutes les coordonnées ci-dessous sont en "pixels de référence" d'une capture 720 px de large
    // (les captures fournies sont en 720x1600) ; elles sont mises à l'échelle avec la largeur réelle.
    // Zone de jeu : x 40..680, y 165..745 (le bas, avec les icônes de power-ups déjà pris, est exclu).
    private static final float ROI_X0 = 40f, ROI_X1 = 680f, ROI_Y0 = 165f, ROI_Y1 = 745f;

    // Éléments fixes à ignorer {x0, y0, x1, y1} : boutons vitesse/trophée/cubes en haut à droite,
    // dés en bas à droite, icônes de power-ups actifs en bas à gauche.
    private static final float[][] EXCLUDE = new float[][] {
            {615f, 150f, 720f, 415f},
            {590f, 670f, 680f, 765f},
            {0f, 730f, 330f, 840f},
    };

    // Taille d'un losange : ~80 px sur 720 de large.
    private static final float MIN_SIZE = 0.065f; // fraction de la largeur
    private static final float MAX_SIZE = 0.17f;
    private static final float MIN_FILL = 0.26f;  // un losange rempli à ~45 % de sa boîte
    private static final float MAX_FILL = 0.62f;  // un carré (brique, dé) dépasse ~0.7
    private static final float MAX_CORNER = 0.06f; // part de pixels dans les coins de la boîte

    private PickupDetector() {
    }

    public static List<Hit> detect(int[] argb, int w, int h, boolean[] enabled) {
        List<Hit> hits = new ArrayList<>();
        float sc = w / 720f;
        int x0 = Math.round(ROI_X0 * sc), x1 = Math.round(ROI_X1 * sc);
        int y0 = Math.round(ROI_Y0 * sc), y1 = Math.min(h, Math.round(ROI_Y1 * sc));
        int rw = x1 - x0, rh = y1 - y0;
        if (rw <= 0 || rh <= 0) {
            return hits;
        }
        int minSize = Math.max(4, Math.round(MIN_SIZE * w));
        int maxSize = Math.round(MAX_SIZE * w);

        boolean[] mask = new boolean[rw * rh];
        boolean[] seen = new boolean[rw * rh];
        int[] stack = new int[rw * rh];
        int[] comp = new int[rw * rh];

        for (int t = 0; t < TARGETS.length; t++) {
            if (enabled != null && !enabled[t]) {
                continue;
            }
            Target tg = TARGETS[t];
            int tol2 = tg.tol * tg.tol;
            for (int y = 0; y < rh; y++) {
                for (int x = 0; x < rw; x++) {
                    int p = argb[(y + y0) * w + (x + x0)];
                    int dr = ((p >> 16) & 0xFF) - tg.r;
                    int dg = ((p >> 8) & 0xFF) - tg.g;
                    int db = (p & 0xFF) - tg.b;
                    boolean m = dr * dr + dg * dg + db * db <= tol2;
                    if (m && isExcluded((x + x0) / sc, (y + y0) / sc)) {
                        m = false;
                    }
                    mask[y * rw + x] = m;
                    seen[y * rw + x] = false;
                }
            }
            for (int start = 0; start < mask.length; start++) {
                if (!mask[start] || seen[start]) {
                    continue;
                }
                int sp = 0;
                stack[sp++] = start;
                seen[start] = true;
                int area = 0, minX = rw, maxX = 0, minY = rh, maxY = 0;
                while (sp > 0) {
                    int cur = stack[--sp];
                    int cx = cur % rw, cy = cur / rw;
                    comp[area] = cur;
                    area++;
                    if (cx < minX) minX = cx;
                    if (cx > maxX) maxX = cx;
                    if (cy < minY) minY = cy;
                    if (cy > maxY) maxY = cy;
                    for (int d = 0; d < 4; d++) {
                        int nx = cx + (d == 0 ? 1 : d == 1 ? -1 : 0);
                        int ny = cy + (d == 2 ? 1 : d == 3 ? -1 : 0);
                        if (nx < 0 || ny < 0 || nx >= rw || ny >= rh) continue;
                        int ni = ny * rw + nx;
                        if (mask[ni] && !seen[ni]) {
                            seen[ni] = true;
                            stack[sp++] = ni;
                        }
                    }
                }
                int bw = maxX - minX + 1, bh = maxY - minY + 1;
                if (bw < minSize || bh < minSize || bw > maxSize || bh > maxSize) continue;
                float aspect = bw / (float) bh;
                if (aspect < 0.7f || aspect > 1.45f) continue;
                float fill = area / (float) (bw * bh);
                if (fill < MIN_FILL || fill > MAX_FILL) continue;
                // Un losange laisse les coins de sa boîte vides ; une brique (carré) les remplit.
                float midX = (minX + maxX) / 2f, midY = (minY + maxY) / 2f;
                int corner = 0;
                for (int i = 0; i < area; i++) {
                    float u = Math.abs(comp[i] % rw - midX) / (bw / 2f);
                    float v = Math.abs(comp[i] / rw - midY) / (bh / 2f);
                    if (u >= 0.6f && v >= 0.6f) corner++;
                }
                if (corner > MAX_CORNER * area) continue;
                float cxn = (x0 + (minX + maxX) / 2f + 0.5f) / w;
                float cyn = (y0 + (minY + maxY) / 2f + 0.5f) / h;
                hits.add(new Hit(tg, cxn, cyn));
            }
        }
        return hits;
    }

    /** Réduit l'image par moyenne de blocs k x k (plus fiable qu'un redimensionnement bilinéaire). */
    public static int[] downscale(int[] src, int w, int h, int k) {
        int nw = w / k, nh = h / k;
        int[] out = new int[nw * nh];
        int n = k * k;
        for (int y = 0; y < nh; y++) {
            for (int x = 0; x < nw; x++) {
                int r = 0, g = 0, b = 0;
                for (int dy = 0; dy < k; dy++) {
                    int row = (y * k + dy) * w + x * k;
                    for (int dx = 0; dx < k; dx++) {
                        int p = src[row + dx];
                        r += (p >> 16) & 0xFF;
                        g += (p >> 8) & 0xFF;
                        b += p & 0xFF;
                    }
                }
                out[y * nw + x] = 0xFF000000 | ((r / n) << 16) | ((g / n) << 8) | (b / n);
            }
        }
        return out;
    }

    private static boolean isExcluded(float fx, float fy) {
        for (float[] e : EXCLUDE) {
            if (fx >= e[0] && fx <= e[2] && fy >= e[1] && fy <= e[3]) {
                return true;
            }
        }
        return false;
    }
}
