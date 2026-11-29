package com.recipecam.app;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;

final class Ui {
    private Ui() {}

    static final int GOLD = 0xFFDDB44E;
    static final int PURPLE = 0xFF7B1FA2;
    static final int BG = 0xFF101010;
    static final int CHIP = 0xFF2B2B2B;

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static GradientDrawable stroke(int color, int widthPx, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x00000000);
        g.setStroke(widthPx, color);
        g.setCornerRadius(radiusPx);
        return g;
    }
}
