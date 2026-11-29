package com.recipecam.app;

/** 3D color LUT. data[((b*n+g)*n+r)*3 + ch], values 0..1. Same order as .cube files. */
public final class Lut {
    public final int n;
    public final float[] data;

    public Lut(int n, float[] data) { this.n = n; this.data = data; }

    private static Recipe cachedKey;
    private static Lut cachedVal;

    public static synchronized Lut forRecipe(Recipe r) {
        if (r.customLut != null) return r.customLut;
        if (r == cachedKey && cachedVal != null) return cachedVal;
        Lut l = build(r, 33);
        cachedKey = r; cachedVal = l;
        return l;
    }

    public static Lut build(Recipe r, int n) {
        Look look = new Look(r);
        float[] d = new float[n * n * n * 3];
        float[] c = new float[3];
        float inv = 1f / (n - 1);
        int i = 0;
        for (int b = 0; b < n; b++)
            for (int g = 0; g < n; g++)
                for (int rr = 0; rr < n; rr++) {
                    c[0] = rr * inv; c[1] = g * inv; c[2] = b * inv;
                    look.apply(c);
                    d[i++] = c[0]; d[i++] = c[1]; d[i++] = c[2];
                }
        return new Lut(n, d);
    }

    /**
     * Media3's GL effects operate in linear BT.709 for SDR. RecipeCam's
     * photo renderer LUT is authored in gamma-encoded sRGB, so convert both
     * sides of the transform to keep live preview/video visually aligned
     * with the saved JPEG pipeline.
     */
    public int[][][] toLinearCube() {
        int[][][] cube = new int[n][n][n];
        for (int b = 0; b < n; b++) {
            for (int g = 0; g < n; g++) {
                for (int r = 0; r < n; r++) {
                    float lr = r / (float) (n - 1);
                    float lg = g / (float) (n - 1);
                    float lb = b / (float) (n - 1);
                    float[] out = sample(linearToSrgb(lr), linearToSrgb(lg), linearToSrgb(lb));
                    int or = Math.round(clamp01(srgbToLinear(out[0])) * 255f);
                    int og = Math.round(clamp01(srgbToLinear(out[1])) * 255f);
                    int ob = Math.round(clamp01(srgbToLinear(out[2])) * 255f);
                    cube[r][g][b] = 0xFF000000 | (or << 16) | (og << 8) | ob;
                }
            }
        }
        return cube;
    }

    private static float linearToSrgb(float v) {
        return v <= 0.0031308f ? 12.92f * v
                : 1.055f * (float) Math.pow(v, 1.0 / 2.4) - 0.055f;
    }

