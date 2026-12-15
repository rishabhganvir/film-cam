package com.recipecam.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.util.Log;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;
import com.google.mlkit.vision.segmentation.Segmentation;
import com.google.mlkit.vision.segmentation.SegmentationMask;
import com.google.mlkit.vision.segmentation.Segmenter;
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Person-aware TV Girl split tone. Runs on captured stills, with a reduced analysis copy. */
final class TvGirlProcessor {
    private static final String TAG = "TvGirlProcessor";
    private static final int MAX_ANALYSIS_EDGE = 1024;

    private TvGirlProcessor() {}

    static void apply(Context context, Bitmap bitmap) {
        int originalW = bitmap.getWidth();
        int originalH = bitmap.getHeight();
        float scale = Math.min(1f, MAX_ANALYSIS_EDGE / (float)Math.max(originalW, originalH));
        String stage = "analysis image setup";
        Bitmap analysis = bitmap;
        if (scale < 1f) {
            int aw = Math.max(256, Math.round(originalW * scale));
            int ah = Math.max(256, Math.round(originalH * scale));
            analysis = Bitmap.createScaledBitmap(bitmap, aw, ah, true);
        }

        Segmenter segmenter = Segmentation.getClient(
                new SelfieSegmenterOptions.Builder()
                        .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                        .build());
        FaceDetector detector = FaceDetection.getClient(
                new FaceDetectorOptions.Builder()
                        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                        .build());
        try {
            stage = "ML Kit input creation";
            InputImage input = InputImage.fromBitmap(analysis, 0);
            // First-use initialization and slower mid-range devices can take longer
            // than a normal warm inference. Keep this off the UI thread.
            stage = "person segmentation inference";
            SegmentationMask result = Tasks.await(segmenter.process(input), 60, TimeUnit.SECONDS);
            if (result == null) throw new IllegalStateException("ML Kit returned no mask");
            stage = "person mask validation";
            ByteBuffer mask = result.getBuffer().order(ByteOrder.nativeOrder());
            int mw = result.getWidth(), mh = result.getHeight();

            stage = "face detection";
            List<float[]> centers = null;
            try {
                List<Face> faces = Tasks.await(detector.process(input), 30, TimeUnit.SECONDS);
                if (faces != null && !faces.isEmpty()) {
                    centers = new ArrayList<>();
                    for (Face face : faces) {
                        Rect b = face.getBoundingBox();
                        centers.add(new float[]{(b.left + b.right) * 0.5f / analysis.getWidth(),
                                (b.top + b.bottom) * 0.5f / analysis.getHeight()});
                    }
                    Collections.sort(centers, new Comparator<float[]>() {
                        @Override public int compare(float[] a, float[] b) {
                            return Float.compare(a[0], b[0]);
                        }
                    });
                }
            } catch (Exception faceError) {
                // Segmentation is the essential part. If face detection fails,
                // retain the person mask and use the selected solo tint.
                Log.w(TAG, "Face detection unavailable; using solo tint", faceError);
            }

            stage = "person tint rendering";
            boolean soloBlue = context.getSharedPreferences("tv_girl", Context.MODE_PRIVATE)
                    .getBoolean("solo_blue", true);
            tintForeground(bitmap, mask, mw, mh, centers, soloBlue);
        } catch (Exception e) {
            Log.e(TAG, "TV Girl failed at stage: " + stage, e);
            StringBuilder detail = new StringBuilder(stage).append(" [")
                    .append(e.getClass().getSimpleName()).append("]: ").append(e.toString());
            Throwable cause = e.getCause();
            int depth = 0;
            while (cause != null && cause != e && depth++ < 3) {
                detail.append(" | caused by ").append(cause.toString());
                cause = cause.getCause();
            }
            throw new IllegalStateException("TV Girl failed at " + detail, e);
        } finally {
            try { segmenter.close(); } catch (Exception ignored) {}
            try { detector.close(); } catch (Exception ignored) {}
            if (analysis != bitmap) analysis.recycle();
        }
    }

