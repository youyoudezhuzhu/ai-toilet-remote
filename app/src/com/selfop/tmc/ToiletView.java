package com.selfop.tmc;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Draws the toilet and plays previews of locally issued commands. */
public class ToiletView extends View {

    public static final int OFF = 0;
    public static final int SCAN = 1;
    public static final int CONNECTED = 2;

    private static final double CAMERA_YAW = Math.toRadians(18);
    private static final double CAMERA_ELEVATION = Math.toRadians(19);
    private static final float DEPTH_X = (float) Math.cos(CAMERA_YAW);
    private static final float WIDTH_X = (float) Math.sin(CAMERA_YAW);
    private static final float DEPTH_Y = WIDTH_X * (float) Math.sin(CAMERA_ELEVATION);
    private static final float WIDTH_Y = -DEPTH_X * (float) Math.sin(CAMERA_ELEVATION);
    private static final float HEIGHT_Y = -(float) Math.cos(CAMERA_ELEVATION);
    private static final float HINGE_X = 64f;
    private static final float HINGE_Y = 128f;
    private static final float BOWL_X = 124f;
    private static final float BOWL_Y = 140f;
    private static final float BOWL_TILT = 6f;
    private static final int WATER_HIGHLIGHT = 0xFF92EBD8;
    private static final int ACCENT = 0xFFB6E479;
    private static final long HINGE_MS = 480;
    private static final int[] ACTION_DURATION_MS =
            {760, 650, 2400, 650, 3200, 2800, 2600, 2200, 2200, 2200, 3000, 3000, 3000};

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF oval = new RectF();
    private final Matrix projection = new Matrix();
    private final float[] plane = new float[9];
    private final Path body = new Path();
    private final Path bodySeam = new Path();
    private final Path deck = new Path();
    private final Path basin = new Path();
    private final Path seat = new Path();
    private final Path lid = new Path();
    private final Path projected = new Path();

    private final Shader backdrop = new RadialGradient(110, 116, 108,
            0x845C9B8E, 0x005C9B8E, Shader.TileMode.CLAMP);
    private final Shader shadow = new RadialGradient(0, 0, 1f,
            new int[]{0xB108181A, 0x73102022, 0x00102022},
            new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
    private final Shader porcelain = new LinearGradient(49, 143, 139, 192,
            new int[]{0xFFF9FFFF, 0xFFD9E8EA, 0xFF9BB6BE, 0xFF7896A1},
            new float[]{0f, 0.52f, 0.84f, 1f}, Shader.TileMode.CLAMP);
    private final Shader enamel = new LinearGradient(66, 117, 165, 151,
            new int[]{0xFFF6FAF8, 0xFFFFFFFF, 0xFFD4E4E7},
            new float[]{0f, 0.61f, 1f}, Shader.TileMode.CLAMP);
    private final Shader recess = new LinearGradient(118, 126, 125, 146,
            new int[]{0xFF3A565E, 0xFF89A9AE, 0xFFD0E7E5},
            new float[]{0f, 0.69f, 1f}, Shader.TileMode.CLAMP);
    private final Shader water = new LinearGradient(111, 136, 139, 147,
            0xFF267A77, 0xFF75C6B7, Shader.TileMode.CLAMP);
    private final Shader cover = new LinearGradient(60, 32, 164, 140,
            new int[]{0xFFD5E6E9, 0xFFFCFFFF, 0xFFBFD7DC},
            new float[]{0f, 0.57f, 1f}, Shader.TileMode.CLAMP);

    private int connectionState = OFF;
    private int action = -1;
    private long actionStart;
    private float lidAngle;
    private float seatAngle;
    private boolean lidOpen;
    private boolean seatUp;
    private ValueAnimator hinges;

    public ToiletView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        fx.setStyle(Paint.Style.STROKE);
        fx.setStrokeCap(Paint.Cap.ROUND);
        fx.setStrokeJoin(Paint.Join.ROUND);
        buildModelPaths();
    }

