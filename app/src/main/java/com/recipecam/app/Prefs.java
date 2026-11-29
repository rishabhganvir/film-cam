package com.recipecam.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("recipecam", Context.MODE_PRIVATE); }

    static String recipeId(Context c) { return sp(c).getString("recipe", "classic_chrome"); }
    static void setRecipeId(Context c, String id) { sp(c).edit().putString("recipe", id).apply(); }

    static int ratio(Context c) { return sp(c).getInt("ratio", 0); }
    static void setRatio(Context c, int v) { sp(c).edit().putInt("ratio", v).apply(); }

    static boolean frame(Context c) { return sp(c).getBoolean("frame", true); }
    static void setFrame(Context c, boolean v) { sp(c).edit().putBoolean("frame", v).apply(); }

    static boolean date(Context c) { return sp(c).getBoolean("date", true); }
    static void setDate(Context c, boolean v) { sp(c).edit().putBoolean("date", v).apply(); }

    static boolean front(Context c) { return sp(c).getBoolean("front", false); }
    static void setFront(Context c, boolean v) { sp(c).edit().putBoolean("front", v).apply(); }

    static Set<String> favs(Context c) {
        return new HashSet<>(sp(c).getStringSet("favs", new HashSet<String>()));
    }
    static void setFavs(Context c, Set<String> s) {
        sp(c).edit().putStringSet("favs", new HashSet<>(s)).apply();
    }
}
