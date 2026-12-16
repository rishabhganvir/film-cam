package com.recipecam.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.view.ViewGroup;
import android.database.Cursor;
import android.provider.MediaStore;
import java.lang.reflect.Field;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.GrantPermissionRule;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class CameraUiSmokeTest {
    @Rule public GrantPermissionRule permissions = GrantPermissionRule.grant(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
    );

    @Test public void cameraControlsSurvivePortraitAndBothLandscapeDirections() throws Exception {
        ActivityScenario<CameraActivity> scenario = ActivityScenario.launch(CameraActivity.class);
        onView(withContentDescription("Take photo")).check(matches(isDisplayed()));
        onView(withContentDescription("Open recipes")).check(matches(isDisplayed()));
        onView(withContentDescription("Open gallery")).check(matches(isDisplayed()));
        onView(withContentDescription("Switch camera")).check(matches(isDisplayed()));

        scenario.onActivity(activity -> activity.setRequestedOrientation(
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));
        Thread.sleep(900);
        onView(withContentDescription("Take photo")).check(matches(isDisplayed()));
        onView(withContentDescription("Open recipes")).check(matches(isDisplayed()));
        onView(withContentDescription("Open gallery")).check(matches(isDisplayed()));
        onView(withContentDescription("Switch camera")).check(matches(isDisplayed()));
        assertSide(scenario, "Open recipes", true);
        assertSide(scenario, "Take photo", false);

        scenario.onActivity(activity -> activity.setRequestedOrientation(
                ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE));
        Thread.sleep(900);
        onView(withContentDescription("Take photo")).check(matches(isDisplayed()));
        onView(withContentDescription("Open recipes")).check(matches(isDisplayed()));
        onView(withContentDescription("Open gallery")).check(matches(isDisplayed()));
        assertSide(scenario, "Open recipes", false);
        assertSide(scenario, "Take photo", true);

        scenario.onActivity(activity -> activity.setRequestedOrientation(
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
        Thread.sleep(900);
        onView(withContentDescription("Take photo")).check(matches(isDisplayed()));

        onView(withContentDescription("Open recipes")).perform(click());
        onView(withText("APPLY")).check(matches(isDisplayed()));
        scenario.close();
    }

    @Test public void standardRecipeAttachesPreviewLutInPhotoMode() throws Exception {
        android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Prefs.setRecipeId(context, "classic_chrome");
        ActivityScenario<CameraActivity> scenario = ActivityScenario.launch(CameraActivity.class);
        try {
            Thread.sleep(4000);
            scenario.onActivity(activity -> {
                try {
                    Field effect = CameraActivity.class.getDeclaredField("cameraLutEffect");
                    effect.setAccessible(true);
                    assertNotNull("photo-mode preview LUT was not attached", effect.get(activity));
                } catch (Exception e) {
                    throw new AssertionError("could not inspect camera preview filter", e);
                }
            });
        } finally {
            scenario.close();
            Prefs.setRecipeId(context, "classic_chrome");
        }
    }

    @Test public void tvGirlPhotoRunsThroughSegmentationAndSaves() throws Exception {
        android.content.Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Prefs.setRecipeId(context, "tv_girl");
        int before = countRecipeCamPhotos(context);
        ActivityScenario<CameraActivity> scenario = ActivityScenario.launch(CameraActivity.class);
        try {
            Thread.sleep(4000);
            onView(withContentDescription("Take photo")).perform(click());
            long deadline = System.currentTimeMillis() + 90000;
            while (System.currentTimeMillis() < deadline
                    && countRecipeCamPhotos(context) <= before) {
                Thread.sleep(500);
            }
            assertTrue("TV Girl capture did not save; segmentation/capture pipeline failed",
                    countRecipeCamPhotos(context) > before);
        } finally {
            scenario.close();
            Prefs.setRecipeId(context, "classic_chrome");
        }
    }

    private static int countRecipeCamPhotos(android.content.Context context) {
        int count = 0;
        String[] projection = {MediaStore.Images.Media.DISPLAY_NAME};
        try (Cursor cursor = context.getContentResolver().query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection,
                null, null, MediaStore.Images.Media.DATE_ADDED + " DESC")) {
            if (cursor != null) {
                int nameColumn = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME);
                while (cursor.moveToNext()) {
                    String name = cursor.getString(nameColumn);
                    if (name != null && name.startsWith("RC_")) count++;
                }
            }
        } catch (Exception ignored) { }
        return count;
    }

    private static View findByDescription(View view, String description) {
        if (description.equals(view.getContentDescription())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findByDescription(group.getChildAt(i), description);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void assertSide(ActivityScenario<CameraActivity> scenario,
                                   String description, boolean rightSide) {
        scenario.onActivity(activity -> {
            View target = findByDescription(
                    activity.getWindow().getDecorView(), description);
            assertNotNull("missing control: " + description, target);
            int[] location = new int[2];
            target.getLocationOnScreen(location);
            float centerX = location[0] + target.getWidth() / 2f;
            float screenCenter = activity.getResources().getDisplayMetrics().widthPixels / 2f;
            if (rightSide) assertTrue(description + " should stay on right edge",
                    centerX > screenCenter);
            else assertTrue(description + " should stay on left edge",
                    centerX < screenCenter);
        });
    }


    @Test public void zoomControllerTracksCameraZoomRange() throws Exception {
        ActivityScenario<CameraActivity> scenario = ActivityScenario.launch(CameraActivity.class);
        try {
            Thread.sleep(3500);
            scenario.onActivity(activity -> {
                try {
                    Field cameraField = CameraActivity.class.getDeclaredField("camera");
                    cameraField.setAccessible(true);
                    androidx.camera.core.Camera camera =
                            (androidx.camera.core.Camera) cameraField.get(activity);
                    assertNotNull("camera did not bind", camera);
                    androidx.camera.core.ZoomState state =
                            camera.getCameraInfo().getZoomState().getValue();
                    assertNotNull("camera zoom state unavailable", state);
                    assertTrue("invalid camera zoom range",
                            state.getMaxZoomRatio() >= state.getMinZoomRatio());
                    Field readoutField = CameraActivity.class.getDeclaredField("zoomReadout");
                    readoutField.setAccessible(true);
                    assertNotNull("zoom readout missing", readoutField.get(activity));
                    if (state.getMaxZoomRatio() > state.getMinZoomRatio()) {
                        float target = Math.min(state.getMaxZoomRatio(),
                                Math.max(state.getMinZoomRatio(), 2f));
                        java.lang.reflect.Method apply = CameraActivity.class
                                .getDeclaredMethod("applyZoomRatio", float.class);
                        apply.setAccessible(true);
                        apply.invoke(activity, target);
                    }
                } catch (Exception e) {
                    throw new AssertionError("zoom controls failed", e);
                }
            });
        } finally {
            scenario.close();
        }
    }

    @Test(timeout = 120000)
    public void galleryOpensWithoutBlockingCameraActivity() throws Exception {
        android.app.Instrumentation instrumentation =
                InstrumentationRegistry.getInstrumentation();
        android.app.Instrumentation.ActivityMonitor monitor =
                instrumentation.addMonitor(MediaViewerActivity.class.getName(), null, false);
        Activity camera = null;
        Activity gallery = null;
        try {
            Intent launch = new Intent(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(),
                    CameraActivity.class);
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            camera = instrumentation.startActivitySync(launch);
            assertNotNull("camera activity did not launch", camera);
            final Activity cameraActivity = camera;
            instrumentation.runOnMainSync(() -> {
                try {
                    java.lang.reflect.Field field =
                            CameraActivity.class.getDeclaredField("galleryBtn");
                    field.setAccessible(true);
                    ((View) field.get(cameraActivity)).performClick();
                } catch (Exception e) {
                    throw new AssertionError("gallery button could not be activated", e);
                }
            });
            gallery = instrumentation.waitForMonitorWithTimeout(monitor, 15000);
            assertNotNull("gallery activity was not launched", gallery);
            final Activity opened = gallery;
            instrumentation.runOnMainSync(() -> assertNotNull(
                    "gallery screen title missing",
                    findText(opened.getWindow().getDecorView(), "RecipeCam Media")));
        } finally {
            instrumentation.removeMonitor(monitor);
            final Activity closeGallery = gallery;
            final Activity closeCamera = camera;
            instrumentation.runOnMainSync(() -> {
                if (closeGallery != null) closeGallery.finish();
                if (closeCamera != null) closeCamera.finish();
            });
        }
    }

    private static View findText(View view, String expected) {
        if (view instanceof TextView
                && expected.contentEquals(((TextView) view).getText())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findText(group.getChildAt(i), expected);
                if (found != null) return found;
            }
        }
        return null;
    }
}
