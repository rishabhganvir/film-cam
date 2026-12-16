package com.recipecam.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class PhotoProcessor {
    private PhotoProcessor() {}

    static Uri process(Context ctx, byte[] jpeg, int rot, Recipe recipe, float ratio,
                       boolean frame, boolean date, boolean frontCamera) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, o);
        // Preserve the full sensor JPEG. The old 6000px cap silently
        // downsampled 50MP captures to roughly 12MP before saving.
        o = new BitmapFactory.Options();
        o.inSampleSize = 1;
        o.inMutable = true;
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap src = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, o);
        if (src == null) throw new IOException("decode failed");
        if (rot != 0) {
            Matrix m = new Matrix();
            m.postRotate(rot);
            Bitmap t = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
            if (t != src) src.recycle();
            src = t;
        }
        // Front sensor JPEGs on this device arrive mirrored. Un-mirror the
        // saved file so text and left/right orientation match the real scene.
        if (frontCamera) {
            Matrix mirror = new Matrix();
            mirror.setScale(-1f, 1f);
            Bitmap corrected = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), mirror, true);
            if (corrected != src) src.recycle();
            src = corrected;
        }

        if (recipe.tvGirl) TvGirlProcessor.apply(ctx, src);

        final int W = src.getWidth(), H = src.getHeight();
        boolean land = W >= H;
        float cur = land ? (float) W / H : (float) H / W;
        int cw = W, ch = H;
        if (ratio > 0f) {
            if (cur > ratio + 0.001f) {
                if (land) cw = Math.round(H * ratio); else ch = Math.round(W / ratio);
            } else if (cur < ratio - 0.001f) {
                if (land) ch = Math.round(W / ratio); else cw = Math.round(H * ratio);
            }
        }
        cw = Math.max(2, Math.min(cw, W));
        ch = Math.max(2, Math.min(ch, H));
        final int cx = (W - cw) / 2, cy = (H - ch) / 2;
        final int shortSide = Math.min(cw, ch);
        final int b = frame ? Math.round(shortSide * 0.045f) : 0;

        // Crop once. Without a frame, process the cropped bitmap in place
        // rather than allocating a second full-resolution 50MP bitmap.
        Bitmap working = Bitmap.createBitmap(src, cx, cy, cw, ch);
        if (working != src) src.recycle();
        final Bitmap result;
        if (frame) {
            result = Bitmap.createBitmap(cw + 2 * b, ch + 2 * b, Bitmap.Config.ARGB_8888);
            result.eraseColor(Color.WHITE);
        } else {
            result = working;
        }

        final Lut lut = recipe.tvGirl ? null : Lut.forRecipe(recipe);
        final float amp = recipe.grain == 1 ? 0.022f : (recipe.grain == 2 ? 0.045f : 0f);
        final float cell = Math.max(1.2f, Math.max(cw, ch) / 2600f * (recipe.grainLarge ? 2.4f : 1.2f));
        final int seed = (int) (System.nanoTime() & 0xFFFF);
        final Bitmap fsrc = working;
        final int fcw = cw;

        int threads = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> fs = new ArrayList<>();
            final int stripRows = 96;
            for (int y0 = 0; y0 < ch; y0 += stripRows) {
                final int sy = y0;
                final int rows = Math.min(stripRows, ch - y0);
                final int fb = b;
                fs.add(pool.submit(new Runnable() {
                    @Override public void run() {
                        int[] buf = new int[fcw * rows];
                        synchronized (fsrc) {
                            fsrc.getPixels(buf, 0, fcw, 0, sy, fcw, rows);
                        }
                        if (lut != null) lut.apply(buf, 0, buf.length);
                        if (amp > 0f) Grain.apply(buf, fcw, sy, rows, amp, cell, seed);
                        synchronized (result) {
                            result.setPixels(buf, 0, fcw, fb, fb + sy, fcw, rows);
                        }
                    }
                }));
            }
            for (Future<?> f : fs) f.get();
        } finally {
            pool.shutdown();
        }
        if (frame) working.recycle();

        Canvas canvas = new Canvas(result);
        if (date) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            float ts = shortSide * 0.036f;
            p.setTextSize(ts);
            p.setColor(0xFFFF8A3D);
            p.setShadowLayer(ts * 0.3f, 0, 0, 0xAAFF5A00);
            p.setTextAlign(Paint.Align.RIGHT);
            String s = new SimpleDateFormat("''yy MM dd", Locale.US).format(new Date());
            canvas.drawText(s, b + cw - ts * 0.9f, b + ch - ts * 0.9f, p);
        }
        if (frame && b >= 12) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFF7A7A7A);
            float ts = b * 0.42f;
            p.setTextSize(ts);
            p.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(recipe.name + " | RecipeCam", b + cw, b + ch + b * 0.5f + ts * 0.35f, p);
        }

        String name = "RC_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".jpg";
        Uri uri = saveJpeg(ctx, result, name);
        result.recycle();
        return uri;
    }

    private static Uri saveJpeg(Context ctx, Bitmap bmp, String name) throws IOException {
        ContentResolver cr = ctx.getContentResolver();
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        cv.put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000);
        if (Build.VERSION.SDK_INT >= 29) {
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/Camera");
            cv.put(MediaStore.Images.Media.IS_PENDING, 1);
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "RecipeCam");
            dir.mkdirs();
            cv.put(MediaStore.Images.Media.DATA, new File(dir, name).getAbsolutePath());
        }
        Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new IOException("cannot create file");
        try (OutputStream os = cr.openOutputStream(uri)) {
            if (os == null) throw new IOException("cannot open file");
            bmp.compress(Bitmap.CompressFormat.JPEG, 95, os);
        }
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues u = new ContentValues();
            u.put(MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(uri, u, null, null);
        }
        return uri;
    }
}
