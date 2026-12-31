package com.crosshair.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * The transparent floating window's content. It draws nothing except an
 * opaque black crosshair at its own centre.
 */
public final class CrosshairOverlayView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;

    private float armLengthDp = CrosshairPrefs.DEFAULT_ARM_LENGTH_DP;
    private float thicknessDp = CrosshairPrefs.DEFAULT_THICKNESS_DP;

    public CrosshairOverlayView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF000000);
        setBackgroundResource(R.drawable.bg_window);
    }

    public void setMetrics(float armLengthDp, float thicknessDp) {
        this.armLengthDp = CrosshairMath.clamp(
                armLengthDp, CrosshairPrefs.MIN_ARM_LENGTH_DP, CrosshairPrefs.MAX_ARM_LENGTH_DP);
        this.thicknessDp = CrosshairMath.clamp(
                thicknessDp, CrosshairPrefs.MIN_THICKNESS_DP, CrosshairPrefs.MAX_THICKNESS_DP);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float centerX = getWidth() / 2f;
        float centerY = getHeight() / 2f;
        float arm = armLengthDp * density;
        float halfStroke = thicknessDp * density / 2f;

        canvas.drawRect(
                centerX - arm, centerY - halfStroke,
                centerX + arm, centerY + halfStroke,
                paint
        );
        canvas.drawRect(
                centerX - halfStroke, centerY - arm,
                centerX + halfStroke, centerY + arm,
                paint
        );
    }
}
