package com.recipecam.app;

import android.Manifest;
import android.content.pm.ActivityInfo;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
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

        scenario.onActivity(activity -> activity.setRequestedOrientation(
                ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE));
        Thread.sleep(900);
        onView(withContentDescription("Take photo")).check(matches(isDisplayed()));
        onView(withContentDescription("Open recipes")).check(matches(isDisplayed()));
        onView(withContentDescription("Open gallery")).check(matches(isDisplayed()));

        scenario.onActivity(activity -> activity.setRequestedOrientation(
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
        Thread.sleep(900);
        onView(withContentDescription("Take photo")).check(matches(isDisplayed()));

        onView(withContentDescription("Open recipes")).perform(click());
        onView(withText("APPLY")).check(matches(isDisplayed()));
        scenario.close();
    }

    @Test public void galleryOpensWithoutBlockingCameraActivity() {
        ActivityScenario<CameraActivity> scenario = ActivityScenario.launch(CameraActivity.class);
        onView(withContentDescription("Open gallery")).perform(click());
        onView(withText("RecipeCam Media")).check(matches(isDisplayed()));
        scenario.close();
    }
}