    private static void tintForeground(Bitmap bitmap, ByteBuffer mask, int mw, int mh,
                                       List<float[]> centers, boolean soloBlue) {
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        long requiredBytes = (long) mw * (long) mh * 4L;
        if (mw <= 0 || mh <= 0 || mask == null || requiredBytes > mask.capacity())
            throw new IllegalStateException("Invalid person mask: " + mw + "x" + mh
                    + ", bytes=" + (mask == null ? -1 : mask.capacity()));

        // Process one scanline at a time; 50 MP captures must not allocate
        // another 200 MB int array alongside the source bitmap.
        int[] pixels = new int[w];
        for (int y = 0; y < h; y++) {
            bitmap.getPixels(pixels, 0, w, 0, y, w, 1);
            float maskY = ((y + 0.5f) * mh / h) - 0.5f;
            for (int x = 0; x < w; x++) {
                float maskX = ((x + 0.5f) * mw / w) - 0.5f;
                float confidence = sampleMask(mask, mw, mh, maskX, maskY);
                int p = pixels[x];
                float nx = (x + 0.5f) / w;
                float ny = (y + 0.5f) / h;
                int r = (p >> 16) & 255;
                int g = (p >> 8) & 255;
                int b = p & 255;

                boolean blue = soloBlue;
                float pinkMix = soloBlue ? 0f : 1f;
                if (centers != null && centers.size() > 1) {
                    float best = Float.MAX_VALUE;
                    int owner = 0;
                    for (int k = 0; k < centers.size(); k++) {
                        float dx = (nx - centers.get(k)[0]) * (w / (float)h);
                        float dy = ny - centers.get(k)[1];
                        float d = dx * dx + dy * dy;
                        if (d < best) { best = d; owner = k; }
                    }
                    blue = (owner % 2) == 0;
                    float split = (centers.get(0)[0]
                            + centers.get(centers.size() - 1)[0]) * 0.5f;
                    float t = clamp01((nx - (split - 0.18f)) / 0.36f);
                    pinkMix = t * t * (3f - 2f * t);
                }

                // Background: a controlled deep blue/plum grade. Keep source
                // detail and midtone brightness instead of crushing the scene.
                float bgDarken = 0.76f;
                float bgTintR = 8f * (1f - pinkMix) + 112f * pinkMix;
                float bgTintG = 24f * (1f - pinkMix) + 8f * pinkMix;
                float bgTintB = 142f * (1f - pinkMix) + 92f * pinkMix;
                float bgMix = 0.68f;
                int bgR = Math.round(r * bgDarken * (1f - bgMix) + bgTintR * bgMix);
                int bgG = Math.round(g * bgDarken * (1f - bgMix) + bgTintG * bgMix);
                int bgB = Math.round(b * bgDarken * (1f - bgMix) + bgTintB * bgMix);

                // Hue-grade the person while retaining the original pixel's
                // value/detail. Protect near-white highlights from clipping.
                float max = Math.max(r, Math.max(g, b)) / 255f;
                float min = Math.min(r, Math.min(g, b)) / 255f;
                float delta = max - min;
                float sourceSat = max <= 0.0001f ? 0f : delta / max;
                float hue;
                if (delta < 0.0001f) hue = 0f;
                else if (max == r / 255f) hue = 60f * (((g - b) / 255f) / delta % 6f);
                else if (max == g / 255f) hue = 60f * (((b - r) / 255f) / delta + 2f);
                else hue = 60f * (((r - g) / 255f) / delta + 4f);
                if (hue < 0f) hue += 360f;
                float targetHue = blue ? 218f : 329f;
                float targetSat = blue ? 0.94f : 0.92f;
                float highlightProtect = smoothstep(0.82f, 0.99f, max);
                float sat = targetSat * (1f - 0.28f * highlightProtect)
                        + sourceSat * 0.04f;
                // Preserve skin/clothing detail while keeping highlights below clipping.
                float v = Math.min(0.98f, max * (max < 0.78f ? 1.04f : 1.0f));
                float c = v * sat;
                float hh = targetHue / 60f;
                float xx = c * (1f - Math.abs(hh % 2f - 1f));
                float rr, gg, bb;
                if (hh < 1f) { rr = c; gg = xx; bb = 0f; }
                else if (hh < 2f) { rr = xx; gg = c; bb = 0f; }
                else if (hh < 3f) { rr = 0f; gg = c; bb = xx; }
                else if (hh < 4f) { rr = 0f; gg = xx; bb = c; }
                else if (hh < 5f) { rr = xx; gg = 0f; bb = c; }
                else { rr = c; gg = 0f; bb = xx; }
                float m = v - c;
                int tintR = Math.round((rr + m) * 255f);
                int tintG = Math.round((gg + m) * 255f);
                int tintB = Math.round((bb + m) * 255f);
                // A little original colour remains, preventing flat neon blocks.
                float grade = 0.88f;
                int fgR = Math.round(r * (1f - grade) + tintR * grade);
                int fgG = Math.round(g * (1f - grade) + tintG * grade);
                int fgB = Math.round(b * (1f - grade) + tintB * grade);

                // Include low-confidence edge pixels to avoid a pale fringe;
                // smooth feathering avoids a hard sticker-like cutout.
                float subjectAlpha = smoothstep(0.22f, 0.70f, confidence);
                int outR = Math.round(bgR * (1f - subjectAlpha) + fgR * subjectAlpha);
                int outG = Math.round(bgG * (1f - subjectAlpha) + fgG * subjectAlpha);
                int outB = Math.round(bgB * (1f - subjectAlpha) + fgB * subjectAlpha);
                pixels[x] = (p & 0xFF000000) | (clamp255(outR) << 16)
                        | (clamp255(outG) << 8) | clamp255(outB);
            }
            bitmap.setPixels(pixels, 0, w, 0, y, w, 1);
        }
    }

    private static float sampleMask(ByteBuffer mask, int width, int height, float x, float y) {
        float fx = Math.max(0f, Math.min(width - 1f, x));
        float fy = Math.max(0f, Math.min(height - 1f, y));
        int x0 = (int)fx, y0 = (int)fy;
        int x1 = Math.min(width - 1, x0 + 1);
        int y1 = Math.min(height - 1, y0 + 1);
        float tx = fx - x0, ty = fy - y0;
        float a = mask.getFloat((y0 * width + x0) * 4);
        float b = mask.getFloat((y0 * width + x1) * 4);
        float c = mask.getFloat((y1 * width + x0) * 4);
        float d = mask.getFloat((y1 * width + x1) * 4);
        return (a * (1f - tx) + b * tx) * (1f - ty)
                + (c * (1f - tx) + d * tx) * ty;
    }

    private static float smoothstep(float edge0, float edge1, float value) {
        float t = clamp01((value - edge0) / (edge1 - edge0));
        return t * t * (3f - 2f * t);
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static int clamp255(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