    private static float srgbToLinear(float v) {
        return v <= 0.04045f ? v / 12.92f
                : (float) Math.pow((v + 0.055f) / 1.055f, 2.4);
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    /** Parse an Adobe/Resolve .cube 3D LUT. */
    public static Lut fromCube(String text) {
        int n = 0;
        float[] dmin = {0, 0, 0}, dmax = {1, 1, 1};
        float[] d = null;
        int idx = 0;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.charAt(0) == '#') continue;
            String[] p = line.split("\\s+");
            char ch = line.charAt(0);
            if (Character.isLetter(ch)) {
                if (p[0].equals("LUT_3D_SIZE")) {
                    n = Integer.parseInt(p[1]);
                    if (n < 2 || n > 129) throw new IllegalArgumentException("bad size");
                    d = new float[n * n * n * 3];
                } else if (p[0].equals("LUT_1D_SIZE")) {
                    throw new IllegalArgumentException("1D LUT not supported");
                } else if (p[0].equals("DOMAIN_MIN") && p.length >= 4) {
                    for (int k = 0; k < 3; k++) dmin[k] = Float.parseFloat(p[k + 1]);
                } else if (p[0].equals("DOMAIN_MAX") && p.length >= 4) {
                    for (int k = 0; k < 3; k++) dmax[k] = Float.parseFloat(p[k + 1]);
                }
            } else {
                if (d == null || p.length < 3) throw new IllegalArgumentException("bad cube");
                if (idx + 3 > d.length) throw new IllegalArgumentException("too much data");
                for (int k = 0; k < 3; k++) {
                    float v = Float.parseFloat(p[k]);
                    d[idx++] = Look.clamp((v - dmin[k]) / (dmax[k] - dmin[k]), 0f, 1f);
                }
            }
        }
        if (d == null || idx != d.length) throw new IllegalArgumentException("incomplete cube");
        return new Lut(n, d);
    }

    /** Apply to ARGB pixels [start,end). Alpha kept. */
    public void apply(int[] px, int start, int end) {
        final int n = this.n;
        final float sc = n - 1;
        final float[] d = this.data;
        final int sR = 3, sG = n * 3, sB = n * n * 3;
        for (int i = start; i < end; i++) {
            int p = px[i];
            float r = ((p >> 16) & 255) * (sc / 255f);
            float g = ((p >> 8) & 255) * (sc / 255f);
            float b = (p & 255) * (sc / 255f);
            int r0 = (int) r, g0 = (int) g, b0 = (int) b;
            if (r0 >= n - 1) r0 = n - 2;
            if (g0 >= n - 1) g0 = n - 2;
            if (b0 >= n - 1) b0 = n - 2;
            float fr = r - r0, fg = g - g0, fb = b - b0;
            int o = b0 * sB + g0 * sG + r0 * sR;
            float c000r = d[o], c000g = d[o + 1], c000b = d[o + 2];
            int o1 = o + sR;
            int o2 = o + sG;
            int o3 = o2 + sR;
            int o4 = o + sB;
            int o5 = o4 + sR;
            int o6 = o4 + sG;
            int o7 = o6 + sR;
            float w000 = (1 - fr) * (1 - fg) * (1 - fb), w100 = fr * (1 - fg) * (1 - fb);
            float w010 = (1 - fr) * fg * (1 - fb), w110 = fr * fg * (1 - fb);
            float w001 = (1 - fr) * (1 - fg) * fb, w101 = fr * (1 - fg) * fb;
            float w011 = (1 - fr) * fg * fb, w111 = fr * fg * fb;
            float or = d[o] * w000 + d[o1] * w100 + d[o2] * w010 + d[o3] * w110
                     + d[o4] * w001 + d[o5] * w101 + d[o6] * w011 + d[o7] * w111;
            float og = d[o + 1] * w000 + d[o1 + 1] * w100 + d[o2 + 1] * w010 + d[o3 + 1] * w110
                     + d[o4 + 1] * w001 + d[o5 + 1] * w101 + d[o6 + 1] * w011 + d[o7 + 1] * w111;
            float ob = d[o + 2] * w000 + d[o1 + 2] * w100 + d[o2 + 2] * w010 + d[o3 + 2] * w110
                     + d[o4 + 2] * w001 + d[o5 + 2] * w101 + d[o6 + 2] * w011 + d[o7 + 2] * w111;
            int ir = (int) (or * 255f + 0.5f), ig = (int) (og * 255f + 0.5f), ib = (int) (ob * 255f + 0.5f);
            if (ir < 0) ir = 0; else if (ir > 255) ir = 255;
            if (ig < 0) ig = 0; else if (ig > 255) ig = 255;
            if (ib < 0) ib = 0; else if (ib > 255) ib = 255;
            px[i] = (p & 0xFF000000) | (ir << 16) | (ig << 8) | ib;
        }
    }

    /** cube[r][g][b] = ARGB, for Media3 SingleColorLut. */
    public int[][][] toCube() {
        int[][][] cube = new int[n][n][n];
        for (int b = 0; b < n; b++)
            for (int g = 0; g < n; g++)
                for (int r = 0; r < n; r++) {
                    int o = ((b * n + g) * n + r) * 3;
                    int ir = Math.round(Look.clamp(data[o], 0, 1) * 255f);
                    int ig = Math.round(Look.clamp(data[o + 1], 0, 1) * 255f);
                    int ib = Math.round(Look.clamp(data[o + 2], 0, 1) * 255f);
                    cube[r][g][b] = 0xFF000000 | (ir << 16) | (ig << 8) | ib;
                }
        return cube;
    }

    /**
     * Least-squares fit of the LUT to a 4x5 Android ColorMatrix (0..255 units),
     * used only for the live preview.
     */
    public float[] fitColorMatrix() {
        int m = 9;
        int cnt = m * m * m;
        double[][] A = new double[cnt][4];
        double[][] Y = new double[cnt][3];
        int k = 0;
        for (int b = 0; b < m; b++)
            for (int g = 0; g < m; g++)
                for (int r = 0; r < m; r++) {
                    float fr = r / (float) (m - 1), fg = g / (float) (m - 1), fb = b / (float) (m - 1);
                    float[] o = sample(fr, fg, fb);
                    A[k][0] = fr; A[k][1] = fg; A[k][2] = fb; A[k][3] = 1;
                    Y[k][0] = o[0]; Y[k][1] = o[1]; Y[k][2] = o[2];
                    k++;
                }
        double[][] N = new double[4][4];
        double[][] rhs = new double[4][3];
        for (int i = 0; i < cnt; i++)
            for (int a = 0; a < 4; a++) {
                for (int c = 0; c < 4; c++) N[a][c] += A[i][a] * A[i][c];
                for (int c = 0; c < 3; c++) rhs[a][c] += A[i][a] * Y[i][c];
            }
        for (int a = 0; a < 4; a++) N[a][a] += 1e-9;
        // gauss-jordan
        double[][] M = new double[4][7];
        for (int a = 0; a < 4; a++) {
            System.arraycopy(N[a], 0, M[a], 0, 4);
            System.arraycopy(rhs[a], 0, M[a], 4, 3);
        }
        for (int col = 0; col < 4; col++) {
            int piv = col;
            for (int rr = col + 1; rr < 4; rr++) if (Math.abs(M[rr][col]) > Math.abs(M[piv][col])) piv = rr;
            double[] t = M[col]; M[col] = M[piv]; M[piv] = t;
            double pv = M[col][col];
            for (int c = 0; c < 7; c++) M[col][c] /= pv;
            for (int rr = 0; rr < 4; rr++) {
                if (rr == col) continue;
                double f = M[rr][col];
                for (int c = 0; c < 7; c++) M[rr][c] -= f * M[col][c];
            }
        }
        float[] out = new float[20];
        for (int ch = 0; ch < 3; ch++) {
            out[ch * 5] = (float) M[0][4 + ch];
            out[ch * 5 + 1] = (float) M[1][4 + ch];
            out[ch * 5 + 2] = (float) M[2][4 + ch];
            out[ch * 5 + 3] = 0;
            out[ch * 5 + 4] = (float) (M[3][4 + ch] * 255.0);
        }
        out[15] = 0; out[16] = 0; out[17] = 0; out[18] = 1; out[19] = 0;
        return out;
    }

    private float[] sample(float r, float g, float b) {
        float sc = n - 1;
        float x = r * sc, y = g * sc, z = b * sc;
        int x0 = Math.min((int) x, n - 2), y0 = Math.min((int) y, n - 2), z0 = Math.min((int) z, n - 2);
        float fx = x - x0, fy = y - y0, fz = z - z0;
        float[] out = new float[3];
        for (int dz = 0; dz < 2; dz++)
            for (int dy = 0; dy < 2; dy++)
                for (int dx = 0; dx < 2; dx++) {
                    float w = (dx == 0 ? 1 - fx : fx) * (dy == 0 ? 1 - fy : fy) * (dz == 0 ? 1 - fz : fz);
                    int o = (((z0 + dz) * n + (y0 + dy)) * n + (x0 + dx)) * 3;
                    out[0] += w * data[o]; out[1] += w * data[o + 1]; out[2] += w * data[o + 2];
                }
        return out;
    }
}
