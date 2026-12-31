package com.crosshair.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persistent, clamped crosshair settings. SharedPreferences delivers updates
 * to the running overlay immediately, so the settings screen never needs to
 * restart the service when a slider moves.
 */
public final class CrosshairPrefs {

    public static final float MIN_OFFSET_X_DP = -50f;
    public static final float MAX_OFFSET_X_DP = 50f;
    public static final float MIN_OFFSET_Y_DP = -50f;
    public static final float MAX_OFFSET_Y_DP = 50f;
    public static final float MIN_ARM_LENGTH_DP = 12f;
    public static final float MAX_ARM_LENGTH_DP = 72f;
    public static final float MIN_THICKNESS_DP = 1f;
    public static final float MAX_THICKNESS_DP = 8f;

    public static final float DEFAULT_OFFSET_X_DP = 0f;
    public static final float DEFAULT_OFFSET_Y_DP = 0f;
    public static final float DEFAULT_ARM_LENGTH_DP = 28f;
    public static final float DEFAULT_THICKNESS_DP = 2f;

    private static final String FILE_NAME = "crosshair_settings";
    private static final String KEY_OFFSET_X = "offset_x_dp";
    private static final String KEY_OFFSET_Y = "offset_y_dp";
    private static final String KEY_ARM_LENGTH = "arm_length_dp";
    private static final String KEY_THICKNESS = "thickness_dp";

    private final SharedPreferences preferences;

    public CrosshairPrefs(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE);
    }

    public float getOffsetXDp() {
        return CrosshairMath.clamp(
                preferences.getFloat(KEY_OFFSET_X, DEFAULT_OFFSET_X_DP),
                MIN_OFFSET_X_DP,
                MAX_OFFSET_X_DP
        );
    }

    public float getOffsetYDp() {
        return CrosshairMath.clamp(
                preferences.getFloat(KEY_OFFSET_Y, DEFAULT_OFFSET_Y_DP),
                MIN_OFFSET_Y_DP,
                MAX_OFFSET_Y_DP
        );
    }

    public float getArmLengthDp() {
        return CrosshairMath.clamp(
                preferences.getFloat(KEY_ARM_LENGTH, DEFAULT_ARM_LENGTH_DP),
                MIN_ARM_LENGTH_DP,
                MAX_ARM_LENGTH_DP
        );
    }

    public float getThicknessDp() {
        return CrosshairMath.clamp(
                preferences.getFloat(KEY_THICKNESS, DEFAULT_THICKNESS_DP),
                MIN_THICKNESS_DP,
                MAX_THICKNESS_DP
        );
    }

    /**
     * Writes both offsets in one editor transaction so the overlay moves once
     * and never observes a half-updated (x, y) pair.
     */
    public void setOffsetsDp(float offsetXDp, float offsetYDp) {
        preferences.edit()
                .putFloat(KEY_OFFSET_X, CrosshairMath.clamp(
                        offsetXDp, MIN_OFFSET_X_DP, MAX_OFFSET_X_DP))
                .putFloat(KEY_OFFSET_Y, CrosshairMath.clamp(
                        offsetYDp, MIN_OFFSET_Y_DP, MAX_OFFSET_Y_DP))
                .apply();
    }

    public void setOffsetXDp(float value) {
        preferences.edit()
                .putFloat(KEY_OFFSET_X, CrosshairMath.clamp(value, MIN_OFFSET_X_DP, MAX_OFFSET_X_DP))
                .apply();
    }

    public void setOffsetYDp(float value) {
        preferences.edit()
                .putFloat(KEY_OFFSET_Y, CrosshairMath.clamp(value, MIN_OFFSET_Y_DP, MAX_OFFSET_Y_DP))
                .apply();
    }

    public void setArmLengthDp(float value) {
        preferences.edit()
                .putFloat(KEY_ARM_LENGTH, CrosshairMath.clamp(value, MIN_ARM_LENGTH_DP, MAX_ARM_LENGTH_DP))
                .apply();
    }

    public void setThicknessDp(float value) {
        preferences.edit()
                .putFloat(KEY_THICKNESS, CrosshairMath.clamp(value, MIN_THICKNESS_DP, MAX_THICKNESS_DP))
                .apply();
    }

    /** Removes every stored override, returning to the centred defaults. */
    public void resetToDefaults() {
        preferences.edit()
                .remove(KEY_OFFSET_X)
                .remove(KEY_OFFSET_Y)
                .remove(KEY_ARM_LENGTH)
                .remove(KEY_THICKNESS)
                .apply();
    }

    public void registerListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        preferences.registerOnSharedPreferenceChangeListener(listener);
    }

    public void unregisterListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        preferences.unregisterOnSharedPreferenceChangeListener(listener);
    }
}