    private void buildModelPaths() {
        body.moveTo(47, 125);
        body.cubicTo(58, 116, 91, 115, 116, 119);
        body.cubicTo(142, 120, 168, 124, 176, 134);
        body.cubicTo(187, 145, 176, 155, 155, 160);
        body.cubicTo(139, 164, 128, 167, 122, 178);
        body.cubicTo(120, 184, 120, 191, 111, 193);
        body.cubicTo(95, 196, 66, 196, 53, 191);
        body.cubicTo(45, 188, 41, 183, 42, 173);
        body.lineTo(42, 146);
        body.cubicTo(42, 136, 43, 130, 47, 125);
        body.close();

        bodySeam.moveTo(43, 174);
        bodySeam.cubicTo(54, 183, 85, 187, 107, 184);
        bodySeam.cubicTo(113, 183, 118, 181, 122, 178);

        // The deck and the two hinged pieces share a plan view in depth and width.
        deck.moveTo(-18, 0);
        deck.cubicTo(-18, -31, -8, -43, 14, -44);
        deck.cubicTo(45, -48, 79, -46, 101, -31);
        deck.cubicTo(126, -16, 126, 16, 101, 31);
        deck.cubicTo(79, 46, 45, 48, 14, 44);
        deck.cubicTo(-8, 43, -18, 31, -18, 0);
        deck.close();

        basin.moveTo(14, 0);
        basin.cubicTo(14, -21, 24, -34, 47, -35);
        basin.cubicTo(74, -37, 100, -23, 102, -4);
        basin.cubicTo(107, 16, 85, 34, 58, 35);
        basin.cubicTo(32, 38, 14, 25, 14, 0);
        basin.close();

        lid.moveTo(0, 0);
        lid.cubicTo(0, -26, 10, -36, 30, -38);
        lid.cubicTo(63, -42, 96, -38, 109, -21);
        lid.cubicTo(119, -9, 119, 9, 109, 21);
        lid.cubicTo(96, 38, 63, 42, 30, 38);
        lid.cubicTo(10, 36, 0, 26, 0, 0);
        lid.close();

        seat.addPath(lid);
        seat.addPath(basin);
        seat.setFillType(Path.FillType.EVEN_ODD);
    }

    public void setConnectionState(int state) {
        if (connectionState == state) return;
        connectionState = state;
        invalidate();
    }

    public long playAction(int next) {
        action = next;
        actionStart = SystemClock.uptimeMillis();

        if (next == 1) {
            lidOpen = !lidOpen;
            if (!lidOpen) seatUp = false;
        } else if (next == 3) {
            seatUp = !seatUp;
            if (seatUp) lidOpen = true;
        }
        updateHinges();
        invalidate();
        return ACTION_DURATION_MS[next];
    }

    public void resetActions() {
        action = -1;
        lidOpen = seatUp = false;
        snapHinges();
        invalidate();
    }

    private boolean showsBowl() {
        return action == 2 || (action >= 4 && action <= 9);
    }

    private float targetLidAngle() {
        return lidOpen || showsBowl() ? -105f : 0f;
    }

    private float targetSeatAngle() {
        return seatUp && !showsBowl() ? -78f : 0f;
    }

    private void updateHinges() {
        if (hinges != null) hinges.cancel();
        float fromLid = lidAngle;
        float fromSeat = seatAngle;
        float toLid = targetLidAngle();
        float toSeat = targetSeatAngle();
        if (fromLid == toLid && fromSeat == toSeat) return;

        hinges = ValueAnimator.ofFloat(0f, 1f);
        hinges.setDuration(HINGE_MS);
        hinges.setInterpolator(new DecelerateInterpolator(2f));
        hinges.addUpdateListener(animator -> {
            float fraction = (float) animator.getAnimatedValue();
            lidAngle = fromLid + (toLid - fromLid) * fraction;
            seatAngle = fromSeat + (toSeat - fromSeat) * fraction;
            invalidate();
        });
        hinges.start();
    }

    private void snapHinges() {
        if (hinges != null) hinges.cancel();
        lidAngle = targetLidAngle();
        seatAngle = targetSeatAngle();
    }

