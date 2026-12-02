package com.recipecam.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;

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

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Person-aware TV Girl split tone. Runs only on a captured still, never on camera frames. */
final class TvGirlProcessor {
    private TvGirlProcessor() {}

    static void apply(Context context, Bitmap bitmap) {
        Segmenter segmenter = Segmentation.getClient(
                new SelfieSegmenterOptions.Builder()
                        .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                        .enableRawSizeMask()
                        .build());
        FaceDetector detector = FaceDetection.getClient(
                new FaceDetectorOptions.Builder()
                        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                        .build());
        try {
            InputImage input = InputImage.fromBitmap(bitmap, 0);
            SegmentationMask mask = Tasks.await(segmenter.process(input), 30, TimeUnit.SECONDS);
            List<Face> faces = Tasks.await(detector.process(input), 30, TimeUnit.SECONDS);
            FloatBuffer probabilities = mask.getBuffer();
            int mw = mask.getWidth(), mh = mask.getHeight();
            if (mw <= 0 || mh <= 0 || faces == null || faces.isEmpty()) {
                boolean soloBlue = context.getSharedPreferences("tv_girl", Context.MODE_PRIVATE).getBoolean("solo_blue", true);
            tintForeground(bitmap, probabilities, mw, mh, null, soloBlue);
                return;
            }
            List<float[]> centers = new ArrayList<>();
            for (Face face : faces) {
                Rect b = face.getBoundingBox();
                centers.add(new float[]{(b.left + b.right) * 0.5f / bitmap.getWidth(),
                        (b.top + b.bottom) * 0.5f / bitmap.getHeight()});
            }
            Collections.sort(centers, new Comparator<float[]>() {
                @Override public int compare(float[] a, float[] b) { return Float.compare(a[0], b[0]); }
            });
            boolean soloBlue = context.getSharedPreferences("tv_girl", Context.MODE_PRIVATE).getBoolean("solo_blue", true);
            tintForeground(bitmap, probabilities, mw, mh, centers, soloBlue);
        } catch (Exception e) {
            throw new IllegalStateException("TV Girl person detection failed. Try again in a moment.", e);
        } finally {
            try { segmenter.close(); } catch (Exception ignored) {}
            try { detector.close(); } catch (Exception ignored) {}
        }
    }

    private static void tintForeground(Bitmap bitmap, FloatBuffer mask, int mw, int mh,
                                       List<float[]> centers, boolean soloBlue) {
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        if (mw <= 0 || mh <= 0 || mask == null) throw new IllegalStateException("Person mask unavailable");
        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
        boolean soloBlue = bitmap.getConfig() != null; // stable default: blue for one detected person
        for (int y = 0; y < h; y++) {
            int my = Math.min(mh - 1, (int)((long)y * mh / h));
            for (int x = 0; x < w; x++) {
                int mx = Math.min(mw - 1, (int)((long)x * mw / w));
                float confidence = mask.get(my * mw + mx);
                if (confidence < 0.20f) continue;
                int i = y * w + x, p = pixels[i];
                float lum = (0.2126f * ((p >> 16) & 255) + 0.7152f * ((p >> 8) & 255)
                        + 0.0722f * (p & 255)) / 255f;
                float tone = (float)Math.pow(Math.max(0f, Math.min(1f, lum)), 0.82);
                boolean blue = soloBlue;
                if (centers != null && centers.size() > 1) {
                    float nx = x / (float)w, ny = y / (float)h, best = Float.MAX_VALUE;
                    int owner = 0;
                    for (int k = 0; k < centers.size(); k++) {
                        float dx = (nx - centers.get(k)[0]) * (w / (float)h);
                        float dy = ny - centers.get(k)[1];
                        float d = dx * dx + dy * dy;
                        if (d < best) { best = d; owner = k; }
                    }
                    blue = (owner % 2) == 0;
                }
                int r = blue ? (int)(tone * 5) : (int)(tone * 255);
                int g = blue ? (int)(tone * 72) : (int)(tone * 5);
                int b = blue ? (int)(tone * 255) : (int)(tone * 150);
                float a = Math.min(1f, confidence * 1.35f);
                int or = Math.round(((p >> 16) & 255) * (1f-a) + r*a);
                int og = Math.round(((p >> 8) & 255) * (1f-a) + g*a);
                int ob = Math.round((p & 255) * (1f-a) + b*a);
                pixels[i] = (p & 0xFF000000) | (or << 16) | (og << 8) | ob;
            }
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
    }
}
