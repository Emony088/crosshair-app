package com.crosshair.app;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.WindowManager;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

/**
 * Foreground service that owns the non-interactive, screen-wide crosshair.
 *
 * Coordinates are calculated from the physical display bounds so the default
 * position is the exact centre of the screen, including in landscape. The
 * service listens for preference changes and repositions immediately.
 */
public final class CrosshairService extends Service {

    public static final String ACTION_STOP = "com.crosshair.app.action.STOP";
    public static final String ACTION_STATE_CHANGED = "com.crosshair.app.action.STATE_CHANGED";
    public static final String EXTRA_ERROR = "extra_error";

    private static final String CHANNEL_ID = "crosshair_overlay";
    private static final int NOTIFICATION_ID = 3407;
    private static final int STOP_REQUEST_CODE = 3408;

    private static volatile boolean running;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable refreshRunnable = this::refreshOverlay;

    private final SharedPreferences.OnSharedPreferenceChangeListener preferencesListener =
            (sharedPreferences, key) -> refreshOverlay();

    private final DisplayManager.DisplayListener displayListener =
            new DisplayManager.DisplayListener() {
                @Override
                public void onDisplayAdded(int displayId) {
                }

                @Override
                public void onDisplayRemoved(int displayId) {
                }

                @Override
                public void onDisplayChanged(int displayId) {
                    if (displayId == Display.DEFAULT_DISPLAY) {
                        scheduleRefresh();
                    }
                }
            };

    private CrosshairPrefs prefs;
    private WindowManager windowManager;
    private DisplayManager displayManager;
    private CrosshairOverlayView overlayView;
    private boolean viewAdded;
    private boolean foregroundStarted;
    private boolean startupFailed;

