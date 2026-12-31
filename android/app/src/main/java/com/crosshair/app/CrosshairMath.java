package com.crosshair.app;

/**
 * Pure geometry helpers shared by the overlay service and unit tests.
 * Keeping the centring math here makes it easy to verify without a device.
 */
public final class CrosshairMath {

    private CrosshairMath() {
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Top-left x coordinate of an overlay window whose centre should sit at
     * the horizontal centre of the physical display plus {@code offsetPx}.
     * Gravity.LEFT is used so the result does not depend on the UI direction.
     */
    public static int overlayX(int screenWidthPx, int overlaySidePx, float offsetPx) {
        return Math.round(screenWidthPx / 2f + offsetPx) - overlaySidePx / 2;
    }

    /**
     * Top-left y coordinate of an overlay window whose centre should sit at
     * the vertical centre of the physical display plus {@code offsetPx}.
     */
    public static int overlayY(int screenHeightPx, int overlaySidePx, float offsetPx) {
        return Math.round(screenHeightPx / 2f + offsetPx) - overlaySidePx / 2;
    }

    /**
     * Side length of a square overlay window large enough to contain the
     * crosshair plus a small transparent margin. The returned value is always
     * even, so the centre of the view falls on a whole pixel.
     */
    public static int overlaySidePx(float armLengthDp, float thicknessDp, float density) {
        float armPx = armLengthDp * density;
        float halfStrokePx = thicknessDp * density / 2f;
        float paddingPx = 2f * density;
        int halfSide = (int) Math.ceil(armPx + halfStrokePx + paddingPx);
        return halfSide * 2;
    }
}