    @Override protected void onDetachedFromWindow() {
        snapHinges();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        long now = SystemClock.uptimeMillis();
        if (action >= 0 && now - actionStart >= ACTION_DURATION_MS[action]) {
            action = -1;
            updateHinges();
        }
        float progress = action < 0 ? 0f : (float) (now - actionStart) / ACTION_DURATION_MS[action];
        float scale = Math.min(w / 212f, h / 211f);
        cv.save();
        cv.translate(w / 2f - 108f * scale, h / 2f - 102f * scale);
        cv.scale(scale, scale);

        boolean live = connectionState == CONNECTED;
        boolean scan = connectionState == SCAN;
        float phase = (now % 2400) / 2400f;

        drawStage(cv, scan, phase);
        if (live) drawAmbient(cv, progress);
        drawCeramic(cv, live);
        if (lidAngle < -88f) {
            drawLid(cv);
            drawSeat(cv);
        } else {
            drawSeat(cv);
            drawLid(cv);
        }
        if (live) drawEffects(cv, progress);
        cv.restore();

        if (scan || (live && action >= 0)) postInvalidateOnAnimation();
    }

    private void drawStage(Canvas cv, boolean scanning, float phase) {
        fill.setAlpha(255);
        fill.setShader(backdrop);
        cv.drawCircle(110, 116, 108, fill);
        fill.setShader(null);

        fill.setShader(shadow);
        cv.save();
        cv.translate(107, 187);
        cv.scale(88, 16);
        cv.drawCircle(0, 0, 1f, fill);
        cv.restore();
        fill.setShader(null);

        if (scanning) {
            line.setColor(ACCENT);
            line.setStrokeWidth(2.8f);
            oval.set(24, 161, 190, 200);
            cv.drawArc(oval, phase * 360f, 72f, false, line);
        }
    }

    private void drawCeramic(Canvas cv, boolean live) {
        fill.setAlpha(255);
        fill.setShader(porcelain);
        cv.drawPath(body, fill);
        fill.setShader(null);

        line.setColor(0x6EF2FFFF);
        line.setStrokeWidth(1.3f);
        cv.drawPath(bodySeam, line);

        project(deck, 0f, 0f, -4f, 0f);
        fill.setColor(0xFF7C9FA6);
        cv.drawPath(projected, fill);
        project(deck, 0f, 0f, 0f, 0f);
        fill.setShader(enamel);
        cv.drawPath(projected, fill);
        fill.setShader(null);
        line.setColor(0xC4FFFFFF);
        line.setStrokeWidth(1.4f);
        cv.drawPath(projected, line);

        project(basin, 0f, 0f, 0f, 0f);
        fill.setShader(recess);
        cv.drawPath(projected, fill);
        fill.setShader(null);

        cv.save();
        cv.clipPath(projected);
        oval.set(BOWL_X - 29f, BOWL_Y - 3f, BOWL_X + 29f, BOWL_Y + 9f);
        cv.rotate(BOWL_TILT, BOWL_X, BOWL_Y);
        if (live) fill.setShader(water);
        else fill.setColor(0xFFABCACB);
        cv.drawOval(oval, fill);
        fill.setShader(null);
        line.setColor(0x83EFFDF9);
        line.setStrokeWidth(1.35f);
        cv.drawArc(oval, 182, 103, false, line);
        cv.restore();

        line.setColor(live ? 0xFF85D9B6 : 0xFF799A9B);
        line.setStrokeWidth(2.8f);
        cv.drawLine(55, 129, 63, 127, line);
    }

    private void drawLid(Canvas cv) {
        drawHingedPart(cv, lid, lidAngle, -1.5f, 5f, 3f, cover, 0xFFA3BEC7);
    }

    private void drawSeat(Canvas cv) {
        drawHingedPart(cv, seat, seatAngle, 1f, 1.5f, 3f, enamel, 0xFFA2BCC6);
    }

    private void drawHingedPart(Canvas cv, Path part, float angle, float hingeDepth,
                                float hingeHeight, float thickness, Shader glaze, int edgeColor) {
        // Sample the edge between faces in the rotating part's own coordinates.
        fill.setColor(edgeColor);
        for (float offset = 0; offset < thickness; offset += 1f) {
            project(part, angle, hingeDepth, hingeHeight, offset);
            cv.drawPath(projected, fill);
        }
        project(part, angle, hingeDepth, hingeHeight, thickness);
        fill.setShader(glaze);
        cv.drawPath(projected, fill);
        fill.setShader(null);
        line.setColor(0xC2FFFFFF);
        line.setStrokeWidth(1.1f);
        cv.drawPath(projected, line);
    }

