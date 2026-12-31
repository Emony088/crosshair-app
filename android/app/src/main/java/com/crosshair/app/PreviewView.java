package com.crosshair.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * The live sample shown above the controls. It mirrors the exact geometry of
 * the floating crosshair and paints it opaque black on a light grid.
 */
public final class PreviewView extends View {

    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crosshairPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;

    private float offsetXDp = CrosshairPrefs.DEFAULT_OFFSET_X_DP;
    private float offsetYDp = CrosshairPrefs.DEFAULT_OFFSET_Y_DP;
    private float armLengthDp = CrosshairPrefs.DEFAULT_ARM_LENGTH_DP;
    private float thicknessDp = CrosshairPrefs.DEFAULT_THICKNESS_DP;

    public PreviewView(Context context) {
        this(context, null);
    }

    public PreviewView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public PreviewView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = getResources().getDisplayMetrics().density;

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(Math.max(1f, density));
        gridPaint.setColor(0x11000000);

        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setStrokeWidth(Math.max(1f, density));
        guidePaint.setColor(0x18000000);

        crosshairPaint.setStyle(Paint.Style.FILL);
        crosshairPaint.setColor(0xFF000000);
    }

    public void setMetrics(float offsetXDp, float offsetYDp, float armLengthDp, float thicknessDp) {
        this.offsetXDp = CrosshairMath.clamp(
                offsetXDp, CrosshairPrefs.MIN_OFFSET_X_DP, CrosshairPrefs.MAX_OFFSET_X_DP);
        this.offsetYDp = CrosshairMath.clamp(
                offsetYDp, CrosshairPrefs.MIN_OFFSET_Y_DP, CrosshairPrefs.MAX_OFFSET_Y_DP);
        this.armLengthDp = CrosshairMath.clamp(
                armLengthDp, CrosshairPrefs.MIN_ARM_LENGTH_DP, CrosshairPrefs.MAX_ARM_LENGTH_DP);
        this.thicknessDp = CrosshairMath.clamp(
                thicknessDp, CrosshairPrefs.MIN_THICKNESS_DP, CrosshairPrefs.MAX_THICKNESS_DP);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        drawBackdrop(canvas, width, height);
        drawGrid(canvas, width, height);
        drawGuides(canvas, width, height);
        drawCrosshair(canvas, width, height);
    }

    private void drawBackdrop(Canvas canvas, int width, int height) {
        backgroundPaint.setShader(new LinearGradient(
                0f, 0f, width, height,
                new int[]{0xFFF8F8F4, 0xFFE6EBE4, 0xFFDCE4DD},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawRect(0f, 0f, width, height, backgroundPaint);

        // A soft studio-like light makes the black sample crosshair easy to judge.
        backgroundPaint.setShader(new RadialGradient(
                width * 0.22f, height * 0.12f, Math.max(width, height) * 0.9f,
                new int[]{0x99FFFFFF, 0x00FFFFFF},
                null, Shader.TileMode.CLAMP
        ));
        canvas.drawRect(0f, 0f, width, height, backgroundPaint);

        backgroundPaint.setShader(new RadialGradient(
                width * 0.92f, height * 1.02f, Math.max(width, height) * 0.62f,
                new int[]{0x3387A58D, 0x0087A58D},
                null, Shader.TileMode.CLAMP
        ));
        canvas.drawRect(0f, 0f, width, height, backgroundPaint);
        backgroundPaint.setShader(null);
    }

    private void drawGrid(Canvas canvas, int width, int height) {
        float step = 28f * density;
        float startX = (width / 2f) % step;
        float startY = (height / 2f) % step;
        for (float x = startX; x < width; x += step) {
            canvas.drawLine(x, 0f, x, height, gridPaint);
        }
        for (float y = startY; y < height; y += step) {
            canvas.drawLine(0f, y, width, y, gridPaint);
        }
    }

    private void drawGuides(Canvas canvas, int width, int height) {
        float centerX = width / 2f;
        float centerY = height / 2f;
        float guideRadius = 54f * density;
        canvas.drawCircle(centerX, centerY, guideRadius, guidePaint);

        // Four faint ticks around the screen centre help show the fine offsets.
        float inner = guideRadius - 5f * density;
        float outer = guideRadius + 5f * density;
        canvas.drawLine(centerX, centerY - outer, centerX, centerY - inner, guidePaint);
        canvas.drawLine(centerX, centerY + inner, centerX, centerY + outer, guidePaint);
        canvas.drawLine(centerX - outer, centerY, centerX - inner, centerY, guidePaint);
        canvas.drawLine(centerX + inner, centerY, centerX + outer, centerY, guidePaint);
    }

    private void drawCrosshair(Canvas canvas, int width, int height) {
        float centerX = width / 2f + offsetXDp * density;
        float centerY = height / 2f + offsetYDp * density;
        float arm = armLengthDp * density;
        float halfStroke = thicknessDp * density / 2f;

        canvas.drawRect(
                centerX - arm, centerY - halfStroke,
                centerX + arm, centerY + halfStroke,
                crosshairPaint
        );
        canvas.drawRect(
                centerX - halfStroke, centerY - arm,
                centerX + halfStroke, centerY + arm,
                crosshairPaint
        );
    }
}
