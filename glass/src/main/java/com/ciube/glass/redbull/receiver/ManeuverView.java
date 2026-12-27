package com.ciube.glass.redbull.receiver;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

public class ManeuverView extends View {
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF oval = new RectF();

    private String maneuver = "UNKNOWN";
    private int roundaboutExit = 0;

    public ManeuverView(Context context) {
        super(context);
        init();
    }

    public ManeuverView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setBackgroundColor(Color.TRANSPARENT);
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(12f);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        dimPaint.setColor(0xFF4A5568);
        dimPaint.setStyle(Paint.Style.STROKE);
        dimPaint.setStrokeWidth(10f);
        dimPaint.setStrokeCap(Paint.Cap.ROUND);

        textPaint.setColor(0xFF3DDC84);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
    }

    public void setManeuver(String maneuver, int roundaboutExit) {
        this.maneuver = maneuver != null ? maneuver : "UNKNOWN";
        this.roundaboutExit = roundaboutExit;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float s = Math.min(w, h) * 0.36f;

        path.reset();

        switch (maneuver) {
            case "STRAIGHT":
                strokePaint.setColor(Color.WHITE);
                drawStraight(canvas, cx, cy, s);
                break;

            case "TURN_LEFT":
                strokePaint.setColor(0xFF3DDC84);
                drawTurnLeft(canvas, cx, cy, s);
                break;

            case "TURN_RIGHT":
                strokePaint.setColor(0xFF3DDC84);
                drawTurnRight(canvas, cx, cy, s);
                break;

            case "SLIGHT_LEFT":
                strokePaint.setColor(0xFF3DDC84);
                drawSlightLeft(canvas, cx, cy, s);
                break;

            case "SLIGHT_RIGHT":
                strokePaint.setColor(0xFF3DDC84);
                drawSlightRight(canvas, cx, cy, s);
                break;

            case "SHARP_LEFT":
                strokePaint.setColor(0xFFFFB020);
                drawSharpLeft(canvas, cx, cy, s);
                break;

            case "SHARP_RIGHT":
                strokePaint.setColor(0xFFFFB020);
                drawSharpRight(canvas, cx, cy, s);
                break;

            case "U_TURN":
                strokePaint.setColor(0xFFFFB020);
                drawUTurn(canvas, cx, cy, s);
                break;

            case "ROUNDABOUT":
                strokePaint.setColor(0xFF4DA3FF);
                drawRoundabout(canvas, cx, cy, s);
                break;

            case "ARRIVED":
                strokePaint.setColor(0xFF3DDC84);
                canvas.drawCircle(cx, cy, s * 0.7f, strokePaint);
                canvas.drawCircle(cx, cy, s * 0.25f, strokePaint);
                break;

            case "EXIT":
            case "MERGE":
                strokePaint.setColor(0xFF4DA3FF);
                drawSlightRight(canvas, cx, cy, s);
                break;

            default:
                strokePaint.setColor(0xFF64748B);
                drawStraight(canvas, cx, cy, s * 0.85f);
                break;
        }
    }

    private void drawArrowHead(Canvas canvas, float tipX, float tipY, float angleDeg, float size) {
        double rad = Math.toRadians(angleDeg);
        double leftRad = rad + Math.toRadians(140);
        double rightRad = rad - Math.toRadians(140);
        path.moveTo((float) (tipX + size * Math.cos(leftRad)), (float) (tipY + size * Math.sin(leftRad)));
        path.lineTo(tipX, tipY);
        path.lineTo((float) (tipX + size * Math.cos(rightRad)), (float) (tipY + size * Math.sin(rightRad)));
    }

    private void drawStraight(Canvas canvas, float cx, float cy, float s) {
        path.moveTo(cx, cy + s);
        path.lineTo(cx, cy - s);
        drawArrowHead(canvas, cx, cy - s, -90, s * 0.5f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawTurnLeft(Canvas canvas, float cx, float cy, float s) {
        path.moveTo(cx + s * 0.45f, cy + s);
        path.lineTo(cx + s * 0.45f, cy - s * 0.1f);
        path.lineTo(cx - s * 0.85f, cy - s * 0.1f);
        drawArrowHead(canvas, cx - s * 0.85f, cy - s * 0.1f, 180, s * 0.45f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawTurnRight(Canvas canvas, float cx, float cy, float s) {
        path.moveTo(cx - s * 0.45f, cy + s);
        path.lineTo(cx - s * 0.45f, cy - s * 0.1f);
        path.lineTo(cx + s * 0.85f, cy - s * 0.1f);
        drawArrowHead(canvas, cx + s * 0.85f, cy - s * 0.1f, 0, s * 0.45f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawSlightLeft(Canvas canvas, float cx, float cy, float s) {
        path.moveTo(cx + s * 0.35f, cy + s);
        path.lineTo(cx + s * 0.35f, cy + s * 0.1f);
        path.lineTo(cx - s * 0.65f, cy - s * 0.85f);
        drawArrowHead(canvas, cx - s * 0.65f, cy - s * 0.85f, -135, s * 0.45f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawSlightRight(Canvas canvas, float cx, float cy, float s) {
        path.moveTo(cx - s * 0.35f, cy + s);
        path.lineTo(cx - s * 0.35f, cy + s * 0.1f);
        path.lineTo(cx + s * 0.65f, cy - s * 0.85f);
        drawArrowHead(canvas, cx + s * 0.65f, cy - s * 0.85f, -45, s * 0.45f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawSharpLeft(Canvas canvas, float cx, float cy, float s) {
        path.moveTo(cx + s * 0.55f, cy + s);
        path.lineTo(cx + s * 0.55f, cy - s * 0.35f);
        path.lineTo(cx - s * 0.65f, cy + s * 0.55f);
        drawArrowHead(canvas, cx - s * 0.65f, cy + s * 0.55f, 145, s * 0.45f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawSharpRight(Canvas canvas, float cx, float cy, float s) {
        path.moveTo(cx - s * 0.55f, cy + s);
        path.lineTo(cx - s * 0.55f, cy - s * 0.35f);
        path.lineTo(cx + s * 0.65f, cy + s * 0.55f);
        drawArrowHead(canvas, cx + s * 0.65f, cy + s * 0.55f, 35, s * 0.45f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawUTurn(Canvas canvas, float cx, float cy, float s) {
        float r = s * 0.45f;
        path.moveTo(cx + r, cy + s);
        path.lineTo(cx + r, cy - s * 0.2f);
        oval.set(cx - r, cy - s * 0.2f - r, cx + r, cy - s * 0.2f + r);
        path.arcTo(oval, 0, -180);
        path.lineTo(cx - r, cy + s * 0.7f);
        drawArrowHead(canvas, cx - r, cy + s * 0.7f, 90, s * 0.4f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawRoundabout(Canvas canvas, float cx, float cy, float s) {
        float r = s * 0.48f;
        canvas.drawCircle(cx, cy, r, dimPaint);

        // Entry stem + exit arrow at top
        path.moveTo(cx, cy + s * 1.05f);
        path.lineTo(cx, cy + r);
        path.moveTo(cx, cy - r);
        path.lineTo(cx, cy - s * 1.05f);
        drawArrowHead(canvas, cx, cy - s * 1.05f, -90, s * 0.4f);
        canvas.drawPath(path, strokePaint);

        if (roundaboutExit > 0) {
            textPaint.setTextSize(s * 0.65f);
            float textY = cy - (textPaint.descent() + textPaint.ascent()) * 0.5f;
            canvas.drawText(String.valueOf(roundaboutExit), cx, textY, textPaint);
        }
    }
}
