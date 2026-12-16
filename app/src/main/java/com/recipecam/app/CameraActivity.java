package com.recipecam.app;

import android.Manifest;
import android.app.AlertDialog;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CaptureRequest;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.util.Size;
import android.util.Range;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.camera.camera2.interop.Camera2CameraControl;
import androidx.camera.camera2.interop.Camera2CameraInfo;
import androidx.camera.camera2.interop.CaptureRequestOptions;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraEffect;
import androidx.camera.core.UseCaseGroup;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.FocusMeteringAction;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.MeteringPoint;
import androidx.camera.core.Preview;
import androidx.camera.video.VideoCapabilities;
import androidx.camera.core.resolutionselector.AspectRatioStrategy;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FallbackStrategy;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.PendingRecording;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.view.PreviewView;
import androidx.camera.media3.effect.Media3Effect;
import androidx.media3.common.Effect;
import androidx.media3.effect.SingleColorLut;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class CameraActivity extends ComponentActivity {
    private static final String[] RATIO_LABEL = {"4:3", "3:2", "16:9", "1:1", "4:5"};
    private static final float[] RATIO = {4f / 3f, 3f / 2f, 16f / 9f, 1f, 5f / 4f};
    private static final int REQ_PERM = 11;
    private static final int REQ_GALLERY = 12;

    private PreviewView previewView;
    private Preview previewUseCase;
    private FrameLayout previewBox;
    private View flashView;
    private TextView ratioBtn, frameBtn, dateBtn, photoBtn, videoBtn, flipBtn, recipeBtn, timerTv, busyTv;
    private TextView exposureBtn, lockBtn, shutterSpeedBtn, cinematicBtn, qualityBtn, galleryBtn, focusBtn;
    private FrameLayout cameraRoot;
    private LinearLayout topControls, bottomControls, modeControls, advancedControlStrip;
    private FrameLayout shutterRow;
    private FrameLayout flipContainer;
    private View focusBox, cinematicTopBar, cinematicBottomBar;
    private RatioOverlay ratioOverlay;
    private VerticalControlBar zoomBar, exposureBar;
    private TextView zoomReadout, exposureReadout;
    private ShutterView shutter;
    private ScaleGestureDetector scaleGestureDetector;
    private boolean pinchGesture = false;

    private ProcessCameraProvider provider;
    private Camera camera;
    private Media3Effect cameraLutEffect;
    private HorizontalScrollView filmStrip;
    private LinearLayout filmStripRow;
    private ImageCapture imageCapture;
    private VideoCapture<Recorder> videoCapture;
    private Recording recording;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean videoMode = false;
    private boolean cinematicMode = false;
    // 4K is the default on the iQOO Z9 rear camera; FHD mode prioritizes guaranteed EIS.
    private boolean video4k = true;
    private boolean processingVideo = false;
    private Recipe recipe;
    private int ratioIdx;
    private boolean frameOn, dateOn, front;
    private String boundKey = "";
    private boolean exposureLocked = false;
    private int shutterIndex = -1; // -1 = automatic exposure
    private int isoIndex = 2;
    private static final int[] SHUTTER_DENOMINATORS = {30, 48, 50, 60, 100, 120};
    private static final int[] ISO_VALUES = {100, 200, 400, 800, 1600};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        buildUi();
        if (!hasPerm(Manifest.permission.CAMERA)) {
            List<String> need = new ArrayList<>();
            need.add(Manifest.permission.CAMERA);
            need.add(Manifest.permission.RECORD_AUDIO);
            if (Build.VERSION.SDK_INT <= 28) need.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            ActivityCompat.requestPermissions(this, need.toArray(new String[0]), REQ_PERM);
        } else {
            if (!hasPerm(Manifest.permission.RECORD_AUDIO) || (Build.VERSION.SDK_INT <= 28 && !hasPerm(Manifest.permission.WRITE_EXTERNAL_STORAGE))) {
                List<String> need = new ArrayList<>();
                if (!hasPerm(Manifest.permission.RECORD_AUDIO)) need.add(Manifest.permission.RECORD_AUDIO);
                if (Build.VERSION.SDK_INT <= 28 && !hasPerm(Manifest.permission.WRITE_EXTERNAL_STORAGE))
                    need.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
                ActivityCompat.requestPermissions(this, need.toArray(new String[0]), REQ_PERM);
            }
            startProvider();
        }
    }

    private boolean hasPerm(String p) {
        return ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasGalleryPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            return hasPerm(Manifest.permission.READ_MEDIA_IMAGES)
                    || hasPerm(Manifest.permission.READ_MEDIA_VIDEO)
                    || (Build.VERSION.SDK_INT >= 34 && hasPerm("android.permission.READ_MEDIA_VISUAL_USER_SELECTED"));
        }
        return hasPerm(Manifest.permission.READ_EXTERNAL_STORAGE);
    }

    private void openGallery() {
        if (hasGalleryPermission()) {
            startActivity(new Intent(this, MediaViewerActivity.class));
            return;
        }
        if (Build.VERSION.SDK_INT >= 34) {
            ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
            }, REQ_GALLERY);
        } else if (Build.VERSION.SDK_INT >= 33) {
            ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO
            }, REQ_GALLERY);
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQ_GALLERY);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == REQ_PERM) {
            if (hasPerm(Manifest.permission.CAMERA)) startProvider();
            else Toast.makeText(this, "Camera permission needed", Toast.LENGTH_LONG).show();
        } else if (code == REQ_GALLERY) {
            if (hasGalleryPermission()) startActivity(new Intent(CameraActivity.this, MediaViewerActivity.class));
            else Toast.makeText(this, "Gallery access is needed to browse your camera roll", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------- UI
    private TextView chip(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 13), 0, Ui.dp(this, 13), 0);
        t.setBackground(Ui.round(0x55222222, Ui.dp(this, 22)));
        return t;
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        cameraRoot = root;
        root.setBackgroundColor(Color.BLACK);

        previewBox = new FrameLayout(this);
        previewBox.setBackgroundColor(0xFF111111);
        previewView = new PreviewView(this);
        previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        previewView.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        previewBox.addView(previewView, new FrameLayout.LayoutParams(-1, -1));
        ratioOverlay = new RatioOverlay(this);
        previewBox.addView(ratioOverlay, new FrameLayout.LayoutParams(-1, -1));
        cinematicTopBar = new View(this);
        cinematicTopBar.setBackgroundColor(Color.BLACK);
        cinematicTopBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams ctp = new FrameLayout.LayoutParams(-1, Ui.dp(this, 28), Gravity.TOP);
        previewBox.addView(cinematicTopBar, ctp);
        cinematicBottomBar = new View(this);
        cinematicBottomBar.setBackgroundColor(Color.BLACK);
        cinematicBottomBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams cbp = new FrameLayout.LayoutParams(-1, Ui.dp(this, 28), Gravity.BOTTOM);
        previewBox.addView(cinematicBottomBar, cbp);
        flashView = new View(this);
        flashView.setBackgroundColor(Color.WHITE);
        flashView.setAlpha(0f);
        previewBox.addView(flashView, new FrameLayout.LayoutParams(-1, -1));
        focusBox = new View(this);
        focusBox.setBackground(Ui.stroke(Ui.GOLD, Ui.dp(this, 2), Ui.dp(this, 4)));
        focusBox.setVisibility(View.GONE);
        FrameLayout.LayoutParams focusLp = new FrameLayout.LayoutParams(Ui.dp(this, 68), Ui.dp(this, 68));
        previewBox.addView(focusBox, focusLp);

        // Floating side controls: drag vertically for zoom (left) and EV (right).
        zoomBar = new VerticalControlBar(this, "ZOOM");
        exposureBar = new VerticalControlBar(this, "EV");
        zoomReadout = chip("1.0x");
        exposureReadout = chip("0.0 EV");
        FrameLayout.LayoutParams zlp = new FrameLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 190),
                Gravity.LEFT | Gravity.CENTER_VERTICAL);
        zlp.leftMargin = Ui.dp(this, 8);
        previewBox.addView(zoomBar, zlp);
        FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 190),
                Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        elp.rightMargin = Ui.dp(this, 8);
        previewBox.addView(exposureBar, elp);
        FrameLayout.LayoutParams ztxt = new FrameLayout.LayoutParams(-2, Ui.dp(this, 28),
                Gravity.LEFT | Gravity.CENTER_VERTICAL);
        ztxt.leftMargin = Ui.dp(this, 4);
        ztxt.topMargin = Ui.dp(this, 112);
        previewBox.addView(zoomReadout, ztxt);
        FrameLayout.LayoutParams etxt = new FrameLayout.LayoutParams(-2, Ui.dp(this, 28),
                Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        etxt.rightMargin = Ui.dp(this, 4);
        etxt.topMargin = Ui.dp(this, 112);
        previewBox.addView(exposureReadout, etxt);
        zoomBar.setListener(new VerticalControlBar.Listener() {
            @Override public void onValue(float value) {
                if (camera == null) return;
                try {
                    androidx.camera.core.ZoomState state = camera.getCameraInfo().getZoomState().getValue();
                    if (state == null) return;
                    float ratio = state.getMinZoomRatio() + value * (state.getMaxZoomRatio() - state.getMinZoomRatio());
                    camera.getCameraControl().setZoomRatio(ratio);
                    zoomReadout.setText(String.format(java.util.Locale.US, "%.1fx", ratio));
                } catch (Exception ignored) { }
            }
        });
        exposureBar.setListener(new VerticalControlBar.Listener() {
            @Override public void onValue(float value) {
                if (camera == null) return;
                try {
                    Range<Integer> range = camera.getCameraInfo().getExposureState().getExposureCompensationRange();
                    if (range == null) return;
                    int index = range.getLower() + Math.round(value * (range.getUpper() - range.getLower()));
                    camera.getCameraControl().setExposureCompensationIndex(index);
                    float step = camera.getCameraInfo().getExposureState().getExposureCompensationStep().floatValue();
                    float ev = index * step;
                    exposureBtn.setText(String.format(java.util.Locale.US, "EV %+.1f", ev));
                    exposureReadout.setText(String.format(java.util.Locale.US, "%+.1f EV", ev));
                } catch (Exception ignored) { }
            }
        });

        LinearLayout controlStrip = new LinearLayout(this);
        advancedControlStrip = controlStrip;
        controlStrip.setVisibility(View.GONE);
        controlStrip.setOrientation(LinearLayout.HORIZONTAL);
        controlStrip.setGravity(Gravity.CENTER);
        controlStrip.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        exposureBtn = chip("EV 0.0");
        lockBtn = chip("AE LOCK");
        shutterSpeedBtn = chip("SHUTTER AUTO");
        focusBtn = chip("FOCUS AUTO");
        LinearLayout.LayoutParams controlLp = new LinearLayout.LayoutParams(-2, Ui.dp(this, 34));
        controlLp.setMargins(Ui.dp(this, 5), 0, Ui.dp(this, 5), 0);
        controlStrip.addView(exposureBtn, controlLp);
        controlStrip.addView(lockBtn, controlLp);
        controlStrip.addView(shutterSpeedBtn, controlLp);
        controlStrip.addView(focusBtn, controlLp);
        focusBtn.setOnClickListener(v -> showManualFocusControl());
        FrameLayout.LayoutParams cslp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        cslp.topMargin = Ui.dp(this, 58);
        previewBox.addView(controlStrip, cslp);

        exposureBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showExposureControl(); }
        });
        lockBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleExposureLock(); }
        });
        shutterSpeedBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showVideoExposureSettings(); }
        });
        timerTv = new TextView(this);
        timerTv.setTextColor(Color.WHITE);
        timerTv.setTextSize(16);
        timerTv.setTypeface(Typeface.DEFAULT_BOLD);
        timerTv.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        timerTv.setBackground(Ui.round(0xAAD32F2F, Ui.dp(this, 14)));
        timerTv.setVisibility(View.GONE);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        tlp.topMargin = Ui.dp(this, 12);
        previewBox.addView(timerTv, tlp);
        busyTv = new TextView(this);
        busyTv.setText("Processing video...");
        busyTv.setTextColor(Color.WHITE);
        busyTv.setTextSize(16);
        busyTv.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        busyTv.setBackground(Ui.round(0xCC000000, Ui.dp(this, 16)));
        busyTv.setVisibility(View.GONE);
        previewBox.addView(busyTv, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        scaleGestureDetector = new ScaleGestureDetector(this,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScaleBegin(ScaleGestureDetector detector) {
                        pinchGesture = true;
                        return camera != null;
                    }
                    @Override public boolean onScale(ScaleGestureDetector detector) {
                        if (camera == null) return false;
                        androidx.camera.core.ZoomState state = camera.getCameraInfo()
                                .getZoomState().getValue();
                        if (state == null) return false;
                        // Spread fingers to zoom in; pinch fingers together to zoom out.
                        float next = state.getZoomRatio() * detector.getScaleFactor();
                        applyZoomRatio(next);
                        return true;
                    }
                });
        previewView.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) pinchGesture = false;
                scaleGestureDetector.onTouchEvent(e);
                if (e.getActionMasked() == MotionEvent.ACTION_UP && camera != null
                        && !pinchGesture) {
                    try {
                        FrameLayout.LayoutParams fp = (FrameLayout.LayoutParams) focusBox.getLayoutParams();
                        fp.leftMargin = Math.max(0, Math.min((int) e.getX() - Ui.dp(CameraActivity.this, 34), previewBox.getWidth() - Ui.dp(CameraActivity.this, 68)));
                        fp.topMargin = Math.max(Ui.dp(CameraActivity.this, 44), Math.min((int) e.getY() - Ui.dp(CameraActivity.this, 34), previewBox.getHeight() - Ui.dp(CameraActivity.this, 68)));
                        focusBox.setLayoutParams(fp);
                        focusBox.setAlpha(1f);
                        focusBox.setVisibility(View.VISIBLE);
                        focusBox.animate().alpha(0.55f).setStartDelay(1200).setDuration(450).start();
                        MeteringPoint p = previewView.getMeteringPointFactory().createPoint(e.getX(), e.getY());
                        camera.getCameraControl().startFocusAndMetering(new FocusMeteringAction.Builder(p).build());
                    } catch (Exception ignored) { }
                    v.performClick();
                }
                return true;
            }
        });

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, -1);
        root.addView(previewBox, plp);

        // top bar
        LinearLayout top = new LinearLayout(this);
        topControls = top;
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER);
        ratioBtn = chip("4:3");
        frameBtn = chip("FRAME");
        dateBtn = chip("DATE");
        qualityBtn = chip("4K 30");
        int h = Ui.dp(this, 36);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, h);
        blp.setMargins(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        top.addView(ratioBtn, blp);
        top.addView(frameBtn, blp);
        top.addView(dateBtn, blp);
        top.addView(qualityBtn, blp);
        galleryBtn = chip("GALLERY");
        top.addView(galleryBtn, blp);
        galleryBtn.setOnClickListener(v -> { if (!busy()) openGallery(); });
        root.addView(top, new FrameLayout.LayoutParams(-1, Ui.dp(this, 52), Gravity.TOP));

        ratioBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (busy()) return;
                ratioIdx = (ratioIdx + 1) % RATIO.length;
                Prefs.setRatio(CameraActivity.this, ratioIdx);
                refreshUi();
            }
        });
        frameBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                frameOn = !frameOn;
                Prefs.setFrame(CameraActivity.this, frameOn);
                refreshUi();
            }
        });
        dateBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dateOn = !dateOn;
                Prefs.setDate(CameraActivity.this, dateOn);
                refreshUi();
            }
        });
        qualityBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!videoMode || busy()) return;
                video4k = !video4k;
                refreshUi();
            }
        });

        // iPhone-style camera dock: shutter is geometrically centered, with
        // gallery and camera-switch controls anchored to opposite sides.
        LinearLayout bottom = new LinearLayout(this);
        bottomControls = bottom;
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setGravity(Gravity.CENTER);
        bottom.setPadding(0, 0, 0, Ui.dp(this, 10));

        FrameLayout row = new FrameLayout(this);
        shutterRow = row;
        recipeBtn = new TextView(this);
        recipeBtn.setText("");
        recipeBtn.setTextColor(Color.WHITE);
        recipeBtn.setGravity(Gravity.CENTER);
        recipeBtn.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_film, 0, 0, 0);
        recipeBtn.setBackgroundColor(Color.TRANSPARENT);
        recipeBtn.setContentDescription("Open recipes");
        recipeBtn.setOnClickListener(v -> {
            if (!busy()) startActivity(new Intent(CameraActivity.this, FilmActivity.class));
        });
        // Keep the recipe shortcut small in the top control rail; the lower-left
        // thumbnail remains the gallery shortcut, as on the iPhone camera.
        topControls.removeView(galleryBtn);
        topControls.addView(recipeBtn, 0, new LinearLayout.LayoutParams(
                Ui.dp(this, 42), Ui.dp(this, 42)));

        FrameLayout.LayoutParams galleryLp = new FrameLayout.LayoutParams(
                Ui.dp(this, 48), Ui.dp(this, 48), Gravity.LEFT | Gravity.CENTER_VERTICAL);
        galleryLp.leftMargin = Ui.dp(this, 24);
        galleryBtn.setText("▣");
        galleryBtn.setBackgroundColor(Color.TRANSPARENT);
        galleryBtn.setTextSize(22);
        galleryBtn.setContentDescription("Open gallery");
        row.addView(galleryBtn, galleryLp);

        shutter = new ShutterView(this);
        shutter.setContentDescription("Take photo");
        shutter.setOnClickListener(v -> onShutter());
        FrameLayout.LayoutParams shutterLp = new FrameLayout.LayoutParams(
                Ui.dp(this, 82), Ui.dp(this, 82), Gravity.CENTER);
        row.addView(shutter, shutterLp);

        flipBtn = chip("↻");
        flipBtn.setBackgroundColor(Color.TRANSPARENT);
        flipBtn.setTextSize(24);
        flipBtn.setContentDescription("Switch camera");
        flipBtn.setOnClickListener(v -> {
            if (busy()) return;
            front = !front;
            Prefs.setFront(CameraActivity.this, front);
            refreshUi();
        });
        FrameLayout.LayoutParams flipLp = new FrameLayout.LayoutParams(
                Ui.dp(this, 48), Ui.dp(this, 48), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        flipLp.rightMargin = Ui.dp(this, 24);
        row.addView(flipBtn, flipLp);

        photoBtn = chip("PHOTO");
        videoBtn = chip("VIDEO");
        cinematicBtn = chip("CINEMATIC");
        // iPhone-style mode labels: plain text, no pill buttons.
        for (TextView mode : new TextView[]{cinematicBtn, videoBtn, photoBtn}) {
            mode.setBackgroundColor(Color.TRANSPARENT);
            mode.setPadding(0, 0, 0, 0);
            mode.setTextSize(13);
        }
        modeControls = new LinearLayout(this);
        modeControls.setOrientation(LinearLayout.HORIZONTAL);
        modeControls.setGravity(Gravity.CENTER);
        modeControls.addView(cinematicBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));
        modeControls.addView(videoBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));
        modeControls.addView(photoBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));
        photoBtn.setOnClickListener(v -> setMode(false, false));
        videoBtn.setOnClickListener(v -> setMode(true, false));
        cinematicBtn.setOnClickListener(v -> setMode(true, true));
        LinearLayout.LayoutParams modeLp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 40));
        modeLp.topMargin = Ui.dp(this, 3);
        bottom.addView(row, new LinearLayout.LayoutParams(-1, Ui.dp(this, 96)));
        bottom.addView(modeControls, modeLp);
        root.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(root);
        applyCameraChromeOrientation();
    }

    private void setZoomPreset(float wanted) {
        if (camera == null) return;
        androidx.camera.core.ZoomState state = camera.getCameraInfo().getZoomState().getValue();
        if (state == null) return;
        float actual = Math.max(state.getMinZoomRatio(), Math.min(state.getMaxZoomRatio(), wanted));
        camera.getCameraControl().setZoomRatio(actual);
        zoomReadout.setText(String.format(java.util.Locale.US, "%.1f×", actual));
    }

    private void buildFilmStrip() {
        if (filmStripRow == null) return;
        filmStripRow.removeAllViews();
        TextView all = chip("ALL FILMS");
        all.setTextSize(12);
        all.setBackground(Ui.round(0xFF303030, Ui.dp(this, 18)));
        LinearLayout.LayoutParams allLp = new LinearLayout.LayoutParams(-2, Ui.dp(this, 34));
        allLp.setMargins(0, 0, Ui.dp(this, 8), 0);
        filmStripRow.addView(all, allLp);
        all.setOnClickListener(v -> {
            if (!busy()) startActivity(new Intent(CameraActivity.this, FilmActivity.class));
        });
        List<Recipe> available = RecipeStore.all(this);
        for (final Recipe item : available) {
            TextView option = chip(item.shortName);
            option.setTextSize(12);
            boolean selected = recipe != null && recipe.id.equals(item.id);
            option.setTextColor(selected ? Color.WHITE : 0xFFAAAAAA);
            option.setBackground(Ui.round(selected ? 0xFF555555 : 0xFF252525,
                    Ui.dp(this, 18)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, Ui.dp(this, 34));
            lp.setMargins(0, 0, Ui.dp(this, 7), 0);
            filmStripRow.addView(option, lp);
            option.setOnClickListener(v -> {
                if (busy()) return;
                recipe = item;
                Prefs.setRecipeId(CameraActivity.this, item.id);
                applyPreviewFilter();
                buildFilmStrip();
            });
        }
    }

    private boolean isPortraitUi() {
        return getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_PORTRAIT;
    }

    private boolean busy() {
        if (recording != null) return true;
        if (processingVideo) {
            Toast.makeText(this, "Wait, video processing", Toast.LENGTH_SHORT).show();
            return true;
        }
        return false;
    }

    private void toggleStyle(TextView t, boolean on) {
        t.setTextColor(on ? Ui.GOLD : 0xFF9E9E9E);
    }

    private void setMode(boolean video, boolean cinematic) {
        if (busy() || (videoMode == video && cinematicMode == cinematic)) return;
        videoMode = video;
        cinematicMode = cinematic;
        refreshUi();
    }

    /** Applies state to views, preview box size, color filter, and rebinds camera if needed. */
    private void refreshUi() {
        ratioBtn.setText(RATIO_LABEL[ratioIdx]);
        ratioBtn.setTextColor(Color.WHITE);
        frameBtn.setVisibility(View.VISIBLE);
        dateBtn.setVisibility(View.VISIBLE);
        frameBtn.setAlpha(videoMode ? 0.35f : 1f);
        dateBtn.setAlpha(videoMode ? 0.35f : 1f);
        qualityBtn.setVisibility(videoMode ? View.VISIBLE : View.GONE);
        qualityBtn.setText(front ? "1080 FRONT" : (video4k ? "4K 30" : "1080 STAB"));
        qualityBtn.setTextColor(video4k && !front ? Ui.GOLD : Color.WHITE);
        toggleStyle(photoBtn, !videoMode);
        toggleStyle(videoBtn, videoMode && !cinematicMode);
        toggleStyle(cinematicBtn, cinematicMode);
        toggleStyle(flipBtn, false);
        flipBtn.setTextColor(Color.WHITE);
        recipeBtn.setText("");
        shutter.setVideo(videoMode);
        shutterSpeedBtn.setVisibility(videoMode && !cinematicMode ? View.VISIBLE : View.GONE);
        focusBtn.setVisibility(videoMode ? View.VISIBLE : View.GONE);
        if (cinematicMode) {
            ratioBtn.setText("2.39:1");
            frameBtn.setAlpha(0.35f);
            shutterSpeedBtn.setVisibility(View.GONE);
        }
        cinematicTopBar.setVisibility(View.GONE);
        cinematicBottomBar.setVisibility(View.GONE);
        if (ratioOverlay != null) {
            ratioOverlay.setTargetRatio(cinematicMode
                    ? (isPortraitUi() ? 1f / 2.39f : 2.39f)
                    : (isPortraitUi() ? 1f / RATIO[ratioIdx] : RATIO[ratioIdx]));
            ratioOverlay.setVisibility(View.VISIBLE);
        }
        lockBtn.setText(exposureLocked ? "AE LOCKED" : "AE LOCK");
        lockBtn.setTextColor(exposureLocked ? Ui.GOLD : 0xFF9E9E9E);

        applyPreviewFilter();
        buildFilmStrip();
        // Keep the live preview uncluttered. Exposure and zoom remain available
        // through the dedicated settings controls, not permanent floating rails.
        if (zoomBar != null) zoomBar.setVisibility(View.GONE);
        if (zoomReadout != null) zoomReadout.setVisibility(View.GONE);
        if (exposureBar != null) exposureBar.setVisibility(View.GONE);
        if (exposureReadout != null) exposureReadout.setVisibility(View.GONE);
        bindIfNeeded();
        applyCameraChromeOrientation();
    }

    /** The exact same 3D LUT used by the video export is applied in CameraX's
     * live preview/video pipeline. No 4x5 color-matrix approximation. */
    private void applyPreviewFilter() {
        if (recipe == null || cameraLutEffect == null) return;
        // TV Girl uses person segmentation in the still-photo renderer; never
        // apply a misleading whole-frame LUT to the live preview/video.
        if (recipe.tvGirl) {
            cameraLutEffect.setEffects(Collections.<Effect>emptyList());
            return;
        }
        try {
            Effect lut = SingleColorLut.createFromCube(Lut.forRecipe(recipe).toLinearCube());
            cameraLutEffect.setEffects(Collections.singletonList(lut));
        } catch (Exception e) {
            Toast.makeText(this, "Film preview unavailable: " + e.getMessage(),
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------- lifecycle
    @Override
    protected void onResume() {
        super.onResume();
        recipe = RecipeStore.get(this, Prefs.recipeId(this));
        ratioIdx = Math.max(0, Math.min(RATIO.length - 1, Prefs.ratio(this)));
        frameOn = Prefs.frame(this);
        dateOn = Prefs.date(this);
        front = Prefs.front(this);
        refreshUi();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        int rotation = previewView != null && previewView.getDisplay() != null
                ? previewView.getDisplay().getRotation() : Surface.ROTATION_0;
        if (previewUseCase != null) previewUseCase.setTargetRotation(rotation);
        if (imageCapture != null) imageCapture.setTargetRotation(rotation);
        if (videoCapture != null) videoCapture.setTargetRotation(rotation);
        if (ratioOverlay != null) {
            ratioOverlay.setTargetRatio(cinematicMode
                    ? (isPortraitUi() ? 1f / 2.39f : 2.39f)
                    : (isPortraitUi() ? 1f / RATIO[ratioIdx] : RATIO[ratioIdx]));
        }
        applyCameraChromeOrientation();
    }

    /**
     * Repositions the same controls around the preview instead of rebuilding the
     * activity on rotation. Portrait uses a bottom shutter dock; landscape uses
     * a left-side shutter/mode rail and a right-side settings rail.
     */
    private void applyCameraChromeOrientation() {
        if (cameraRoot == null || topControls == null || bottomControls == null
                || shutterRow == null || modeControls == null) return;
        boolean landscape = !isPortraitUi();
        if (advancedControlStrip != null) advancedControlStrip.setVisibility(View.GONE);
        if (frameBtn != null) frameBtn.setVisibility(View.GONE);
        if (dateBtn != null) dateBtn.setVisibility(View.GONE);
        if (filmStrip != null) filmStrip.setVisibility(View.GONE);
        if (ratioBtn != null) ratioBtn.setVisibility(videoMode ? View.GONE : View.VISIBLE);
        if (qualityBtn != null) qualityBtn.setVisibility(videoMode ? View.VISIBLE : View.GONE);
        if (galleryBtn != null) {
            galleryBtn.setText("▧");
            galleryBtn.setTextSize(22);
            galleryBtn.setContentDescription("Open gallery");
        }

        if (landscape) {
            // Rotate the portrait camera chrome as one coherent interface.
            // Android reports ROTATION_90 or ROTATION_270; the portrait top
            // rail follows the corresponding physical edge instead of jumping
            // to a fixed side when the phone is turned the opposite way.
            int displayRotation = previewView.getDisplay() != null
                    ? previewView.getDisplay().getRotation() : Surface.ROTATION_90;
            boolean topOnRight = displayRotation == Surface.ROTATION_90;
            int topGravity = (topOnRight ? Gravity.RIGHT : Gravity.LEFT)
                    | Gravity.CENTER_VERTICAL;
            int bottomGravity = (topOnRight ? Gravity.LEFT : Gravity.RIGHT)
                    | Gravity.CENTER_VERTICAL;
            float uiRotation = displayRotation == Surface.ROTATION_90 ? 90f : -90f;
            topControls.setOrientation(LinearLayout.VERTICAL);
            topControls.setGravity(Gravity.CENTER);
            topControls.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            topControls.setLayoutParams(new FrameLayout.LayoutParams(
                    Ui.dp(this, 60), -1, topGravity));
            for (int i = 0; i < topControls.getChildCount(); i++) {
                View child = topControls.getChildAt(i);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        Ui.dp(this, 48), Ui.dp(this, 44));
                lp.setMargins(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
                child.setLayoutParams(lp);
                child.setRotation(uiRotation);
            }

            bottomControls.setOrientation(LinearLayout.HORIZONTAL);
            bottomControls.setGravity(Gravity.CENTER);
            bottomControls.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
            bottomControls.setLayoutParams(new FrameLayout.LayoutParams(
                    Ui.dp(this, 180), -1, bottomGravity));
            shutterRow.setLayoutParams(new LinearLayout.LayoutParams(
                    Ui.dp(this, 96), -1));
            modeControls.setOrientation(LinearLayout.VERTICAL);
            modeControls.setGravity(Gravity.CENTER);
            modeControls.setPadding(0, 0, 0, 0);
            modeControls.setLayoutParams(new LinearLayout.LayoutParams(
                    Ui.dp(this, 72), -1));
            for (int i = 0; i < modeControls.getChildCount(); i++) {
                View child = modeControls.getChildAt(i);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        Ui.dp(this, 68), Ui.dp(this, 40));
                lp.setMargins(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
                child.setLayoutParams(lp);
                child.setRotation(uiRotation);
            }
        } else {
            topControls.setOrientation(LinearLayout.HORIZONTAL);
            topControls.setGravity(Gravity.CENTER);
            topControls.setPadding(Ui.dp(this, 8), Ui.dp(this, 4),
                    Ui.dp(this, 8), Ui.dp(this, 4));
            topControls.setLayoutParams(new FrameLayout.LayoutParams(
                    -1, Ui.dp(this, 52), Gravity.TOP));
            for (int i = 0; i < topControls.getChildCount(); i++) {
                View child = topControls.getChildAt(i);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        -2, Ui.dp(this, 40));
                lp.setMargins(Ui.dp(this, 5), 0, Ui.dp(this, 5), 0);
                child.setLayoutParams(lp);
                child.setRotation(0f);
            }

            bottomControls.setOrientation(LinearLayout.VERTICAL);
            bottomControls.setGravity(Gravity.CENTER_HORIZONTAL);
            bottomControls.setPadding(0, 0, 0, Ui.dp(this, 10));
            bottomControls.setLayoutParams(new FrameLayout.LayoutParams(
                    -1, -2, Gravity.BOTTOM));
            shutterRow.setLayoutParams(new LinearLayout.LayoutParams(
                    -1, Ui.dp(this, 96)));
            modeControls.setOrientation(LinearLayout.HORIZONTAL);
            modeControls.setGravity(Gravity.CENTER);
            modeControls.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
            modeControls.setLayoutParams(new LinearLayout.LayoutParams(
                    -1, Ui.dp(this, 40)));
            for (int i = 0; i < modeControls.getChildCount(); i++) {
                View child = modeControls.getChildAt(i);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, Ui.dp(this, 38), 1f);
                lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
                child.setLayoutParams(lp);
                child.setRotation(0f);
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (recording != null) {
            recording.stop();
            recording = null;
            shutter.setRecording(false);
            timerTv.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onDestroy() {
        if (cameraLutEffect != null) {
            try { cameraLutEffect.close(); } catch (Exception ignored) { }
            cameraLutEffect = null;
        }
        super.onDestroy();
        worker.shutdown();
    }

    // ---------------------------------------------------------------- camera
    private void startProvider() {
        final ListenableFuture<ProcessCameraProvider> f = ProcessCameraProvider.getInstance(this);
        f.addListener(new Runnable() {
            @Override public void run() {
                try {
                    provider = f.get();
                    boundKey = "";
                    bindIfNeeded();
                } catch (Exception e) {
                    Toast.makeText(CameraActivity.this, "Camera error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void applyZoomRatio(float requested) {
        if (camera == null) return;
        androidx.camera.core.ZoomState state = camera.getCameraInfo().getZoomState().getValue();
        if (state == null) return;
        float ratio = Math.max(state.getMinZoomRatio(),
                Math.min(state.getMaxZoomRatio(), requested));
        camera.getCameraControl().setZoomRatio(ratio);
        if (zoomReadout != null) {
            zoomReadout.setText(String.format(java.util.Locale.US, "%.1fx", ratio));
        }
        if (zoomBar != null) {
            float span = state.getMaxZoomRatio() - state.getMinZoomRatio();
            if (span > 0f) {
                // Keep the fader thumb synchronized with pinch zoom.
                zoomBar.setValue((ratio - state.getMinZoomRatio()) / span);
            }
        }
    }

    private void bindIfNeeded() {
        if (provider == null || recipe == null) return;
        boolean wide = RATIO[ratioIdx] > 1.7f;
        String key = (videoMode ? "v" : "p") + (front ? "f" : "b")
                + "r" + ratioIdx + (cinematicMode ? "c" : "n")
                + (videoMode ? (video4k ? "4k" : "fhd") : "")
                + "|recipe=" + recipe.id;
        if (key.equals(boundKey)) return;
        boundKey = key;
        try {
            provider.unbindAll();
            CameraSelector sel = front ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;
            if (!provider.hasCamera(sel)) {
                sel = front ? CameraSelector.DEFAULT_BACK_CAMERA : CameraSelector.DEFAULT_FRONT_CAMERA;
            }
            boolean use169 = videoMode || wide;
            AspectRatioStrategy ars = use169
                    ? AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                    : AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY;
            androidx.camera.core.CameraInfo activeInfo = provider.getCameraInfo(sel);
            boolean videoStabilization = Recorder.getVideoCapabilities(activeInfo).isStabilizationSupported();
            boolean previewStabilization = Preview.getPreviewCapabilities(activeInfo).isStabilizationSupported();
            int targetRotation = previewView.getDisplay() != null
                    ? previewView.getDisplay().getRotation() : Surface.ROTATION_0;
            Preview.Builder previewBuilder = new Preview.Builder()
                    .setTargetRotation(targetRotation)
                    .setResolutionSelector(new ResolutionSelector.Builder().setAspectRatioStrategy(ars).build());
            if (videoMode) previewBuilder.setTargetFrameRate(new Range<>(30, 30));
            if (videoMode && previewStabilization) {
                previewBuilder.setPreviewStabilizationEnabled(true);
            }
            Preview preview = previewBuilder.build();
            previewUseCase = preview;
            preview.setSurfaceProvider(previewView.getSurfaceProvider());

            if (videoMode) {
                // Rear camera defaults to native UHD 4K30. Keep stabilization
                // enabled whenever the active camera advertises support; do not
                // downshift resolution just to chase a generic compatibility limit.
                Quality requested = (video4k && !front) ? Quality.UHD : Quality.FHD;
                Recorder recorder = new Recorder.Builder()
                        // No silent fallback to 1080p: rear UHD must remain UHD.
                        .setQualitySelector(QualitySelector.from(requested))
                        .build();
                videoCapture = new VideoCapture.Builder<>(recorder)
                        .setTargetRotation(targetRotation)
                        .setTargetFrameRate(new Range<>(30, 30))
                        .setVideoStabilizationEnabled(videoStabilization)
                        .build();
                imageCapture = null;
                
            } else {
                // Do not cap stills at 12 MP (4096x3072). Ask CameraX for the
                // largest available sensor JPEG size; it will select the best
                // supported output for the active device/use-case combination.
                Size bound = use169 ? new Size(8192, 4608) : new Size(8192, 6144);
                videoCapture = null;
                imageCapture = new ImageCapture.Builder()
                        .setTargetRotation(targetRotation)
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                        .setJpegQuality(100)
                        .setResolutionSelector(new ResolutionSelector.Builder()
                                .setAspectRatioStrategy(ars)
                                .setResolutionStrategy(new ResolutionStrategy(bound,
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
                                .build())
                        .build();
                
            }
            // Attach one shared 3D LUT to preview and video. If the GPU effect
            // cannot initialize on this device, keep the camera usable without it.
            if (cameraLutEffect != null) {
                try { cameraLutEffect.close(); } catch (Exception ignored) { }
                cameraLutEffect = null;
            }
            UseCaseGroup.Builder group = new UseCaseGroup.Builder().addUseCase(preview);
            if (imageCapture != null) group.addUseCase(imageCapture);
            if (videoCapture != null) group.addUseCase(videoCapture);
            androidx.camera.core.ViewPort vp = previewView.getViewPort();
            if (vp != null) group.setViewPort(vp);
            try {
                // TV Girl is processed on the captured still image. It does not
                // install a GPU LUT effect in the live camera pipeline.
                if (!recipe.tvGirl) {
                    int effectTargets = CameraEffect.PREVIEW
                            | (videoMode ? CameraEffect.VIDEO_CAPTURE : 0);
                    cameraLutEffect = new Media3Effect(this, effectTargets,
                            ContextCompat.getMainExecutor(this),
                            new androidx.core.util.Consumer<Throwable>() {
                                @Override public void accept(Throwable error) {
                                    Toast.makeText(CameraActivity.this,
                                            "Camera filter error: " + error.getMessage(),
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                    cameraLutEffect.setEffects(Collections.singletonList(
                            SingleColorLut.createFromCube(Lut.forRecipe(recipe).toLinearCube())));
                    group.addEffect(cameraLutEffect);
                }
                camera = provider.bindToLifecycle(this, sel, group.build());
            } catch (Exception effectError) {
                if (cameraLutEffect != null) {
                    try { cameraLutEffect.close(); } catch (Exception ignored) { }
                    cameraLutEffect = null;
                }
                UseCaseGroup.Builder fallback = new UseCaseGroup.Builder().addUseCase(preview);
                if (imageCapture != null) fallback.addUseCase(imageCapture);
                if (videoCapture != null) fallback.addUseCase(videoCapture);
                if (vp != null) fallback.setViewPort(vp);
                camera = provider.bindToLifecycle(this, sel, fallback.build());
                Toast.makeText(this, "Filter disabled: " +
                        effectError.getMessage(), Toast.LENGTH_LONG).show();
            }

            exposureLocked = false;
            updateExposureLabel();
            applyExposureLock();
            if (videoMode) {
                applyVideoShutter();
                applyVideoFocusMode();
            }
            // Reset the zoom UI to the active camera's optical/digital baseline.
            if (zoomReadout != null && camera != null) {
                androidx.camera.core.ZoomState zs = camera.getCameraInfo().getZoomState().getValue();
                zoomReadout.setText(String.format(java.util.Locale.US, "%.1fx",
                        zs == null ? 1f : zs.getZoomRatio()));
            }
            if (exposureReadout != null) exposureReadout.setText("0.0 EV");
        } catch (Exception e) {
            boundKey = "";
            Toast.makeText(this, "Camera error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- capture
    private void onShutter() {
        if (provider == null) return;
        if (videoMode) {
            toggleRecording();
        } else {
            takePhoto();
        }
    }

    private void showExposureControl() {
        if (camera == null) return;
        Range<Integer> range = camera.getCameraInfo().getExposureState().getExposureCompensationRange();
        if (range == null || range.getLower() == range.getUpper()) {
            Toast.makeText(this, "Exposure adjustment isn't supported", Toast.LENGTH_SHORT).show();
            return;
        }
        final int min = range.getLower();
        final int max = range.getUpper();
        int current = camera.getCameraInfo().getExposureState().getExposureCompensationIndex();
        final TextView value = new TextView(this);
        value.setTextSize(16);
        value.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 4));
        value.setTextColor(Color.WHITE);
        final SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(current - min);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        box.addView(value);
        box.addView(bar);
        updateExposureText(value, current);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int index = min + progress;
                if (fromUser && camera != null) camera.getCameraControl().setExposureCompensationIndex(index);
                updateExposureText(value, index);
                updateExposureLabel();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        new AlertDialog.Builder(this).setTitle("Exposure").setView(box)
                .setPositiveButton("Done", null)
                .setNeutralButton("Reset", (d, w) -> {
                    if (camera != null) camera.getCameraControl().setExposureCompensationIndex(0);
                    updateExposureLabel();
                }).show();
    }

    private void updateExposureText(TextView v, int index) {
        if (camera == null) return;
        float step = camera.getCameraInfo().getExposureState().getExposureCompensationStep().floatValue();
        v.setText(String.format(java.util.Locale.US, "Exposure  %+.1f EV", index * step));
    }

    private void updateExposureLabel() {
        if (exposureBtn == null || camera == null) return;
        float step = camera.getCameraInfo().getExposureState().getExposureCompensationStep().floatValue();
        int index = camera.getCameraInfo().getExposureState().getExposureCompensationIndex();
        exposureBtn.setText(String.format(java.util.Locale.US, "EV %+.1f", index * step));
    }

    private void toggleExposureLock() {
        if (camera == null) return;
        Boolean supported = Camera2CameraInfo.from(camera.getCameraInfo())
                .getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE);
        if (!Boolean.TRUE.equals(supported)) {
            Toast.makeText(this, "AE lock isn't supported by this camera", Toast.LENGTH_SHORT).show();
            return;
        }
        exposureLocked = !exposureLocked;
        applyExposureLock();
        lockBtn.setText(exposureLocked ? "AE LOCKED" : "AE LOCK");
        lockBtn.setTextColor(exposureLocked ? Ui.GOLD : 0xFF9E9E9E);
    }

    /**
     * Enable every stabilization mode the active camera actually advertises.
     * OIS stabilizes the lens; EIS stabilizes the video stream. Some camera
     * modules expose only one of these, so never send an unsupported mode.
     */
    private void addSupportedVideoStabilization(CaptureRequestOptions.Builder builder) {
        if (camera == null || !videoMode) return;
        try {
            Camera2CameraInfo info = Camera2CameraInfo.from(camera.getCameraInfo());
            int[] videoModes = info.getCameraCharacteristic(
                    CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES);
            if (videoModes != null && containsMode(videoModes,
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON)) {
                builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON);
            }
            int[] opticalModes = info.getCameraCharacteristic(
                    CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION);
            if (opticalModes != null && containsMode(opticalModes,
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON)) {
                builder.setCaptureRequestOption(
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON);
            }
        } catch (Exception ignored) { }
    }

    private boolean containsMode(int[] modes, int wanted) {
        for (int mode : modes) if (mode == wanted) return true;
        return false;
    }

    private void applyExposureLock() {
        if (camera == null) return;
        try {
            CaptureRequestOptions.Builder builder = new CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, exposureLocked);
            addSupportedVideoStabilization(builder);
            Camera2CameraControl.from(camera.getCameraControl())
                    .setCaptureRequestOptions(builder.build());
        } catch (Exception ignored) { }
    }

    /**
     * Prefer continuous-video autofocus in movie modes. A tap on the preview
     * still sets a focus/metering region; continuous AF then keeps adjusting
     * around the selected subject while the clip rolls.
     */
    private void applyVideoFocusMode() {
        if (camera == null || !videoMode) return;
        try {
            Camera2CameraInfo info = Camera2CameraInfo.from(camera.getCameraInfo());
            int[] modes = info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);
            if (modes != null && containsMode(modes, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)) {
                CaptureRequestOptions options = new CaptureRequestOptions.Builder()
                        .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE,
                                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                        .build();
                Camera2CameraControl.from(camera.getCameraControl()).setCaptureRequestOptions(options);
            }
        } catch (Exception ignored) { }
    }

    /** Manual lens focus for deliberate subject selection while recording. */
    private void showManualFocusControl() {
        if (camera == null || !videoMode) return;
        Float minDistance = Camera2CameraInfo.from(camera.getCameraInfo())
                .getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE);
        if (minDistance == null || minDistance <= 0f) {
            Toast.makeText(this, "Manual focus isn't exposed by this camera", Toast.LENGTH_SHORT).show();
            return;
        }
        final Camera2CameraControl control = Camera2CameraControl.from(camera.getCameraControl());
        final TextView value = new TextView(this);
        value.setTextColor(Color.WHITE);
        value.setTextSize(15);
        value.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 4));
        final SeekBar bar = new SeekBar(this);
        bar.setMax(1000);
        bar.setProgress(0);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        box.addView(value);
        box.addView(bar);
        value.setText("Focus: infinity");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float diopters = minDistance * progress / 1000f;
                CaptureRequestOptions opts = new CaptureRequestOptions.Builder()
                        .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                        .setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, diopters)
                        .build();
                control.setCaptureRequestOptions(opts);
                value.setText(progress == 0 ? "Focus: infinity" :
                        String.format(java.util.Locale.US, "Focus: %.2f D", diopters));
                focusBtn.setText(progress == 0 ? "FOCUS ∞" : String.format(java.util.Locale.US, "FOCUS %.1f", diopters));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        new AlertDialog.Builder(this).setTitle("Manual focus").setView(box)
                .setNeutralButton("AUTO FOCUS", (d, w) -> {
                    CaptureRequestOptions opts = new CaptureRequestOptions.Builder()
                            .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE,
                                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO).build();
                    control.setCaptureRequestOptions(opts);
                    focusBtn.setText("FOCUS AUTO");
                })
                .setPositiveButton("Done", null).show();
    }

    private void showVideoExposureSettings() {
        if (!videoMode || camera == null) return;
        final String[] choices = {"Auto", "1/30", "1/48", "1/50", "1/60", "1/100", "1/120"};
        final int selected = shutterIndex < 0 ? 0 : shutterIndex + 1;
        new AlertDialog.Builder(this).setTitle("Video shutter speed")
                .setSingleChoiceItems(choices, selected, (dialog, which) -> {
                    shutterIndex = which == 0 ? -1 : which - 1;
                    dialog.dismiss();
                    if (shutterIndex < 0) {
                        applyVideoShutter();
                    } else {
                        showVideoIsoSettings();
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void showVideoIsoSettings() {
        final String[] choices = {"ISO 100", "ISO 200", "ISO 400", "ISO 800", "ISO 1600"};
        new AlertDialog.Builder(this).setTitle("Video ISO")
                .setSingleChoiceItems(choices, isoIndex, (dialog, which) -> {
                    isoIndex = which;
                    dialog.dismiss();
                    applyVideoShutter();
                })
                .setNegativeButton("Cancel", (dialog, which) -> applyVideoShutter()).show();
    }

    private void applyVideoShutter() {
        if (camera == null || !videoMode) return;
        try {
            Camera2CameraControl control = Camera2CameraControl.from(camera.getCameraControl());
            CaptureRequestOptions.Builder b = new CaptureRequestOptions.Builder();
            addSupportedVideoStabilization(b);
            b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, exposureLocked);
            if (shutterIndex < 0) {
                b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON);
                shutterSpeedBtn.setText("SHUTTER AUTO");
            } else {
                Range<Long> exposureRange = Camera2CameraInfo.from(camera.getCameraInfo())
                        .getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE);
                Range<Integer> isoRange = Camera2CameraInfo.from(camera.getCameraInfo())
                        .getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE);
                if (exposureRange == null || isoRange == null) {
                    shutterIndex = -1;
                    Toast.makeText(this, "Manual shutter isn't supported", Toast.LENGTH_SHORT).show();
                    return;
                }
                long exposureNs = 1_000_000_000L / SHUTTER_DENOMINATORS[shutterIndex];
                exposureNs = Math.max(exposureRange.getLower(), Math.min(exposureRange.getUpper(), exposureNs));
                int iso = Math.max(isoRange.getLower(), Math.min(isoRange.getUpper(), ISO_VALUES[isoIndex]));
                b.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF);
                b.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposureNs);
                b.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso);
                shutterSpeedBtn.setText("1/" + SHUTTER_DENOMINATORS[shutterIndex] + "  ISO " + iso);
            }
            control.setCaptureRequestOptions(b.build());
        } catch (Exception e) {
            shutterIndex = -1;
            shutterSpeedBtn.setText("SHUTTER AUTO");
            Toast.makeText(this, "Couldn't apply manual shutter", Toast.LENGTH_SHORT).show();
        }
    }

    private void takePhoto() {
        if (imageCapture == null) return;
        flashView.setAlpha(0.7f);
        flashView.animate().alpha(0f).setDuration(160).start();
        final Recipe r = recipe;
        final float ratio = RATIO[ratioIdx];
        final boolean fr = frameOn, dt = dateOn;
        final Context app = getApplicationContext();
        imageCapture.takePicture(worker, new ImageCapture.OnImageCapturedCallback() {
            @Override public void onCaptureSuccess(ImageProxy image) {
                byte[] bytes;
                int rot;
                try {
                    ByteBuffer buf = image.getPlanes()[0].getBuffer();
                    bytes = new byte[buf.remaining()];
                    buf.get(bytes);
                    rot = image.getImageInfo().getRotationDegrees();
                } finally {
                    image.close();
                }
                try {
                    PhotoProcessor.process(app, bytes, rot, r, ratio, fr, dt, front);
                    toast("Saved");
                } catch (Throwable t) {
                    toast("Save failed: " + t.getMessage());
                }
            }

            @Override public void onError(ImageCaptureException e) {
                toast("Capture failed: " + e.getMessage());
            }
        });
    }

    private void toast(final String s) {
        runOnUiThread(new Runnable() {
            @Override public void run() { Toast.makeText(CameraActivity.this, s, Toast.LENGTH_SHORT).show(); }
        });
    }

    private void toggleRecording() {
        if (recipe != null && recipe.tvGirl) {
            if (videoMode) toast("TV Girl currently works on still photos only.");
            return;
        }
        if (recording != null) {
            recording.stop();
            return;
        }
        if (videoCapture == null || processingVideo) return;
        final File tmp = new File(getCacheDir(), "rec_" + System.currentTimeMillis() + ".mp4");
        PendingRecording pr = videoCapture.getOutput().prepareRecording(this, new FileOutputOptions.Builder(tmp).build());
        if (hasPerm(Manifest.permission.RECORD_AUDIO)) pr = pr.withAudioEnabled();
        final Recipe r = recipe;
        final float ratio = RATIO[ratioIdx];
        final boolean recordingPortrait = previewView.getDisplay() == null
                ? isPortraitUi()
                : (previewView.getDisplay().getRotation() == Surface.ROTATION_0
                    || previewView.getDisplay().getRotation() == Surface.ROTATION_180);
        shutter.setRecording(true);
        timerTv.setText("REC 00:00");
        timerTv.setVisibility(View.VISIBLE);
        recording = pr.start(ContextCompat.getMainExecutor(this), new androidx.core.util.Consumer<VideoRecordEvent>() {
            @Override public void accept(VideoRecordEvent ev) {
                if (ev instanceof VideoRecordEvent.Status) {
                    long sec = ((VideoRecordEvent.Status) ev).getRecordingStats().getRecordedDurationNanos() / 1000000000L;
                    timerTv.setText(String.format(java.util.Locale.US, "REC %02d:%02d", sec / 60, sec % 60));
                } else if (ev instanceof VideoRecordEvent.Finalize) {
                    VideoRecordEvent.Finalize fin = (VideoRecordEvent.Finalize) ev;
                    recording = null;
                    shutter.setRecording(false);
                    timerTv.setVisibility(View.GONE);
                    if (fin.hasError()) {
                        tmp.delete();
                        Toast.makeText(CameraActivity.this, "Recording failed", Toast.LENGTH_SHORT).show();
                    } else {
                        processingVideo = true;
                        busyTv.setVisibility(View.VISIBLE);
                        VideoProcessor.process(getApplicationContext(), tmp, r, ratio, cinematicMode, recordingPortrait, new VideoProcessor.Done() {
                            @Override public void onDone(boolean ok, String msg) {
                                processingVideo = false;
                                busyTv.setVisibility(View.GONE);
                                Toast.makeText(CameraActivity.this, msg, Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }
            }
        });
    }

    /** Draws real black matte outside the selected aspect ratio in the live preview. */
    static final class RatioOverlay extends View {
        private final Paint matte = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float targetRatio = 9f / 16f;
        RatioOverlay(Context c) { super(c); setWillNotDraw(false); matte.setColor(Color.BLACK); }
        void setTargetRatio(float ratio) {
            if (ratio > 0f) targetRatio = ratio;
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0 || targetRatio <= 0) return;
            float boxRatio = w / h;
            float fw, fh;
            if (boxRatio > targetRatio) {
                fh = h;
                fw = h * targetRatio;
            } else {
                fw = w;
                fh = w / targetRatio;
            }
            float left = (w - fw) / 2f, top = (h - fh) / 2f;
            canvas.drawRect(0, 0, w, top, matte);
            canvas.drawRect(0, top + fh, w, h, matte);
            canvas.drawRect(0, top, left, top + fh, matte);
            canvas.drawRect(left + fw, top, w, top + fh, matte);
        }
    }

    /** Touch-driven vertical fader. Values run from bottom (0) to top (1). */
    static final class VerticalControlBar extends View {
        interface Listener { void onValue(float value); }
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String label;
        private Listener listener;
        private float value = 0.0f;
        VerticalControlBar(Context c, String label) { super(c); this.label = label; setLayerType(View.LAYER_TYPE_SOFTWARE, null); }
        void setListener(Listener l) { listener = l; }
        void setValue(float next) {
            value = Math.max(0f, Math.min(1f, next));
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f, top = Ui.dp(getContext(), 16), bottom = getHeight() - Ui.dp(getContext(), 16);
            paint.setColor(0x99000000); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Ui.dp(getContext(), 5));
            canvas.drawLine(cx, top, cx, bottom, paint);
            paint.setColor(0xCCFFFFFF); paint.setStrokeWidth(Ui.dp(getContext(), 2));
            canvas.drawLine(cx, top, cx, bottom, paint);
            float y = bottom - value * (bottom - top);
            paint.setStyle(Paint.Style.FILL); paint.setColor(Ui.GOLD);
            canvas.drawCircle(cx, y, Ui.dp(getContext(), 9), paint);
        }
        private void update(float y) {
            float top = Ui.dp(getContext(), 16), bottom = getHeight() - Ui.dp(getContext(), 16);
            value = Math.max(0f, Math.min(1f, (bottom - y) / Math.max(1f, bottom - top)));
            invalidate();
            if (listener != null) listener.onValue(value);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE) {
                update(e.getY()); return true;
            }
            return e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL;
        }
    }

    // ---------------------------------------------------------------- shutter button
    static final class ShutterView extends View {
        private boolean video, rec;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        ShutterView(Context c) { super(c); }

        void setVideo(boolean v) { video = v; invalidate(); }
        void setRecording(boolean r) { rec = r; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float stroke = w * 0.06f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(stroke);
            p.setColor(Color.WHITE);
            c.drawCircle(cx, cy, w / 2f - stroke, p);
            p.setStyle(Paint.Style.FILL);
            if (rec) {
                p.setColor(0xFFE53935);
                float s = w * 0.17f;
                c.drawRoundRect(cx - s, cy - s, cx + s, cy + s, s * 0.3f, s * 0.3f, p);
            } else {
                p.setColor(video ? 0xFFE53935 : Color.WHITE);
                c.drawCircle(cx, cy, w / 2f - stroke * 3f, p);
            }
        }
    }
}
