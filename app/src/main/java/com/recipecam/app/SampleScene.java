package com.recipecam.app;

/** Procedural test scene for the film preview card. */
public final class SampleScene {
    private SampleScene() {}

    private static int rgb(float r, float g, float b) {
        int ir = (int) (Look.clamp(r, 0, 1) * 255 + .5f), ig = (int) (Look.clamp(g, 0, 1) * 255 + .5f), ib = (int) (Look.clamp(b, 0, 1) * 255 + .5f);
        return 0xFF000000 | (ir << 16) | (ig << 8) | ib;
    }

    public static int[] render(int w, int h) {
        int[] px = new int[w * h];
        float hor = 0.58f;
        for (int y = 0; y < h; y++) {
            float fy = y / (float) h;
            for (int x = 0; x < w; x++) {
                float fx = x / (float) w;
                float r, g, b;
                if (fy < hor) {
                    float t = fy / hor;
                    r = 0.30f + 0.62f * t * t; g = 0.52f + 0.28f * t; b = 0.86f - 0.38f * t;
                    float dx = fx - 0.72f, dy = fy - 0.42f;
                    float glow = (float) Math.exp(-(dx * dx * 6f + dy * dy * 14f));
                    r += glow * 0.55f; g += glow * 0.42f; b += glow * 0.10f;
                    // trees
                    float treeTop = 0.30f + 0.10f * (float) Math.sin(fx * 23f) + 0.05f * (float) Math.sin(fx * 61f);
                    if (fy > treeTop) {
                        float k = 0.5f + 0.5f * (float) Math.sin(fx * 90f + fy * 40f);
                        r = 0.14f + 0.12f * k + glow * 0.2f; g = 0.30f + 0.18f * k + glow * 0.15f; b = 0.10f + 0.05f * k;
                    }
                } else {
                    float t = (fy - hor) / (1 - hor);
                    r = 0.62f - 0.18f * t; g = 0.55f - 0.18f * t; b = 0.34f - 0.12f * t;
                    float n = 0.03f * (float) Math.sin(fx * 140f) * (float) Math.sin(fy * 90f);
                    r += n; g += n; b += n;
                }
                // red car body
                if (fx > 0.14f && fx < 0.46f && fy > 0.60f && fy < 0.80f) {
                    r = 0.70f; g = 0.12f; b = 0.10f;
                    if (fy < 0.67f) { r = 0.55f; g = 0.10f; b = 0.09f; }
                    if (fx > 0.20f && fx < 0.40f && fy > 0.63f && fy < 0.69f) { r = 0.20f; g = 0.32f; b = 0.45f; }
                }
                // skin circle
                float sx = fx - 0.58f, sy = (fy - 0.70f) * 1.2f;
                if (sx * sx + sy * sy < 0.012f) { r = 0.86f; g = 0.62f; b = 0.50f; }
                // blue + purple tiles
                if (fx > 0.84f && fx < 0.92f && fy > 0.62f && fy < 0.74f) { r = 0.10f; g = 0.22f; b = 0.75f; }
                if (fx > 0.92f && fx < 0.98f && fy > 0.62f && fy < 0.74f) { r = 0.55f; g = 0.15f; b = 0.60f; }
                // bottom patch strip
                if (fy > 0.90f) {
                    int cell = (int) (fx * 10f);
                    float[][] cols = {{1,0,0},{1,1,0},{0,1,0},{0,1,1},{0,0,1},{1,0,1},{0.2f,0.2f,0.2f},{0.45f,0.45f,0.45f},{0.7f,0.7f,0.7f},{1,1,1}};
                    float[] c = cols[Math.min(9, cell)];
                    r = c[0]; g = c[1]; b = c[2];
                }
                px[y * w + x] = rgb(r, g, b);
            }
        }
        return px;
    }
}
