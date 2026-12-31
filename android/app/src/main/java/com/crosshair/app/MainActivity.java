package com.crosshair.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.button.MaterialButton;

/**
 * The single settings screen. The floating crosshair itself is owned by
 * CrosshairService, so it remains visible while these controls are used.
 */
public final class MainActivity extends AppCompatActivity {

    private static final int REQUEST_NOTIFICATIONS = 4102;

    private static final String STATE_WAITING_FOR_OVERLAY = "waiting_for_overlay";
    private static final String STATE_START_AFTER_NOTIFICATION = "start_after_notification";

    private static final long ADJUST_REPEAT_START_DELAY_MS = 260L;
    private static final long ADJUST_REPEAT_INTERVAL_MS = 55L;

    private CrosshairPrefs prefs;
    private PreviewView previewView;
    private TextView statusPill;
    private TextView overlayState;
    private MaterialButton overlayButton;

    private ImageButton moveUpButton;
    private ImageButton moveDownButton;
    private ImageButton moveLeftButton;
    private ImageButton moveRightButton;
    private ImageButton recenterButton;
    private ImageButton thicknessMinusButton;
    private ImageButton thicknessPlusButton;
    private ImageButton lengthMinusButton;
    private ImageButton lengthPlusButton;

    /** One adjustment step; returns whether another step in the same direction is possible. */
    private interface RepeatStep {
        boolean apply();
    }

    private final Handler repeatHandler = new Handler(Looper.getMainLooper());
    private boolean repeating;
    private RepeatStep repeatStep;

    private final Runnable repeatStepRunnable = new Runnable() {
        @Override
        public void run() {
            if (!repeating || repeatStep == null) {
                return;
            }
            if (repeatStep.apply()) {
                repeatHandler.postDelayed(this, ADJUST_REPEAT_INTERVAL_MS);
            } else {
                stopRepeating();
            }
        }
    };

    private boolean waitingForOverlayPermission;
    private boolean startAfterNotificationResult;
    private boolean receiverRegistered;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String error = intent.getStringExtra(CrosshairService.EXTRA_ERROR);
            if (error != null) {
                Toast.makeText(MainActivity.this, error, Toast.LENGTH_SHORT).show();
            }
            refreshUi();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (savedInstanceState != null) {
            waitingForOverlayPermission =
                    savedInstanceState.getBoolean(STATE_WAITING_FOR_OVERLAY, false);
            startAfterNotificationResult =
                    savedInstanceState.getBoolean(STATE_START_AFTER_NOTIFICATION, false);
        }

        configureEdgeToEdge();
        setContentView(R.layout.activity_main);

