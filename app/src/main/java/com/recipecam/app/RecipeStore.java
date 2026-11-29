package com.recipecam.app;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Built-in recipes + imported .cube LUTs. */
final class RecipeStore {
    private RecipeStore() {}

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "luts");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        long total = 0;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > 40L * 1024 * 1024) throw new IOException("file too big");
            bo.write(buf, 0, n);
        }
        return new String(bo.toByteArray(), StandardCharsets.UTF_8);
    }

    private static Recipe customFrom(File f) throws IOException {
        String text;
        try (InputStream in = new FileInputStream(f)) { text = readAll(in); }
        Lut lut = Lut.fromCube(text);
        String fname = f.getName();
        String name = fname.endsWith(".cube") ? fname.substring(0, fname.length() - 5) : fname;
        String shortName = name.length() > 12 ? name.substring(0, 12) : name;
        Recipe r = new Recipe("custom:" + fname, name, shortName, Recipe.Cat.CUSTOM, FilmSim.PROVIA);
        r.customLut = lut;
        r.info("Imported .cube LUT.", "Custom, LUT | Imported", 0xFF2196F3);
        return r;
    }

    static List<Recipe> all(Context c) {
        List<Recipe> list = new ArrayList<>(RecipeLibrary.all());
        File[] files = dir(c).listFiles();
        if (files != null) {
            Arrays.sort(files);
            for (File f : files) {
                if (!f.getName().endsWith(".cube")) continue;
                try { list.add(customFrom(f)); } catch (Exception ignored) { }
            }
        }
        return list;
    }

    static Recipe get(Context c, String id) {
        if (id != null && id.startsWith("custom:")) {
            try {
                File f = new File(dir(c), id.substring(7));
                if (f.exists()) return customFrom(f);
            } catch (Exception ignored) { }
            return RecipeLibrary.byId("classic_chrome");
        }
        return RecipeLibrary.byId(id);
    }

    static void delete(Context c, Recipe r) {
        if (r.id.startsWith("custom:")) new File(dir(c), r.id.substring(7)).delete();
    }

    static Recipe importCube(Context c, Uri uri) throws Exception {
        String name = "lut";
        Cursor cur = c.getContentResolver().query(uri, null, null, null, null);
        if (cur != null) {
            try {
                if (cur.moveToFirst()) {
                    int i = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (i >= 0) name = cur.getString(i);
                }
            } finally { cur.close(); }
        }
        name = name.replaceAll("[^A-Za-z0-9._ -]", "_");
        if (name.endsWith(".cube") || name.endsWith(".CUBE")) name = name.substring(0, name.length() - 5);
        if (name.isEmpty()) name = "lut";
        String text;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("cannot open");
            text = readAll(in);
        }
        Lut.fromCube(text); // validate
        File out = new File(dir(c), name + ".cube");
        try (FileOutputStream fo = new FileOutputStream(out)) { fo.write(text.getBytes(StandardCharsets.UTF_8)); }
        return customFrom(out);
    }
}