    private void project(Path part, float angle, float hingeDepth, float hingeHeight, float offset) {
        double radians = Math.toRadians(angle);
        float cosine = (float) Math.cos(radians);
        float sine = (float) Math.sin(radians);
        float depth = hingeDepth + sine * offset;
        float height = hingeHeight + cosine * offset;

        // Rotate rigidly around the width axis, then apply the fixed orthographic camera.
        plane[Matrix.MSCALE_X] = DEPTH_X * cosine;
        plane[Matrix.MSKEW_X] = WIDTH_X;
        plane[Matrix.MTRANS_X] = HINGE_X + DEPTH_X * depth;
        plane[Matrix.MSKEW_Y] = DEPTH_Y * cosine - HEIGHT_Y * sine;
        plane[Matrix.MSCALE_Y] = WIDTH_Y;
        plane[Matrix.MTRANS_Y] = HINGE_Y + DEPTH_Y * depth + HEIGHT_Y * height;
        plane[Matrix.MPERSP_2] = 1f;
        projection.setValues(plane);
        part.transform(projection, projected);
    }

    private void drawAmbient(Canvas cv, float progress) {
        float fade = Math.min(1f, (1f - progress) * 3f);
        if (action == 10) {
            for (int i = 0; i < 6; i++) {
                float t = (progress * 1.4f + i * 0.17f) % 1f;
                float x = 37 + i * 30 + (float) Math.sin(t * Math.PI * 2) * 9f;
                float y = 175 - t * 134f;
                cv.save();
                cv.translate(x, y);
                cv.rotate(35 + i * 20);
                fill.setColor((int) (255 * fade * (1 - t * 0.5f)) << 24 | 0xD9F492);
                oval.set(-11, -5, 11, 5);
                cv.drawOval(oval, fill);
                cv.restore();
            }
        } else if (action == 11 || action == 12) {
            int color = action == 11 ? 0xA2B7FF : 0xFFDB7E;
            boolean night = action == 11;
            fill.setColor((int) (210 * fade) << 24 | color);
            oval.set(31, 159, 187, 198);
            if (night) {
                cv.drawOval(oval, fill);
                cv.drawCircle(187, 62, 14, fill);
                fill.setColor((int) (255 * fade) << 24 | 0x325451);
                cv.drawCircle(194, 56, 13, fill);
                for (int i = 0; i < 5; i++) {
                    float twinkle = 0.65f + 0.35f * (float) Math.sin(progress * 12f + i * 1.7f);
                    fill.setColor((int) (255 * fade * twinkle) << 24 | color);
                    cv.drawCircle(76 + i * 27, 38 + i % 2 * 41, 2.2f, fill);
                }
            } else {
                cv.drawOval(oval, fill);
                fx.setStyle(Paint.Style.STROKE);
                fx.setStrokeWidth(3f);
                fx.setColor((int) (240 * fade) << 24 | color);
                cv.drawLine(98, 109, 89, 96, fx);
                cv.drawLine(128, 105, 128, 88, fx);
                cv.drawLine(156, 109, 165, 96, fx);
            }
        }
    }

