package com.recipecam.app;

import android.app.Activity;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.VideoView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Simple in-app browser for photos and videos created by RecipeCam. */
public final class MediaViewerActivity extends Activity {
    private final List<MediaItem> items = new ArrayList<>();
    private FrameLayout root;
    private final ExecutorService mediaExecutor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private static final class MediaItem {
        Uri uri;
        String name;
        String mime;
        long date;
        boolean video;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        showGrid();
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String value, int size) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextColor(Color.WHITE);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    private LinearLayout page(String title, String action, View.OnClickListener click) {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.BLACK);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(8), dp(16), dp(8));
        TextView back = text(action, 16);
        back.setPadding(0, 0, dp(18), 0);
        back.setOnClickListener(click);
        bar.addView(back, new LinearLayout.LayoutParams(-2, dp(44)));
        TextView heading = text(title, 18);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        bar.addView(heading, new LinearLayout.LayoutParams(0, dp(44), 1));
        page.addView(bar);
        return page;
    }

    private void showGrid() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        LinearLayout page = page("RecipeCam Media", "‹", v -> finish());
        TextView loading = text("Loading your photos…", 16);
        loading.setGravity(Gravity.CENTER);
        page.addView(loading, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(page);
        setContentView(root);
        mediaExecutor.execute(() -> {
            boolean failed = false;
            try { loadItems(); } catch (Exception e) { failed = true; }
            final boolean error = failed;
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                page.removeView(loading);
                if (error || items.isEmpty()) {
                    TextView message = text(error ? "Couldn't load your gallery. Check Photos and videos permission in Settings." : "No accessible photos or videos.", 16);
                    message.setGravity(Gravity.CENTER);
                    message.setPadding(dp(24), dp(24), dp(24), dp(24));
                    page.addView(message, new LinearLayout.LayoutParams(-1, 0, 1));
                    return;
                }
                ScrollView scroll = new ScrollView(this);
                GridLayout grid = new GridLayout(this);
                grid.setColumnCount(3);
                grid.setPadding(dp(5), dp(5), dp(5), dp(5));
                for (MediaItem item : items) grid.addView(tile(item));
                scroll.addView(grid);
                page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
            });
        });
    }
    private void loadItems() {
        items.clear();
        query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false);
        query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true);
        Collections.sort(items, new Comparator<MediaItem>() {
            @Override public int compare(MediaItem a, MediaItem b) {
                return Long.compare(b.date, a.date);
            }
        });
    }

    private void query(Uri collection, boolean video) {
        if (Build.VERSION.SDK_INT >= 33) {
            String permission = video ? "android.permission.READ_MEDIA_VIDEO" : "android.permission.READ_MEDIA_IMAGES";
            if (checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    && (Build.VERSION.SDK_INT < 34 || checkSelfPermission("android.permission.READ_MEDIA_VISUAL_USER_SELECTED")
                    != android.content.pm.PackageManager.PERMISSION_GRANTED)) return;
        } else if (checkSelfPermission("android.permission.READ_EXTERNAL_STORAGE")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        String[] projection;
        if (Build.VERSION.SDK_INT >= 29) {
            projection = new String[]{MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.DATE_ADDED,
                    MediaStore.MediaColumns.RELATIVE_PATH};
        } else {
            projection = new String[]{MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.MIME_TYPE, MediaStore.MediaColumns.DATE_ADDED,
                    MediaStore.MediaColumns.DATA};
        }
        String sort = MediaStore.MediaColumns.DATE_ADDED + " DESC";
        try (Cursor c = getContentResolver().query(collection, projection, null, null, sort)) {
            if (c == null) return;
            int idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID);
            int nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);
            int mimeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE);
            int dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED);
            int pathCol = c.getColumnIndex(Build.VERSION.SDK_INT >= 29
                    ? MediaStore.MediaColumns.RELATIVE_PATH : MediaStore.MediaColumns.DATA);
            while (c.moveToNext() && items.size() < 120) {
                String path = pathCol >= 0 ? c.getString(pathCol) : "";
                // Show the shared device gallery, not only a private RecipeCam folder.
                long id = c.getLong(idCol);
                MediaItem item = new MediaItem();
                item.uri = ContentUris.withAppendedId(collection, id);
                item.name = c.getString(nameCol);
                item.mime = c.getString(mimeCol);
                item.date = c.getLong(dateCol);
                item.video = video;
                items.add(item);
            }
        } catch (Exception ignored) { }
    }

    private View tile(final MediaItem item) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(3), dp(3), dp(3), dp(7));
        ImageView thumb = new ImageView(this);
        thumb.setBackgroundColor(0xFF202020);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        tile.addView(thumb, new LinearLayout.LayoutParams(-1, dp(132)));
        TextView caption = text(item.video ? "▶  " + item.name : item.name, 10);
        caption.setMaxLines(1);
        caption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tile.addView(caption);
        tile.setOnClickListener(v -> openItem(item));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = 0; lp.height = -2;
        lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        tile.setLayoutParams(lp);
        mediaExecutor.execute(() -> {
            Bitmap bitmap = null;
            try {
                if (Build.VERSION.SDK_INT >= 29) bitmap = getContentResolver().loadThumbnail(item.uri, new android.util.Size(dp(150), dp(170)), null);
                else if (item.video) bitmap = MediaStore.Video.Thumbnails.getThumbnail(getContentResolver(), ContentUris.parseId(item.uri), MediaStore.Video.Thumbnails.MINI_KIND, null);
                else bitmap = MediaStore.Images.Thumbnails.getThumbnail(getContentResolver(), ContentUris.parseId(item.uri), MediaStore.Images.Thumbnails.MINI_KIND, null);
            } catch (Exception ignored) { }
            final Bitmap result = bitmap;
            mainHandler.post(() -> { if (result != null && !isFinishing() && !isDestroyed()) thumb.setImageBitmap(result); });
        });
        return tile;
    }
    private void openItem(MediaItem item) {
        LinearLayout page = page(item.name, "‹", v -> showGrid());
        FrameLayout viewer = new FrameLayout(this);
        if (item.video) {
            VideoView video = new VideoView(this);
            MediaController controls = new MediaController(this);
            controls.setAnchorView(video);
            video.setMediaController(controls);
            video.setVideoURI(item.uri);
            viewer.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
            page.addView(viewer, new LinearLayout.LayoutParams(-1, 0, 1));
            setContentView(page);
            video.setOnPreparedListener(mp -> { mp.setLooping(false); video.start(); });
        } else {
            ImageView image = new ImageView(this);
            image.setBackgroundColor(Color.BLACK);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            TextView loading = text("Opening photo…", 14);
            loading.setGravity(Gravity.CENTER);
            viewer.addView(image, new FrameLayout.LayoutParams(-1, -1));
            viewer.addView(loading, new FrameLayout.LayoutParams(-1, -1));
            page.addView(viewer, new LinearLayout.LayoutParams(-1, 0, 1));
            setContentView(page);
            mediaExecutor.execute(() -> {
                Bitmap bitmap = null;
                try {
                    if (Build.VERSION.SDK_INT >= 29) {
                        bitmap = getContentResolver().loadThumbnail(item.uri, new android.util.Size(
                                getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels), null);
                    } else {
                        BitmapFactory.Options bounds = new BitmapFactory.Options();
                        bounds.inJustDecodeBounds = true;
                        try (InputStream is = getContentResolver().openInputStream(item.uri)) { BitmapFactory.decodeStream(is, null, bounds); }
                        int sample = 1;
                        while (bounds.outWidth / sample > 2000 || bounds.outHeight / sample > 3000) sample *= 2;
                        BitmapFactory.Options opts = new BitmapFactory.Options();
                        opts.inSampleSize = sample;
                        try (InputStream is = getContentResolver().openInputStream(item.uri)) { bitmap = BitmapFactory.decodeStream(is, null, opts); }
                    }
                } catch (Exception ignored) { }
                final Bitmap result = bitmap;
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loading.setVisibility(View.GONE);
                    if (result != null) image.setImageBitmap(result);
                    else { loading.setText("Couldn't open this photo."); loading.setVisibility(View.VISIBLE); }
                });
            });
        }
    }

    @Override protected void onDestroy() {
        mediaExecutor.shutdownNow();
        super.onDestroy();
    }
}
