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

        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
        for (int y = 0; y < h; y++) {
            int my = Math.min(mh - 1, (int)((long)y * mh / h));
            for (int x = 0; x < w; x++) {
                int mx = Math.min(mw - 1, (int)((long)x * mw / w));
                float confidence = mask.getFloat((my * mw + mx) * 4);
                int i = y * w + x, p = pixels[i];
                float nx = x / (float)w, ny = y / (float)h;
                boolean blue = soloBlue;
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
                }

                if (confidence < 0.20f) {
                    // Give the environment a restrained, darker colour grade too.
                    // With multiple people, create a soft blue-to-pink background split
                    // between the leftmost and rightmost detected subjects.
                    float pinkMix = blue ? 0f : 1f;
                    if (centers != null && centers.size() > 1) {
                        float split = (centers.get(0)[0]
                                + centers.get(centers.size() - 1)[0]) * 0.5f;
                        float feather = 0.10f;
                        float t = Math.max(0f, Math.min(1f,
                                (nx - (split - feather)) / (2f * feather)));
                        pinkMix = t * t * (3f - 2f * t);
                    }
                    float darken = 0.72f;
                    int br = Math.round(((p >> 16) & 255) * darken);
                    int bg = Math.round(((p >> 8) & 255) * darken);
                    int bb = Math.round((p & 255) * darken);
                    int tintR = Math.round(5f * (1f - pinkMix) + 42f * pinkMix);
                    int tintG = Math.round(18f * (1f - pinkMix) + 7f * pinkMix);
                    int tintB = Math.round(62f * (1f - pinkMix) + 42f * pinkMix);
                    float bgAlpha = 0.34f;
                    int or = Math.round(br * (1f - bgAlpha) + tintR * bgAlpha);
                    int og = Math.round(bg * (1f - bgAlpha) + tintG * bgAlpha);
                    int ob = Math.round(bb * (1f - bgAlpha) + tintB * bgAlpha);
                    pixels[i] = (p & 0xFF000000) | (or << 16) | (og << 8) | ob;
                    continue;
                }

                float lum = (0.2126f * ((p >> 16) & 255) + 0.7152f * ((p >> 8) & 255)
                        + 0.0722f * (p & 255)) / 255f;
                float tone = (float)Math.pow(Math.max(0f, Math.min(1f, lum)), 0.82);
                int tr = blue ? (int)(tone * 5) : (int)(tone * 255);
                int tg = blue ? (int)(tone * 72) : (int)(tone * 5);
                int tb = blue ? (int)(tone * 255) : (int)(tone * 150);
                float a = Math.min(1f, confidence * 1.35f);
                int or = Math.round(((p >> 16) & 255) * (1f-a) + tr*a);
                int og = Math.round(((p >> 8) & 255) * (1f-a) + tg*a);
                int ob = Math.round((p & 255) * (1f-a) + tb*a);
                pixels[i] = (p & 0xFF000000) | (or << 16) | (og << 8) | ob;
            }
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
    }
}
