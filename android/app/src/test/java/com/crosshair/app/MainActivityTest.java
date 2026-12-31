package com.crosshair.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Application;
import android.app.Notification;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowSettings;

import java.time.Duration;

/**
 * Headless Android runtime checks. Robolectric's legacy graphics mode is used
 * deliberately so these tests stay portable to Windows, macOS and Linux; they
 * verify UI inflation and component wiring rather than rendered pixels.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
public final class MainActivityTest {

    private Application application;

    @Before
    public void setUp() {
        application = RuntimeEnvironment.getApplication();
        new CrosshairPrefs(application).resetToDefaults();
        shadowOf(application).clearStartedServices();
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        ShadowSettings.setCanDrawOverlays(false);
    }

    @After
    public void tearDown() {
        ShadowSettings.setCanDrawOverlays(false);
    }

    @Test
    public void screenInflatesWithMovePadAndPermissionPrompt() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();

        assertNotNull(activity.findViewById(R.id.moveUpButton));
        assertNotNull(activity.findViewById(R.id.moveDownButton));
        assertNotNull(activity.findViewById(R.id.moveLeftButton));
        assertNotNull(activity.findViewById(R.id.moveRightButton));
        assertNotNull(activity.findViewById(R.id.recenterButton));

        assertTrue(activity.findViewById(R.id.moveUpButton).isEnabled());
        assertTrue(activity.findViewById(R.id.moveDownButton).isEnabled());
        assertTrue(activity.findViewById(R.id.moveLeftButton).isEnabled());
        assertTrue(activity.findViewById(R.id.moveRightButton).isEnabled());
        assertFalse("At the default centre there is nothing to reset",
                activity.findViewById(R.id.recenterButton).isEnabled());
        assertNotNull(activity.findViewById(R.id.thicknessMinusButton));
        assertNotNull(activity.findViewById(R.id.thicknessPlusButton));
        assertNotNull(activity.findViewById(R.id.lengthMinusButton));
        assertNotNull(activity.findViewById(R.id.lengthPlusButton));
        assertTrue(activity.findViewById(R.id.thicknessMinusButton).isEnabled());
        assertTrue(activity.findViewById(R.id.thicknessPlusButton).isEnabled());
        assertTrue(activity.findViewById(R.id.lengthMinusButton).isEnabled());
        assertTrue(activity.findViewById(R.id.lengthPlusButton).isEnabled());

        assertEquals(activity.getString(R.string.status_permission),
                ((TextView) activity.findViewById(R.id.statusPill)).getText().toString());
        assertEquals(activity.getString(R.string.action_grant),
                ((MaterialButton) activity.findViewById(R.id.overlayButton)).getText().toString());

        controller.pause().stop().destroy();
    }

    @Test
    public void directionButtonsMoveAndCenterResets() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        CrosshairPrefs prefs = new CrosshairPrefs(application);

        activity.findViewById(R.id.moveRightButton).performClick();
        activity.findViewById(R.id.moveRightButton).performClick();
        assertEquals(2f, prefs.getOffsetXDp(), 0.001f);
        assertEquals(0f, prefs.getOffsetYDp(), 0.001f);
        assertTrue(activity.findViewById(R.id.recenterButton).isEnabled());

        activity.findViewById(R.id.moveUpButton).performClick();
        assertEquals(-1f, prefs.getOffsetYDp(), 0.001f);

        activity.findViewById(R.id.moveLeftButton).performClick();
        assertEquals(1f, prefs.getOffsetXDp(), 0.001f);

        activity.findViewById(R.id.recenterButton).performClick();
        assertEquals(0f, prefs.getOffsetXDp(), 0.001f);
        assertEquals(0f, prefs.getOffsetYDp(), 0.001f);
        assertFalse(activity.findViewById(R.id.recenterButton).isEnabled());

        controller.pause().stop().destroy();
    }

    @Test
    public void movementButtonsDisableAtTheirLimits() {
        CrosshairPrefs prefs = new CrosshairPrefs(application);
        prefs.setOffsetsDp(CrosshairPrefs.MIN_OFFSET_X_DP, CrosshairPrefs.MAX_OFFSET_Y_DP);

        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();

        assertFalse(activity.findViewById(R.id.moveLeftButton).isEnabled());
        assertTrue(activity.findViewById(R.id.moveRightButton).isEnabled());
        assertTrue(activity.findViewById(R.id.moveUpButton).isEnabled());
        assertFalse(activity.findViewById(R.id.moveDownButton).isEnabled());
        assertTrue(activity.findViewById(R.id.recenterButton).isEnabled());

        controller.pause().stop().destroy();
    }

    @Test
    public void shapeButtonsAdjustThicknessAndLength() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        CrosshairPrefs prefs = new CrosshairPrefs(application);

        activity.findViewById(R.id.thicknessPlusButton).performClick();
        activity.findViewById(R.id.thicknessPlusButton).performClick();
        assertEquals(4f, prefs.getThicknessDp(), 0.001f);
        activity.findViewById(R.id.thicknessMinusButton).performClick();
        assertEquals(3f, prefs.getThicknessDp(), 0.001f);

        activity.findViewById(R.id.lengthPlusButton).performClick();
        activity.findViewById(R.id.lengthPlusButton).performClick();
        assertEquals(30f, prefs.getArmLengthDp(), 0.001f);
        activity.findViewById(R.id.lengthMinusButton).performClick();
        assertEquals(29f, prefs.getArmLengthDp(), 0.001f);

        controller.pause().stop().destroy();
    }

    @Test
    public void shapeButtonsDisableAtTheirLimits() {
        CrosshairPrefs prefs = new CrosshairPrefs(application);
        prefs.setThicknessDp(CrosshairPrefs.MIN_THICKNESS_DP);
        prefs.setArmLengthDp(CrosshairPrefs.MAX_ARM_LENGTH_DP);

        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();

        assertFalse(activity.findViewById(R.id.thicknessMinusButton).isEnabled());
        assertTrue(activity.findViewById(R.id.thicknessPlusButton).isEnabled());
        assertTrue(activity.findViewById(R.id.lengthMinusButton).isEnabled());
        assertFalse(activity.findViewById(R.id.lengthPlusButton).isEnabled());

        controller.pause().stop().destroy();
    }

    @Test
    public void holdingDirectionRepeatsThenStopsOnRelease() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ImageButton rightButton = activity.findViewById(R.id.moveRightButton);
        CrosshairPrefs prefs = new CrosshairPrefs(application);

        long downTime = SystemClock.uptimeMillis();
        dispatchTouch(rightButton, downTime, MotionEvent.ACTION_DOWN);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(480L));

        int afterHold = Math.round(prefs.getOffsetXDp());
        assertTrue("Holding should move more than once", afterHold > 1);
        assertTrue("Holding should not jump straight to the limit", afterHold < 50);

        dispatchTouch(rightButton, downTime, MotionEvent.ACTION_UP);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(480L));
        assertEquals("Release must stop the repeat timer",
                afterHold, Math.round(prefs.getOffsetXDp()));

        controller.pause().stop().destroy();
    }

    @Test
    public void rotationKeepsOffsetsAndControlsRemainUsable() {
        CrosshairPrefs prefs = new CrosshairPrefs(application);
        prefs.setOffsetsDp(-1f, -1f);
        prefs.setArmLengthDp(18f);
        prefs.setThicknessDp(1f);

        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity before = controller.get();
        Configuration rotated =
                new Configuration(before.getResources().getConfiguration());
        rotated.orientation = rotated.orientation == Configuration.ORIENTATION_LANDSCAPE
                ? Configuration.ORIENTATION_PORTRAIT
                : Configuration.ORIENTATION_LANDSCAPE;

        controller.configurationChange(rotated);
        MainActivity after = controller.get();
        assertNotSame("Rotation should recreate the settings Activity", before, after);

        assertEquals("Horizontal offset must survive rotation",
                -1f, prefs.getOffsetXDp(), 0.001f);
        assertEquals("Vertical offset must survive rotation",
                -1f, prefs.getOffsetYDp(), 0.001f);
        assertEquals("Rotation must not reset the saved arm length",
                18f, prefs.getArmLengthDp(), 0.001f);
        assertEquals("Rotation must not reset the saved thickness",
                1f, prefs.getThicknessDp(), 0.001f);
        assertTrue(after.findViewById(R.id.recenterButton).isEnabled());

        after.findViewById(R.id.thicknessPlusButton).performClick();
        assertEquals(2f, prefs.getThicknessDp(), 0.001f);
        after.findViewById(R.id.lengthPlusButton).performClick();
        assertEquals(19f, prefs.getArmLengthDp(), 0.001f);

        after.findViewById(R.id.moveRightButton).performClick();
        assertEquals(0f, prefs.getOffsetXDp(), 0.001f);
        assertEquals(-1f, prefs.getOffsetYDp(), 0.001f);

        after.findViewById(R.id.moveUpButton).performClick();
        assertEquals(-2f, prefs.getOffsetYDp(), 0.001f);

        after.findViewById(R.id.recenterButton).performClick();
        assertEquals(0f, prefs.getOffsetXDp(), 0.001f);
        assertEquals(0f, prefs.getOffsetYDp(), 0.001f);

        controller.pause().stop().destroy();
    }

    @Test
    public void overlayButtonOpensSystemPermissionScreenWhenMissing() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();

        activity.findViewById(R.id.overlayButton).performClick();

        Intent settingsIntent = shadowOf(activity).getNextStartedActivity();
        assertNotNull("Expected the overlay permission screen to open", settingsIntent);
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, settingsIntent.getAction());
        assertEquals("package:" + activity.getPackageName(),
                settingsIntent.getDataString());

        controller.pause().stop().destroy();
    }

    @Test
    public void overlayButtonStartsServiceWhenPermissionIsGranted() {
        ShadowSettings.setCanDrawOverlays(true);
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();

        MaterialButton button = activity.findViewById(R.id.overlayButton);
        assertEquals(activity.getString(R.string.action_start), button.getText().toString());

        button.performClick();

        Intent serviceIntent = shadowOf(application).getNextStartedService();
        assertNotNull("Expected the overlay service to be started", serviceIntent);
        assertEquals(CrosshairService.class.getName(),
                serviceIntent.getComponent().getClassName());

        controller.pause().stop().destroy();
    }

    @Test
    public void foregroundServiceAddsOverlayAndStopsCleanly() {
        ShadowSettings.setCanDrawOverlays(true);
        ServiceController<CrosshairService> controller =
                Robolectric.buildService(CrosshairService.class).create();
        CrosshairService service = controller.get();
        try {
            controller.startCommand(0, 1);

            assertTrue(CrosshairService.isRunning());
            Notification notification = shadowOf(service).getLastForegroundNotification();
            assertNotNull("Expected an ongoing foreground notification", notification);
            assertEquals("crosshair_overlay", notification.getChannelId());
        } finally {
            controller.destroy();
        }
        assertFalse(CrosshairService.isRunning());
    }

    private static void dispatchTouch(View view, long downTime, int action) {
        MotionEvent event = MotionEvent.obtain(
                downTime, SystemClock.uptimeMillis(), action, 10f, 10f, 0);
        try {
            view.dispatchTouchEvent(event);
        } finally {
            event.recycle();
        }
    }
}
