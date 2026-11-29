package com.recipecam.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.media.MediaMetadataRetriever;
import android.provider.MediaStore;

import androidx.media3.common.Effect;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.effect.Presentation;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.DefaultEncoderFactory;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;
import androidx.media3.transformer.VideoEncoderSettings;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Bakes the recipe LUT into a recorded video with Media3 Transformer. Call on main thread. */
final class VideoProcessor {
    private VideoProcessor() {}

    interface Done { void onDone(boolean ok, String msg); }

    static void process(final Context ctx, final File in, Recipe recipe, float ratio,
                        boolean cinematic, boolean portrait, final Done cb) {
        final File out = new File(ctx.getCacheDir(), "out_" + System.currentTimeMillis() + ".mp4");
        try {
            List<Effect> fx = new ArrayList<>();
            // Fit the requested frame inside the stabilized source instead of
            // cropping into it. Cropping magnifies residual hand movement and can
            // make EIS look as if it vanished after export. Fit adds black bars.
            // Use the actual encoded track geometry plus its rotation metadata.
            // Do not consult the screen orientation at export time: the user may
            // rotate the phone after recording has already stopped.
            boolean outputPortrait = portrait;
            float sourceRatio = outputPortrait ? 9f / 16f : 16f / 9f;
            MediaMetadataRetriever metadata = new MediaMetadataRetriever();
            try {
                metadata.setDataSource(ctx, Uri.fromFile(in));
                int width = parseMeta(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
                int height = parseMeta(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
                int rotation = parseMeta(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION));
                if (rotation == 90 || rotation == 270) {
                    int swap = width; width = height; height = swap;
                }
                if (width > 0 && height > 0) {
                    outputPortrait = height > width;
                    sourceRatio = width / (float) height;
                }
            } catch (Exception ignored) {
                // Fall back to the orientation and 16:9 sensor stream captured at record start.
            } finally {
                try { metadata.release(); } catch (Exception ignored) { }
            }
            float targetRatio = cinematic ? (outputPortrait ? 1f / 2.39f : 2.39f)
                    : (outputPortrait ? 1f / ratio : ratio);
            if (Math.abs(targetRatio - sourceRatio) > 0.01f) {
                fx.add(Presentation.createForAspectRatio(targetRatio,
                        Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP));
            }
            EditedMediaItem item = new EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(in)))
                    .setEffects(new Effects(Collections.<AudioProcessor>emptyList(), fx))
                    .build();

            VideoEncoderSettings ves = new VideoEncoderSettings.Builder().setBitrate(40_000_000).build();
            Transformer t = new Transformer.Builder(ctx)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setEncoderFactory(new DefaultEncoderFactory.Builder(ctx)
                            .setRequestedVideoEncoderSettings(ves).build())
                    .addListener(new Transformer.Listener() {
                        @Override
                        public void onCompleted(Composition composition, ExportResult exportResult) {
                            finish(ctx, in, out, cb);
                        }

                        @Override
                        public void onError(Composition composition, ExportResult exportResult,
                                            ExportException exportException) {
                            in.delete();
                            out.delete();
                            cb.onDone(false, "Video failed: " + exportException.getMessage());
                        }
                    })
                    .build();
            t.start(item, out.getAbsolutePath());
        } catch (Exception e) {
            in.delete();
            out.delete();
            cb.onDone(false, "Video failed: " + e.getMessage());
        }
    }

    private static int parseMeta(String value) {
        try { return Integer.parseInt(value); } catch (Exception ignored) { return 0; }
    }

    private static void finish(final Context ctx, final File in, final File out, final Done cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = true;
                String msg = "Video saved";
                try {
                    save(ctx, out);
                } catch (Exception e) {
                    ok = false;
                    msg = "Save failed: " + e.getMessage();
                }
                in.delete();
                out.delete();
                final boolean fok = ok;
                final String fmsg = msg;
                android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
                h.post(new Runnable() { @Override public void run() { cb.onDone(fok, fmsg); } });
            }
        }).start();
    }

    private static void save(Context ctx, File f) throws IOException {
        String name = "RC_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
        ContentResolver cr = ctx.getContentResolver();
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.Video.Media.DISPLAY_NAME, name);
        cv.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        if (Build.VERSION.SDK_INT >= 29) {
            cv.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/RecipeCam");
            cv.put(MediaStore.Video.Media.IS_PENDING, 1);
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "RecipeCam");
            dir.mkdirs();
            cv.put(MediaStore.Video.Media.DATA, new File(dir, name).getAbsolutePath());
        }
        Uri uri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new IOException("cannot create file");
        try (InputStream is = new FileInputStream(f); OutputStream os = cr.openOutputStream(uri)) {
            if (os == null) throw new IOException("cannot open file");
            byte[] buf = new byte[65536];
            int n;
            while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
        }
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues u = new ContentValues();
            u.put(MediaStore.Video.Media.IS_PENDING, 0);
            cr.update(uri, u, null, null);
        }
    }
}
