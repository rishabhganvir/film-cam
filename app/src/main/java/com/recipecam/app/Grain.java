package com.recipecam.app;

/** Film grain. Position-hashed so it works on strips of an image. */
public final class Grain {
    private Grain() {}

    private static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= (h >>> 16);
        return (h & 0xFFFF) / 32767.5f - 1f;
    }

    private static float noise(float x, float y, float cell, int seed) {
        float gx = x / cell, gy = y / cell;
        int ix = (int) Math.floor(gx), iy = (int) Math.floor(gy);
        float fx = gx - ix, fy = gy - iy;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy);
        float a = hash(ix, iy, seed), b = hash(ix + 1, iy, seed);
        float c = hash(ix, iy + 1, seed), d = hash(ix + 1, iy + 1, seed);
        float top = a + (b - a) * fx, bot = c + (d - c) * fx;
        return top + (bot - top) * fy;
    }

    /** px holds rows [y0, y0+rows) of an image w wide. amp in 0..1 (e.g. 0.03). */
    public static void apply(int[] px, int w, int y0, int rows, float amp, float cell, int seed) {
        if (amp <= 0f) return;
        for (int yy = 0; yy < rows; yy++) {
            int y = y0 + yy;
            int base = yy * w;
            for (int x = 0; x < w; x++) {
                int p = px[base + x];
                int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
                float l = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f;
                float wgt = 0.45f + 1.1f * 4f * l * (1f - l);
                float nz = noise(x, y, cell, seed) * 0.8f + hash(x, y, seed + 7) * 0.45f;
                float add = nz * amp * wgt * 255f;
                int nr = (int) (r + add), ng = (int) (g + add), nb = (int) (b + add);
                if (nr < 0) nr = 0; else if (nr > 255) nr = 255;
                if (ng < 0) ng = 0; else if (ng > 255) ng = 255;
                if (nb < 0) nb = 0; else if (nb > 255) nb = 255;
                px[base + x] = (p & 0xFF000000) | (nr << 16) | (ng << 8) | nb;
            }
        }
    }
}