    private void drawEffects(Canvas cv, float progress) {
        if (action == 0) {
            // Stop clears the previous effect immediately and briefly marks the stage.
            fx.setStyle(Paint.Style.STROKE);
            fx.setStrokeWidth(3f);
            fx.setColor((int) (220 * (1f - progress)) << 24 | 0xFFB4AA);
            oval.set(24 - 6 * progress, 161 - 3 * progress, 190 + 6 * progress, 200 + 3 * progress);
            cv.drawOval(oval, fx);
        }

        if (action == 2) {
            fx.setStyle(Paint.Style.STROKE);
            fx.setStrokeWidth(3f);
            fx.setColor(0xF4FFFFFF);
            float angle = progress * 1080f;
            cv.save();
            cv.rotate(BOWL_TILT, BOWL_X, BOWL_Y);
            oval.set(BOWL_X - 29, BOWL_Y - 5, BOWL_X + 29, BOWL_Y + 9);
            cv.drawArc(oval, angle, 96, false, fx);
            oval.set(BOWL_X - 22, BOWL_Y - 3, BOWL_X + 22, BOWL_Y + 7);
            cv.drawArc(oval, angle + 160, 105, false, fx);
            fx.setColor(WATER_HIGHLIGHT);
            oval.set(BOWL_X - 34, BOWL_Y - 7, BOWL_X + 34, BOWL_Y + 11);
            cv.drawArc(oval, angle + 250, 55, false, fx);
            cv.restore();
            for (int i = 0; i < 5; i++) {
                float t = (progress * 5f + i * 0.14f) % 1f;
                float x = BOWL_X + (i - 2) * 9 + (i - 2) * 5f * t;
                float y = BOWL_Y - 38f * t * (1.5f - t);
                cv.drawLine(x, y, x + (i - 2) * 2, y - 5f * (1f - t), fx);
            }
        }

        // 泡泡卫: bubbles rising out of the bowl
        if (action == 4 || action == 6) {
            fx.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 8; i++) {
                float t = (progress * 1.6f + i * 0.135f) % 1f;
                float x = BOWL_X + (i % 3 - 1) * 17 + (float) Math.sin((t + i) * Math.PI * 2) * 7f;
                float y = BOWL_Y + 5 - t * 83f;
                float r = 4.5f + (i % 3) * 1.8f;
                int alpha = (int) (255 * (1 - t * 0.7f));
                fx.setColor(alpha << 24 | 0x91EFCA);
                cv.drawCircle(x, y, r, fx);
                fx.setColor(alpha / 2 << 24 | 0xFFFFFF);
                cv.drawCircle(x - r * 0.3f, y - r * 0.35f, r * 0.35f, fx);
            }
        }

        // 烘干: warm air drifting up off the seat
        if (action == 5) {
            fx.setStyle(Paint.Style.STROKE);
            fx.setStrokeWidth(3.6f);
            for (int k = 0; k < 3; k++) {
                fx.setColor((int) (255 * (1 - progress * 0.7f)) << 24 | 0xFFCA73);
                float baseX = BOWL_X + (k - 1) * 21;
                path.reset();
                for (int i = 0; i <= 18; i++) {
                    float t = i / 18f;
                    float y = BOWL_Y - t * 68f - progress * 15f;
                    float x = baseX + (float) Math.sin(t * 5f + progress * Math.PI * 4 + k) * 7f;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                cv.drawPath(path, fx);
            }
        }

        if (action >= 6 && action <= 9) {
            drawSpray(cv, progress);
        }
    }

    private void drawSpray(Canvas cv, float progress) {
        float envelope = Math.min(1f, Math.min(progress * 8f, (1f - progress) * 8f));
        float wave = 0.80f + 0.20f * (float) Math.sin(progress * Math.PI * 10f);
        int jets = action == 8 ? 2 : action == 9 ? 5 : 3;
        float height = (action == 8 ? 31f : action == 9 ? 54f : 67f) * wave * envelope;
        float source = BOWL_X + (action == 6 ? (float) Math.sin(progress * 14f) * 17f : 0f);

        fx.setStyle(Paint.Style.STROKE);
        fx.setStrokeWidth(action == 8 ? 3f : 3.5f);
        fx.setColor(action == 9 ? 0xFFC2CBFF : 0xFF7DF6E5);
        for (int jet = 0; jet < jets; jet++) {
            float spread = jet - (jets - 1) / 2f;
            float arc = height * (1f - 0.13f * Math.abs(spread));
            path.reset();
            path.moveTo(source + spread * 5, BOWL_Y + 4);
            path.quadTo(source + spread * 11, BOWL_Y - 4 - arc * 0.4f,
                    source + spread * 17, BOWL_Y + 4 - arc);
            cv.drawPath(path, fx);
        }

        fill.setColor(0xE6FFFFFF);
        for (int i = 0; i < 5; i++) {
            float t = (progress * 6.5f + i / 5f) % 1f;
            float x = source + (i - 2) * 10f * t;
            cv.drawCircle(x, BOWL_Y + 2 - height * t, 1.6f + t, fill);
        }
    }

}
