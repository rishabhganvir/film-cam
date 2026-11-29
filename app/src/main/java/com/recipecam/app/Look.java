package com.recipecam.app;

/** Per-color math of a recipe. Used only to bake a LUT. */
final class Look {
    private final Recipe r;
    private final FilmSim b;
    private final float gR, gG, gB;

    Look(Recipe r) {
        this.r = r; this.b = r.base;
        float t = r.wbK == 0 ? 0f : clamp((r.wbK - 5500f) / 2500f, -1.6f, 1.6f);
        gR = 1f + 0.16f * t + 0.012f * r.wbR;
        gG = 1f - 0.02f * t;
        gB = 1f - 0.20f * t + 0.012f * r.wbB;
    }

    static float clamp(float x, float lo, float hi) { return x < lo ? lo : (x > hi ? hi : x); }
    static float sm(float e0, float e1, float x) {
        float t = clamp((x - e0) / (e1 - e0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }
    private static float sq(float x) { return x * x; }

    /** in/out: sRGB 0..1 */
    void apply(float[] c) {
        float R = clamp(c[0], 0, 1), G = clamp(c[1], 0, 1), B = clamp(c[2], 0, 1);

        // white balance in linear light
        if (gR != 1f || gG != 1f || gB != 1f) {
            R = lin2s(s2lin(R) * gR); G = lin2s(s2lin(G) * gG); B = lin2s(s2lin(B) * gB);
        }

        if (b.mono != null) {
            float y = b.mono[0] * R + b.mono[1] * G + b.mono[2] * B;
            y = curve(clamp(y, 0, 1));
            float o0 = y, o1 = y, o2 = y;
            if (b.tone != null) { o0 *= b.tone[0]; o1 *= b.tone[1]; o2 *= b.tone[2]; }
            float lift = b.lift + r.fade;
            c[0] = clamp(lift + o0 * (1 - lift), 0, 1);
            c[1] = clamp(lift + o1 * (1 - lift), 0, 1);
            c[2] = clamp(lift + o2 * (1 - lift), 0, 1);
            return;
        }

        // hue-sector saturation + hue shift
        float[] hsv = rgb2hsv(R, G, B);
        float h = hsv[0], s = hsv[1], v = hsv[2];
        if (s > 0f) {
            float pos = h / 60f;
            int i = ((int) Math.floor(pos)) % 6;
            float f = sm(0f, 1f, pos - (float) Math.floor(pos));
            int j = (i + 1) % 6;
            float sm_ = b.hueSat[i] + (b.hueSat[j] - b.hueSat[i]) * f;
            float rot = b.hueRot[i] + (b.hueRot[j] - b.hueRot[i]) * f;
            s = clamp(s * sm_, 0, 1);
            h = (h + rot * Math.min(1f, s * 2f) + 360f) % 360f;
        }
        float[] rgb = hsv2rgb(h, s, v);
        R = rgb[0]; G = rgb[1]; B = rgb[2];

        // tone curve per channel
        R = curve(R); G = curve(G); B = curve(B);

        // global saturation (film + Color setting)
        float satF = b.sat * (1f + 0.085f * r.color);
        float y = 0.2126f * R + 0.7152f * G + 0.0722f * B;
        R = y + (R - y) * satF; G = y + (G - y) * satF; B = y + (B - y) * satF;
        R = clamp(R, 0, 1); G = clamp(G, 0, 1); B = clamp(B, 0, 1);

        // split toning
        y = 0.2126f * R + 0.7152f * G + 0.0722f * B;
        float ws = sq(1f - y), wh = sq(y);
        R += b.shTint[0] * ws + b.hlTint[0] * wh;
        G += b.shTint[1] * ws + b.hlTint[1] * wh;
        B += b.shTint[2] * ws + b.hlTint[2] * wh;

        // color chrome effect: deepen saturated colors
        if (r.cce > 0) {
            float chroma = Math.max(R, Math.max(G, B)) - Math.min(R, Math.min(G, B));
            float k = 1f - 0.075f * r.cce * chroma;
            R *= k; G *= k; B *= k;
        }
        // color chrome FX blue: deepen blues
        if (r.ccb > 0) {
            float blue = clamp(B - Math.max(R, G), 0f, 1f);
            float k = 1f - 0.16f * r.ccb * blue;
            R *= k; G *= k; B *= 1f - 0.05f * r.ccb * blue;
        }

        float lift = b.lift + r.fade;
        c[0] = clamp(lift + R * (1 - lift), 0, 1);
        c[1] = clamp(lift + G * (1 - lift), 0, 1);
        c[2] = clamp(lift + B * (1 - lift), 0, 1);
    }

    private float curve(float x) {
        x = clamp(x, 0, 1);
        float ss = x * x * (3f - 2f * x);
        float y = x + b.contrast * (ss - x);
        y += r.clarity * 0.012f * (ss - x);
        y += -0.022f * r.sh * (float) Math.exp(-sq((x - 0.18f) / 0.18f));
        y += 0.022f * r.hl * (float) Math.exp(-sq((x - 0.80f) / 0.18f));
        if (r.dr > 0) {
            y -= 0.055f * r.dr * sm(0.45f, 1f, x);
            y += 0.014f * r.dr * (1f - sm(0f, 0.45f, x)) * sm(0f, 0.15f, x);
        }
        return clamp(y, 0, 1);
    }

    static float s2lin(float c) { return c <= 0.04045f ? c / 12.92f : (float) Math.pow((c + 0.055f) / 1.055f, 2.4f); }
    static float lin2s(float l) {
        l = clamp(l, 0, 1);
        return l <= 0.0031308f ? l * 12.92f : 1.055f * (float) Math.pow(l, 1f / 2.4f) - 0.055f;
    }

    static float[] rgb2hsv(float r, float g, float b) {
        float mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b)), d = mx - mn;
        float h = 0;
        if (d > 1e-6f) {
            if (mx == r) h = 60f * (((g - b) / d) % 6f);
            else if (mx == g) h = 60f * ((b - r) / d + 2f);
            else h = 60f * ((r - g) / d + 4f);
            if (h < 0) h += 360f;
        }
        return new float[]{h, mx <= 0 ? 0 : d / mx, mx};
    }

    static float[] hsv2rgb(float h, float s, float v) {
        float c = v * s;
        float hp = (h % 360f) / 60f;
        float x = c * (1f - Math.abs(hp % 2f - 1f));
        float r1 = 0, g1 = 0, b1 = 0;
        if (hp < 1) { r1 = c; g1 = x; }
        else if (hp < 2) { r1 = x; g1 = c; }
        else if (hp < 3) { g1 = c; b1 = x; }
        else if (hp < 4) { g1 = x; b1 = c; }
        else if (hp < 5) { r1 = x; b1 = c; }
        else { r1 = c; b1 = x; }
        float m = v - c;
        return new float[]{r1 + m, g1 + m, b1 + m};
    }
}
