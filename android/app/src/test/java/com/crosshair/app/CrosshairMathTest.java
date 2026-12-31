package com.crosshair.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class CrosshairMathTest {

    @Test
    public void defaultsPlaceOverlayCentreAtDisplayCentre() {
        int screenWidth = 1080;
        int screenHeight = 2400;
        int side = 120;

        int x = CrosshairMath.overlayX(screenWidth, side, 0f);
        int y = CrosshairMath.overlayY(screenHeight, side, 0f);

        assertEquals(480, x);
        assertEquals(1140, y);
        assertEquals(screenWidth / 2, x + side / 2);
        assertEquals(screenHeight / 2, y + side / 2);
    }

    @Test
    public void landscapeUsesTheCurrentDisplayDimensions() {
        int screenWidth = 2400;
        int screenHeight = 1080;
        int side = 96;

        int x = CrosshairMath.overlayX(screenWidth, side, 0f);
        int y = CrosshairMath.overlayY(screenHeight, side, 0f);

        assertEquals(screenWidth / 2, x + side / 2);
        assertEquals(screenHeight / 2, y + side / 2);
    }

    @Test
    public void offsetsMoveTheCentreByTheRequestedPixels() {
        int side = 120;
        int baselineX = CrosshairMath.overlayX(1080, side, 0f);
        int baselineY = CrosshairMath.overlayY(2400, side, 0f);

        assertEquals(baselineX + 12, CrosshairMath.overlayX(1080, side, 12f));
        assertEquals(baselineY - 9, CrosshairMath.overlayY(2400, side, -9f));
    }

    @Test
    public void overlaySideIsEvenAndLargeEnoughForTheCrosshair() {
        float density = 2.75f;
        float armDp = 28f;
        float thicknessDp = 2f;

        int side = CrosshairMath.overlaySidePx(armDp, thicknessDp, density);

        assertEquals(0, side % 2);
        assertTrue(side / 2f >= armDp * density + thicknessDp * density / 2f);
    }

    @Test
    public void clampKeepsSettingsInsideSupportedRanges() {
        assertEquals(CrosshairPrefs.MIN_OFFSET_X_DP,
                CrosshairMath.clamp(-999f, CrosshairPrefs.MIN_OFFSET_X_DP,
                        CrosshairPrefs.MAX_OFFSET_X_DP), 0.001f);
        assertEquals(CrosshairPrefs.MAX_THICKNESS_DP,
                CrosshairMath.clamp(999f, CrosshairPrefs.MIN_THICKNESS_DP,
                        CrosshairPrefs.MAX_THICKNESS_DP), 0.001f);
        assertEquals(4f, CrosshairMath.clamp(4f, 1f, 8f), 0.001f);
    }
}
