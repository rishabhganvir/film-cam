package com.recipecam.app;

/** Base Fujifilm film simulations, modeled as color transforms. */
public enum FilmSim {
    //            label        contrast sat   lift   shadowTint            highlightTint         hueSat R,Y,G,C,B,M                     hueRot R,Y,G,C,B,M            mono            tone
    PROVIA("Provia",           0.30f, 1.05f, 0.000f, v(0, 0, 0),           v(0, 0, 0),           v(1.00f,1.00f,1.00f,1.00f,1.08f,1.00f), v(0,0,0,0,0,0), null, null),
    VELVIA("Velvia",           0.55f, 1.38f, 0.000f, v(0.004f,-0.004f,0.016f), v(0.004f,0.002f,-0.006f), v(1.12f,1.10f,1.18f,1.10f,1.22f,1.12f), v(-3,0,-3,0,-4,0), null, null),
    ASTIA("Astia",             0.16f, 0.98f, 0.004f, v(0, 0, 0.004f),      v(0.004f,0.002f,0),   v(0.94f,0.95f,1.06f,1.10f,1.12f,1.00f), v(0,0,0,0,0,0), null, null),
    CLASSIC_CHROME("Classic Chrome", 0.46f, 0.80f, 0.020f, v(-0.006f,0.004f,0.016f), v(0.012f,0.006f,-0.012f), v(0.90f,0.78f,0.68f,0.82f,0.96f,0.78f), v(0,-4,6,0,0,0), null, null),
    PRO_NEG_HI("Pro Neg. Hi",  0.42f, 0.98f, 0.008f, v(0,0,0.004f),        v(0.006f,0.003f,0),   v(1.00f,0.96f,0.90f,0.95f,0.95f,0.95f), v(0,0,0,0,0,0), null, null),
    PRO_NEG_STD("Pro Neg. Std",0.12f, 0.84f, 0.010f, v(0,0,0.004f),        v(0.004f,0.002f,0),   v(0.95f,0.95f,0.90f,0.92f,0.92f,0.92f), v(0,0,0,0,0,0), null, null),
    CLASSIC_NEG("Classic Neg.",0.66f, 1.10f, 0.016f, v(-0.022f,0.010f,0.018f), v(0.022f,0.006f,-0.016f), v(1.15f,1.08f,0.85f,1.00f,1.06f,0.95f), v(0,-6,-8,0,0,0), null, null),
    NOSTALGIC_NEG("Nostalgic Neg.", 0.30f, 1.00f, 0.034f, v(0.006f,0.000f,0.000f), v(0.028f,0.014f,-0.022f), v(1.08f,1.12f,0.80f,0.90f,0.90f,0.95f), v(0,-6,-4,0,0,0), null, null),
    ETERNA("Eterna",           0.20f, 0.72f, 0.036f, v(-0.010f,0.005f,0.016f), v(0.004f,0.002f,0), v(0.80f,0.78f,0.72f,0.80f,0.90f,0.75f), v(0,0,0,0,0,0), null, null),
    ETERNA_BB("Eterna Bleach Bypass", 0.72f, 0.46f, 0.010f, v(0,0,0.004f),  v(0,0,0),             v(1,1,1,1,1,1), v(0,0,0,0,0,0), null, null),
    REALA_ACE("Reala Ace",     0.34f, 0.94f, 0.006f, v(0,0,0),             v(0.004f,0.002f,0),   v(1.00f,0.98f,0.95f,1.00f,1.00f,1.00f), v(0,0,0,0,0,0), null, null),
    ACROS("Acros",             0.52f, 0, 0.004f, v(0,0,0), v(0,0,0), v(0,0,0,0,0,0), v(0,0,0,0,0,0), v(0.30f,0.59f,0.11f), null),
    ACROS_Y("Acros + Ye",      0.52f, 0, 0.004f, v(0,0,0), v(0,0,0), v(0,0,0,0,0,0), v(0,0,0,0,0,0), v(0.38f,0.58f,0.04f), null),
    ACROS_R("Acros + R",       0.56f, 0, 0.004f, v(0,0,0), v(0,0,0), v(0,0,0,0,0,0), v(0,0,0,0,0,0), v(0.62f,0.38f,0.00f), null),
    ACROS_G("Acros + G",       0.52f, 0, 0.004f, v(0,0,0), v(0,0,0), v(0,0,0,0,0,0), v(0,0,0,0,0,0), v(0.26f,0.66f,0.08f), null),
    MONO("Monochrome",         0.34f, 0, 0.006f, v(0,0,0), v(0,0,0), v(0,0,0,0,0,0), v(0,0,0,0,0,0), v(0.30f,0.59f,0.11f), null),
    SEPIA("Sepia",             0.34f, 0, 0.012f, v(0,0,0), v(0,0,0), v(0,0,0,0,0,0), v(0,0,0,0,0,0), v(0.30f,0.59f,0.11f), v(1.08f,0.93f,0.74f));

    public final String label;
    public final float contrast, sat, lift;
    public final float[] shTint, hlTint, hueSat, hueRot, mono, tone;

    FilmSim(String label, float c, float s, float lift, float[] sh, float[] hl,
            float[] hueSat, float[] hueRot, float[] mono, float[] tone) {
        this.label = label; this.contrast = c; this.sat = s; this.lift = lift;
        this.shTint = sh; this.hlTint = hl; this.hueSat = hueSat; this.hueRot = hueRot;
        this.mono = mono; this.tone = tone;
    }

    private static float[] v(float... a) { return a; }
}