    /** True while this process has successfully attached the overlay window. */
    public static boolean isRunning() {
        return running;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = false;
        startupFailed = false;

        prefs = new CrosshairPrefs(this);
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        displayManager = (DisplayManager) getSystemService(DISPLAY_SERVICE);

        createNotificationChannel();
        try {
            startAsForeground();
            foregroundStarted = true;
        } catch (RuntimeException exception) {
            startupFailed = true;
            notifyState(getString(R.string.overlay_start_failed));
            stopSelf();
            return;
        }

        if (!Settings.canDrawOverlays(this) || windowManager == null) {
            startupFailed = true;
            notifyState(getString(R.string.overlay_start_failed));
            stopSelf();
            return;
        }

        overlayView = new CrosshairOverlayView(this);
        prefs.registerListener(preferencesListener);
        if (displayManager != null) {
            displayManager.registerDisplayListener(displayListener, mainHandler);
        }

        if (!attachOverlay()) {
            startupFailed = true;
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }

        if (startupFailed || !foregroundStarted) {
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!Settings.canDrawOverlays(this)) {
            startupFailed = true;
            notifyState(getString(R.string.overlay_start_failed));
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!viewAdded && !attachOverlay()) {
            startupFailed = true;
            stopSelf();
            return START_NOT_STICKY;
        }

        // If Android reclaims the process, recreate the overlay without the UI.
        return START_STICKY;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        scheduleRefresh();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        if (prefs != null) {
            prefs.unregisterListener(preferencesListener);
        }
        if (displayManager != null) {
            displayManager.unregisterDisplayListener(displayListener);
        }
        if (viewAdded && windowManager != null && overlayView != null) {
            try {
                windowManager.removeViewImmediate(overlayView);
            } catch (RuntimeException ignored) {
                // The system may already have removed the window (for example
                // after the overlay permission was revoked).
            }
        }
        viewAdded = false;
        running = false;
        notifyState(null);
        if (foregroundStarted) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        }
        super.onDestroy();
    }

    private boolean attachOverlay() {
        if (overlayView == null || windowManager == null) {
            return false;
        }
        try {
            overlayView.setMetrics(prefs.getArmLengthDp(), prefs.getThicknessDp());
            WindowManager.LayoutParams params = buildLayoutParams();
            if (viewAdded) {
                windowManager.updateViewLayout(overlayView, params);
            } else {
                windowManager.addView(overlayView, params);
                viewAdded = true;
            }
            running = true;
            notifyState(null);
            return true;
        } catch (RuntimeException exception) {
            running = false;
            if (viewAdded && windowManager != null) {
                try {
                    windowManager.removeViewImmediate(overlayView);
                } catch (RuntimeException ignored) {
                    // Nothing else we can do; the window is not usable.
                }
            }
            viewAdded = false;
            notifyState(getString(R.string.overlay_start_failed));
            return false;
        }
    }

    private void scheduleRefresh() {
        mainHandler.removeCallbacks(refreshRunnable);
        mainHandler.postDelayed(refreshRunnable, 64L);
    }

    /**
     * Recomputes both the crosshair metrics and its physical centre. Called on
     * every settings change and on rotation/configuration changes.
     */
    private void refreshOverlay() {
        if (!viewAdded || overlayView == null || windowManager == null || prefs == null) {
            return;
        }
        overlayView.setMetrics(prefs.getArmLengthDp(), prefs.getThicknessDp());
        try {
            windowManager.updateViewLayout(overlayView, buildLayoutParams());
        } catch (RuntimeException exception) {
            // The window was removed outside our control. Do not leave a
            // service running with an invisible overlay.
            running = false;
            viewAdded = false;
            startupFailed = true;
            notifyState(getString(R.string.overlay_start_failed));
            stopSelf();
        }
    }

    @SuppressLint("RtlHardcoded") // Absolute physical coordinates must not mirror in RTL locales.
    private WindowManager.LayoutParams buildLayoutParams() {
        float density = getResources().getDisplayMetrics().density;
        int side = CrosshairMath.overlaySidePx(
                prefs.getArmLengthDp(), prefs.getThicknessDp(), density);

        Point displaySize = readDisplaySize();
        int offsetX = Math.round(prefs.getOffsetXDp() * density);
        int offsetY = Math.round(prefs.getOffsetYDp() * density);

        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                side,
                side,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT
        );
        // TOP | LEFT gives absolute coordinates from the physical top-left,
        // independent of the current locale's layout direction.
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = CrosshairMath.overlayX(displaySize.x, side, offsetX);
        params.y = CrosshairMath.overlayY(displaySize.y, side, offsetY);
        params.setTitle("CrosshairOverlay");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Do not let WindowManager inset or otherwise centre the window;
            // the x/y values above are already relative to the full display.
            params.setFitInsetsTypes(0);
            params.setFitInsetsIgnoringVisibility(true);
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return params;
    }

    /** Physical display bounds in the current orientation. */
    @SuppressWarnings("deprecation") // Display.getRealSize is the correct full-display API here.
    private Point readDisplaySize() {
        Point size = new Point();
        Display display = displayManager == null
                ? null
                : displayManager.getDisplay(Display.DEFAULT_DISPLAY);
        if (display != null) {
            display.getRealSize(size);
        }
        if (size.x <= 0 || size.y <= 0) {
            DisplayMetrics metrics = getResources().getDisplayMetrics();
            size.x = metrics.widthPixels;
            size.y = metrics.heightPixels;
        }
        return size;
    }

    private void createNotificationChannel() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
        );
        channel.setDescription(getString(R.string.notification_channel_description));
        channel.setShowBadge(false);
        channel.setSound(null, null);
        channel.enableVibration(false);
        manager.createNotificationChannel(channel);
    }

    private void startAsForeground() {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPendingIntent = PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent stopIntent = new Intent(this, CrosshairService.class)
                .setAction(ACTION_STOP);
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this,
                STOP_REQUEST_CODE,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.notification_title))
                .setContentText(getString(R.string.notification_text))
                .setContentIntent(openPendingIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setShowWhen(false)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .addAction(
                        R.drawable.ic_stop,
                        getString(R.string.notification_stop),
                        stopPendingIntent
                )
                .build();
    }

    private void notifyState(@Nullable String error) {
        Intent broadcast = new Intent(ACTION_STATE_CHANGED)
                .setPackage(getPackageName());
        if (error != null) {
            broadcast.putExtra(EXTRA_ERROR, error);
        }
        sendBroadcast(broadcast);
    }
}