        prefs = new CrosshairPrefs(this);
        bindViews();
        applySystemBarInsets();
        setUpControls();
        syncPreview();
        refreshUi();
    }

    @SuppressWarnings("deprecation")
    private void configureEdgeToEdge() {
        Window window = getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(ContextCompat.getColor(this, R.color.surface));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setNavigationBarContrastEnforced(false);
        }

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        controller.setAppearanceLightStatusBars(true);
        controller.setAppearanceLightNavigationBars(true);
    }

    private void bindViews() {
        previewView = findViewById(R.id.previewView);
        findViewById(R.id.previewCard).setClipToOutline(true);
        statusPill = findViewById(R.id.statusPill);
        overlayState = findViewById(R.id.overlayState);
        overlayButton = findViewById(R.id.overlayButton);
    }

    private void applySystemBarInsets() {
        View root = findViewById(R.id.root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
            );
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void setUpControls() {
        moveUpButton = findViewById(R.id.moveUpButton);
        moveDownButton = findViewById(R.id.moveDownButton);
        moveLeftButton = findViewById(R.id.moveLeftButton);
        moveRightButton = findViewById(R.id.moveRightButton);
        recenterButton = findViewById(R.id.recenterButton);
        thicknessMinusButton = findViewById(R.id.thicknessMinusButton);
        thicknessPlusButton = findViewById(R.id.thicknessPlusButton);
        lengthMinusButton = findViewById(R.id.lengthMinusButton);
        lengthPlusButton = findViewById(R.id.lengthPlusButton);

        bindDirectionalButton(moveUpButton, 0, -1);
        bindDirectionalButton(moveDownButton, 0, 1);
        bindDirectionalButton(moveLeftButton, -1, 0);
        bindDirectionalButton(moveRightButton, 1, 0);
        bindThicknessButton(thicknessMinusButton, -1);
        bindThicknessButton(thicknessPlusButton, 1);
        bindArmLengthButton(lengthMinusButton, -1);
        bindArmLengthButton(lengthPlusButton, 1);

        recenterButton.setOnClickListener(view -> {
            stopRepeating();
            if (resetCrosshairPosition()) {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                Toast.makeText(this, R.string.reset_done, Toast.LENGTH_SHORT).show();
            }
        });

        overlayButton.setOnClickListener(view -> onOverlayButtonClicked());
        updateAdjustmentControls();
    }

    private void bindDirectionalButton(ImageButton button, int dx, int dy) {
        bindRepeatingButton(
                button,
                () -> moveCrosshair(dx, dy),
                () -> {
                    moveCrosshair(dx, dy);
                    return canMoveFurther(dx, dy);
                }
        );
    }

    private void bindThicknessButton(ImageButton button, int delta) {
        bindRepeatingButton(
                button,
                () -> adjustThickness(delta),
                () -> {
                    adjustThickness(delta);
                    return canAdjustThickness(delta);
                }
        );
    }

    private void bindArmLengthButton(ImageButton button, int delta) {
        bindRepeatingButton(
                button,
                () -> adjustArmLength(delta),
                () -> {
                    adjustArmLength(delta);
                    return canAdjustArmLength(delta);
                }
        );
    }

    /**
     * A quick tap adjusts once. Holding starts a repeat timer after the normal
     * long-press delay and keeps adjusting until release or the limit. The
     * click listener is kept for accessibility services, which invoke
     * performClick() instead of physical touch events.
     */
    @SuppressLint("ClickableViewAccessibility")
    private void bindRepeatingButton(ImageButton button, Runnable clickStep, RepeatStep holdStep) {
        button.setOnClickListener(v -> {
            clickStep.run();
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        });
        button.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.setPressed(true);
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    if (holdStep.apply()) {
                        startRepeating(holdStep);
                    } else {
                        stopRepeating();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.setPressed(false);
                    stopRepeating();
                    return true;
                default:
                    return true;
            }
        });
    }

    private boolean moveCrosshair(int dx, int dy) {
        float currentX = prefs.getOffsetXDp();
        float currentY = prefs.getOffsetYDp();
        float nextX = CrosshairMath.clamp(
                currentX + dx, CrosshairPrefs.MIN_OFFSET_X_DP, CrosshairPrefs.MAX_OFFSET_X_DP);
        float nextY = CrosshairMath.clamp(
                currentY + dy, CrosshairPrefs.MIN_OFFSET_Y_DP, CrosshairPrefs.MAX_OFFSET_Y_DP);

        if (Math.abs(nextX - currentX) < 0.001f && Math.abs(nextY - currentY) < 0.001f) {
            return false;
        }

        prefs.setOffsetsDp(nextX, nextY);
        syncPreview();
        updateAdjustmentControls();
        return true;
    }

    private boolean canMoveFurther(int dx, int dy) {
        float x = prefs.getOffsetXDp();
        float y = prefs.getOffsetYDp();
        if (dx < 0 && x <= CrosshairPrefs.MIN_OFFSET_X_DP + 0.001f) {
            return false;
        }
        if (dx > 0 && x >= CrosshairPrefs.MAX_OFFSET_X_DP - 0.001f) {
            return false;
        }
        if (dy < 0 && y <= CrosshairPrefs.MIN_OFFSET_Y_DP + 0.001f) {
            return false;
        }
        if (dy > 0 && y >= CrosshairPrefs.MAX_OFFSET_Y_DP - 0.001f) {
            return false;
        }
        return true;
    }

    private boolean adjustThickness(int delta) {
        float current = prefs.getThicknessDp();
        float next = CrosshairMath.clamp(
                current + delta, CrosshairPrefs.MIN_THICKNESS_DP, CrosshairPrefs.MAX_THICKNESS_DP);
        if (Math.abs(next - current) < 0.001f) {
            return false;
        }
        prefs.setThicknessDp(next);
        syncPreview();
        updateAdjustmentControls();
        return true;
    }

    private boolean canAdjustThickness(int delta) {
        float current = prefs.getThicknessDp();
        return delta < 0
                ? current > CrosshairPrefs.MIN_THICKNESS_DP + 0.001f
                : current < CrosshairPrefs.MAX_THICKNESS_DP - 0.001f;
    }

    private boolean adjustArmLength(int delta) {
        float current = prefs.getArmLengthDp();
        float next = CrosshairMath.clamp(
                current + delta, CrosshairPrefs.MIN_ARM_LENGTH_DP, CrosshairPrefs.MAX_ARM_LENGTH_DP);
        if (Math.abs(next - current) < 0.001f) {
            return false;
        }
        prefs.setArmLengthDp(next);
        syncPreview();
        updateAdjustmentControls();
        return true;
    }

    private boolean canAdjustArmLength(int delta) {
        float current = prefs.getArmLengthDp();
        return delta < 0
                ? current > CrosshairPrefs.MIN_ARM_LENGTH_DP + 0.001f
                : current < CrosshairPrefs.MAX_ARM_LENGTH_DP - 0.001f;
    }

    private void startRepeating(RepeatStep step) {
        stopRepeating();
        repeatStep = step;
        repeating = true;
        repeatHandler.postDelayed(repeatStepRunnable, ADJUST_REPEAT_START_DELAY_MS);
    }

    private void stopRepeating() {
        repeating = false;
        repeatStep = null;
        repeatHandler.removeCallbacks(repeatStepRunnable);
    }

    private boolean resetCrosshairPosition() {
        if (Math.abs(prefs.getOffsetXDp()) < 0.001f
                && Math.abs(prefs.getOffsetYDp()) < 0.001f) {
            return false;
        }
        prefs.setOffsetsDp(0f, 0f);
        syncPreview();
        updateAdjustmentControls();
        return true;
    }

    private void updateAdjustmentControls() {
        float offsetX = prefs.getOffsetXDp();
        float offsetY = prefs.getOffsetYDp();
        float thickness = prefs.getThicknessDp();
        float armLength = prefs.getArmLengthDp();
        boolean canRecenter = Math.abs(offsetX) >= 0.001f || Math.abs(offsetY) >= 0.001f;

        setAdjustmentButtonEnabled(moveLeftButton,
                offsetX > CrosshairPrefs.MIN_OFFSET_X_DP + 0.001f);
        setAdjustmentButtonEnabled(moveRightButton,
                offsetX < CrosshairPrefs.MAX_OFFSET_X_DP - 0.001f);
        setAdjustmentButtonEnabled(moveUpButton,
                offsetY > CrosshairPrefs.MIN_OFFSET_Y_DP + 0.001f);
        setAdjustmentButtonEnabled(moveDownButton,
                offsetY < CrosshairPrefs.MAX_OFFSET_Y_DP - 0.001f);
        setAdjustmentButtonEnabled(recenterButton, canRecenter);
        setAdjustmentButtonEnabled(thicknessMinusButton,
                thickness > CrosshairPrefs.MIN_THICKNESS_DP + 0.001f);
        setAdjustmentButtonEnabled(thicknessPlusButton,
                thickness < CrosshairPrefs.MAX_THICKNESS_DP - 0.001f);
        setAdjustmentButtonEnabled(lengthMinusButton,
                armLength > CrosshairPrefs.MIN_ARM_LENGTH_DP + 0.001f);
        setAdjustmentButtonEnabled(lengthPlusButton,
                armLength < CrosshairPrefs.MAX_ARM_LENGTH_DP - 0.001f);
    }

    private static void setAdjustmentButtonEnabled(ImageButton button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.3f);
    }

    private void syncPreview() {
        previewView.setMetrics(
                prefs.getOffsetXDp(),
                prefs.getOffsetYDp(),
                prefs.getArmLengthDp(),
                prefs.getThicknessDp()
        );
    }

    private void onOverlayButtonClicked() {
        if (isOverlayActive()) {
            stopOverlayService();
            return;
        }

        if (!Settings.canDrawOverlays(this)) {
            waitingForOverlayPermission = true;
            openOverlayPermissionSettings();
            return;
        }

        requestNotificationsThenStart();
    }

    private boolean isOverlayActive() {
        return CrosshairService.isRunning() && Settings.canDrawOverlays(this);
    }

    private void openOverlayPermissionSettings() {
        Intent appSettings = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())
        );
        try {
            startActivity(appSettings);
        } catch (ActivityNotFoundException exception) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            } catch (ActivityNotFoundException ignored) {
                waitingForOverlayPermission = false;
                Toast.makeText(this, R.string.permission_denied, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void requestNotificationsThenStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            // The notification is helpful but not required for the overlay, so
            // a denial still starts the foreground service below.
            startAfterNotificationResult = true;
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_NOTIFICATIONS
            );
        } else {
            startOverlayService();
        }
    }

    private void startOverlayService() {
        if (!Settings.canDrawOverlays(this)) {
            refreshUi();
            return;
        }
        ContextCompat.startForegroundService(
                this,
                new Intent(this, CrosshairService.class)
        );
        refreshUi();
    }

    private void stopOverlayService() {
        stopService(new Intent(this, CrosshairService.class));
        refreshUi();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(
                    this,
                    stateReceiver,
                    new IntentFilter(CrosshairService.ACTION_STATE_CHANGED),
                    ContextCompat.RECEIVER_NOT_EXPORTED
            );
            receiverRegistered = true;
        }
    }

    @Override
    protected void onPause() {
        stopRepeating();
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) {
            stopRepeating();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (waitingForOverlayPermission) {
            waitingForOverlayPermission = false;
            if (Settings.canDrawOverlays(this)) {
                requestNotificationsThenStart();
            } else {
                Toast.makeText(this, R.string.permission_denied, Toast.LENGTH_SHORT).show();
            }
        } else if (CrosshairService.isRunning() && !Settings.canDrawOverlays(this)) {
            // The user revoked the overlay permission outside this screen.
            stopService(new Intent(this, CrosshairService.class));
        }
        refreshUi();
    }

    @Override
    protected void onStop() {
        stopRepeating();
        if (receiverRegistered) {
            unregisterReceiver(stateReceiver);
            receiverRegistered = false;
        }
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_WAITING_FOR_OVERLAY, waitingForOverlayPermission);
        outState.putBoolean(STATE_START_AFTER_NOTIFICATION, startAfterNotificationResult);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS) {
            boolean shouldStart = startAfterNotificationResult;
            startAfterNotificationResult = false;
            if (shouldStart) {
                startOverlayService();
            }
        }
    }

    private void refreshUi() {
        boolean canDrawOverlays = Settings.canDrawOverlays(this);
        boolean active = canDrawOverlays && CrosshairService.isRunning();

        if (active) {
            statusPill.setText(R.string.status_running);
            statusPill.setBackgroundResource(R.drawable.bg_pill_running);
            statusPill.setTextColor(ContextCompat.getColor(this, R.color.success));
            overlayState.setText(R.string.overlay_state_running);
            overlayState.setTextColor(ContextCompat.getColor(this, R.color.success));
            overlayButton.setText(R.string.action_stop);
            styleOverlayButton(false);
        } else if (!canDrawOverlays) {
            statusPill.setText(R.string.status_permission);
            statusPill.setBackgroundResource(R.drawable.bg_pill_permission);
            statusPill.setTextColor(ContextCompat.getColor(this, R.color.warning));
            overlayState.setText(R.string.overlay_state_permission);
            overlayState.setTextColor(ContextCompat.getColor(this, R.color.warning));
            overlayButton.setText(R.string.action_grant);
            styleOverlayButton(true);
        } else {
            statusPill.setText(R.string.status_stopped);
            statusPill.setBackgroundResource(R.drawable.bg_pill_stopped);
            statusPill.setTextColor(ContextCompat.getColor(this, R.color.ink_soft));
            overlayState.setText(R.string.overlay_state_stopped);
            overlayState.setTextColor(ContextCompat.getColor(this, R.color.ink_soft));
            overlayButton.setText(R.string.action_start);
            styleOverlayButton(true);
        }
    }

    private void styleOverlayButton(boolean primary) {
        int background = primary
                ? ContextCompat.getColor(this, R.color.ink)
                : ContextCompat.getColor(this, R.color.card);
        int textColor = primary
                ? ContextCompat.getColor(this, R.color.white)
                : ContextCompat.getColor(this, R.color.ink);
        int strokeColor = primary
                ? ContextCompat.getColor(this, R.color.ink)
                : ContextCompat.getColor(this, R.color.outline_strong);

        overlayButton.setBackgroundTintList(ColorStateList.valueOf(background));
        overlayButton.setTextColor(textColor);
        overlayButton.setStrokeColor(ColorStateList.valueOf(strokeColor));
        overlayButton.setStrokeWidth(primary ? 0 : Math.round(getResources().getDisplayMetrics().density));
    }
}
