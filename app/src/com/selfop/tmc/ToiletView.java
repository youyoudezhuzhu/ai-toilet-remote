package com.selfop.tmc;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/**
 * Flat side-view toilet used by the merged device card. It reflects both the
 * connection (muted offline, dashed scan ring, live water) and the running
 * function: lid opens for 翻盖, seat rises for 翻圈, the bowl swirls for 冲水,
 * bubbles rise for 泡泡卫, warm air drifts for 烘干, jets spray for the three
 * washes, leaves float for 节能, a cool glow for 夜间 and a warm pool for 照明.
 */
public class ToiletView extends View {

    public static final int OFF = 0;
    public static final int SCAN = 1;
    public static final int CONNECTED = 2;

    private static final int CERAMIC = 0xFFFFFFFF;
    private static final int OUTLINE = 0xFF9CBDB9;
    private static final int OUTLINE_SOFT = 0xFFC2D7D4;
    private static final int WATER_LIVE = 0xFF7FD3CB;
    private static final int WATER_LIVE_DEEP = 0xFF49B5AE;
    private static final int WATER_OFF = 0xFFC6DAD8;
    private static final int ACCENT = 0xFF0E8C8C;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF oval = new RectF();

    private int mode = OFF;
    private float phase;
    private float lidAngle;
    private float seatAngle;
    private boolean lidOpen;
    private boolean seatUp;
    private boolean ecoOn;
    private boolean nightOn;
    private boolean lightOn;
    private ValueAnimator ticker;
    private ValueAnimator lidAnim;
    private ValueAnimator seatAnim;
    private long flushAt, bubbleAt, dryAt, washAt;
    private int washKind;

    public ToiletView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeWidth(2.4f);
        fx.setStyle(Paint.Style.STROKE);
        fx.setStrokeCap(Paint.Cap.ROUND);
        fx.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setMode(int m) {
        if (mode == m) return;
        mode = m;
        invalidate();
    }

    public void setLidOpen(boolean open) {
        lidOpen = open;
        lidAnim = animate(lidAnim, lidAngle, open ? -96f : 0f, v -> lidAngle = v);
    }

    public void setSeatUp(boolean up) {
        seatUp = up;
        seatAnim = animate(seatAnim, seatAngle, up ? -90f : 0f, v -> seatAngle = v);
    }

    public boolean isLidOpen() { return lidOpen; }
    public boolean isSeatUp() { return seatUp; }

    public void setEco(boolean on) { ecoOn = on; invalidate(); }
    public void setNight(boolean on) { nightOn = on; invalidate(); }
    public void setLight(boolean on) { lightOn = on; invalidate(); }

    public void playFlush() { flushAt = SystemClock.uptimeMillis(); }
    public void playBubbles() { bubbleAt = SystemClock.uptimeMillis(); }
    public void playDry() { dryAt = SystemClock.uptimeMillis(); }

    public void playWash(int kind) {
        washKind = kind;
        washAt = SystemClock.uptimeMillis();
    }

    public void stopEffects() {
        flushAt = bubbleAt = dryAt = washAt = 0;
        invalidate();
    }

    private interface FloatSink { void set(float v); }

    private ValueAnimator animate(ValueAnimator old, float from, float to, FloatSink sink) {
        if (old != null) old.cancel();
        ValueAnimator a = ValueAnimator.ofFloat(from, to);
        a.setDuration(480);
        a.setInterpolator(new DecelerateInterpolator(2f));
        a.addUpdateListener(v -> {
            sink.set((float) v.getAnimatedValue());
            invalidate();
        });
        a.start();
        return a;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (ticker == null) {
            ticker = ValueAnimator.ofFloat(0f, 1f);
            ticker.setDuration(3000);
            ticker.setRepeatCount(ValueAnimator.INFINITE);
            ticker.setInterpolator(new LinearInterpolator());
            ticker.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                if (mode != OFF || effectsRunning()) invalidate();
            });
            ticker.start();
        }
    }

    @Override protected void onDetachedFromWindow() {
        if (ticker != null) { ticker.cancel(); ticker = null; }
        if (lidAnim != null) lidAnim.cancel();
        if (seatAnim != null) seatAnim.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float s = Math.min(w / 260f, h / 240f);
        cv.save();
        cv.translate((w - 260f * s) / 2f, (h - 240f * s) / 2f);
        cv.scale(s, s);

        boolean live = mode == CONNECTED;
        boolean scan = mode == SCAN;
        long now = SystemClock.uptimeMillis();

        drawShadow(cv);
        drawTank(cv, live);
        drawBase(cv);
        drawBowl(cv);
        drawLid(cv);
        drawSeat(cv);
        if (waterVisible()) drawWater(cv, live, now);
        drawAmbient(cv, live);
        drawEffects(cv, live, now);
        if (scan) drawScanRing(cv);

        cv.restore();
    }

    private boolean waterVisible() {
        return lidOpen || lidAngle < -24f;
    }

    private void drawShadow(Canvas cv) {
        fill.setColor(0x140E4A4A);
        oval.set(56, 216, 240, 238);
        cv.drawOval(oval, fill);
    }

    private void drawTank(Canvas cv, boolean live) {
        fill.setColor(CERAMIC);
        oval.set(66, 82, 140, 190);
        cv.drawRoundRect(oval, 12, 12, fill);
        line.setColor(OUTLINE);
        line.setStrokeWidth(2.4f);
        cv.drawRoundRect(oval, 12, 12, line);

        // tank lid
        fill.setColor(0xFFF3FAF8);
        oval.set(60, 62, 146, 88);
        cv.drawRoundRect(oval, 8, 8, fill);
        line.setColor(OUTLINE);
        cv.drawRoundRect(oval, 8, 8, line);

        // flush plate
        fill.setColor(live ? ACCENT : 0xFFB3C8C6);
        oval.set(92, 68, 118, 79);
        cv.drawRoundRect(oval, 5f, 5f, fill);

        // seam below the lid
        line.setColor(OUTLINE_SOFT);
        line.setStrokeWidth(1.8f);
        cv.drawLine(76, 96, 132, 96, line);
    }

    private void drawBase(Canvas cv) {
        path.reset();
        path.moveTo(130, 176);
        path.lineTo(202, 176);
        path.cubicTo(208, 192, 214, 212, 216, 222);
        path.cubicTo(217, 229, 200, 232, 168, 232);
        path.lineTo(126, 232);
        path.cubicTo(100, 232, 94, 228, 96, 222);
        path.cubicTo(104, 204, 118, 190, 130, 176);
        path.close();
        fill.setColor(0xFFF4F9F8);
        cv.drawPath(path, fill);
        line.setColor(OUTLINE);
        line.setStrokeWidth(2.4f);
        cv.drawPath(path, line);
    }

    private void drawBowl(Canvas cv) {
        path.reset();
        path.moveTo(114, 152);
        path.cubicTo(114, 140, 122, 134, 134, 134);
        path.lineTo(200, 134);
        path.cubicTo(212, 134, 218, 140, 218, 152);
        path.lineTo(218, 162);
        path.cubicTo(218, 182, 198, 196, 166, 196);
        path.cubicTo(136, 196, 116, 184, 114, 166);
        path.close();
        fill.setColor(CERAMIC);
        cv.drawPath(path, fill);
        line.setColor(OUTLINE);
        line.setStrokeWidth(2.4f);
        cv.drawPath(path, line);

        // front contour: the bowl's mouth
        line.setColor(OUTLINE_SOFT);
        line.setStrokeWidth(1.8f);
        cv.drawArc(new RectF(118, 140, 214, 198), 200, 130, false, line);
    }

    private void drawWater(Canvas cv, boolean live, long now) {
        fill.setColor(live ? WATER_LIVE : WATER_OFF);
        oval.set(136, 152, 210, 172);
        cv.drawOval(oval, fill);
        fill.setColor(live ? WATER_LIVE_DEEP : 0xFFBCD3D1);
        oval.set(148, 159, 202, 171);
        cv.drawOval(oval, fill);
        if (live) {
            fill.setColor(0x99FFFFFF);
            oval.set(154 + 4 * (float) Math.sin(phase * Math.PI * 2), 157, 178, 163);
            cv.drawOval(oval, fill);
        }
    }

    private void drawLid(Canvas cv) {
        cv.save();
        cv.rotate(lidAngle, 116, 133);
        fill.setColor(lidOpen ? 0xFFE9F3F1 : 0xFFF8FCFB);
        oval.set(116, 124, 208, 137);
        cv.drawRoundRect(oval, 7, 7, fill);
        line.setColor(OUTLINE);
        line.setStrokeWidth(2.2f);
        cv.drawRoundRect(oval, 7, 7, line);
        line.setColor(OUTLINE_SOFT);
        line.setStrokeWidth(1.6f);
        cv.drawLine(190, 130.5f, 200, 130.5f, line);
        cv.restore();
    }

    private void drawSeat(Canvas cv) {
        cv.save();
        cv.rotate(seatAngle, 114, 141);
        fill.setColor(0xFFE6F2F0);
        oval.set(114, 139, 204, 147);
        cv.drawRoundRect(oval, 5, 5, fill);
        line.setColor(OUTLINE);
        line.setStrokeWidth(2f);
        cv.drawRoundRect(oval, 5, 5, line);
        cv.restore();

        // hinge
        fill.setColor(0xFFD6E8E4);
        oval.set(112, 132, 128, 152);
        cv.drawRoundRect(oval, 5, 5, fill);
        line.setColor(OUTLINE);
        line.setStrokeWidth(1.6f);
        cv.drawRoundRect(oval, 5, 5, line);
    }

    /** Persistent function states: 节能, 夜间 and 照明. */
    private void drawAmbient(Canvas cv, boolean live) {
        if (!live) return;

        if (ecoOn) {
            for (int i = 0; i < 6; i++) {
                float t = (phase + i * 0.17f) % 1f;
                float x = 90 + i * 24 + (float) Math.sin((t + i) * Math.PI * 2) * 9f;
                float y = 206 - t * 120f;
                cv.save();
                cv.translate(x, y);
                cv.rotate(30 + i * 40);
                fill.setColor((int) (180 * (1 - t * 0.6f)) << 24 | 0x3FA97B);
                oval.set(-6, -3.2f, 6, 3.2f);
                cv.drawOval(oval, fill);
                cv.restore();
            }
        }

        if (nightOn) {
            fill.setShader(new RadialGradient(166, 146, 104,
                    new int[]{0x332F5F9E, 0x002F5F9E}, null, Shader.TileMode.CLAMP));
            cv.drawCircle(166, 146, 104, fill);
            fill.setShader(null);
            for (int i = 0; i < 5; i++) {
                float tw = 0.45f + 0.55f * (float) Math.sin(phase * Math.PI * 2 + i * 1.7f);
                fill.setColor(((int) (200 * tw)) << 24 | 0x9FC4F2);
                cv.drawCircle(94 + i * 34, 76 + (i % 2) * 20, 2.2f, fill);
            }
        }

        if (lightOn) {
            fill.setShader(new RadialGradient(166, 150, 102,
                    new int[]{0x40E0A24A, 0x14E0A24A, 0x00E0A24A},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            cv.drawCircle(166, 150, 102, fill);
            fill.setShader(null);
            fx.setStyle(Paint.Style.STROKE);
            fx.setStrokeWidth(2.4f);
            fx.setColor(0x88E0A24A);
            cv.drawLine(138, 128, 126, 108, fx);
            cv.drawLine(166, 122, 166, 98, fx);
            cv.drawLine(194, 128, 206, 108, fx);
        }
    }

    private void drawEffects(Canvas cv, boolean live, long now) {
        if (!live) return;

        // 冲水: swirl inside the bowl
        float fp = (now - flushAt) / 2400f;
        if (flushAt > 0 && fp >= 0 && fp < 1) {
            fx.setStyle(Paint.Style.STROKE);
            fx.setStrokeWidth(2.2f);
            fx.setColor(0xCCFFFFFF);
            float a = phase * 360f;
            cv.drawArc(new RectF(136, 152, 212, 172), a, 80, false, fx);
            cv.drawArc(new RectF(145, 158, 203, 170), a + 140, 70, false, fx);
            fx.setColor(0xAA7FD3CB);
            cv.drawArc(new RectF(132, 150, 216, 174), a + 260, 55, false, fx);
            fx.setStrokeWidth(2f);
            fx.setColor((int) (0x99 * (1 - fp)) << 24 | 0x0E8C8C);
            cv.drawLine(158, 120, 164, 120, fx);
            cv.drawLine(174, 112, 182, 112, fx);
            cv.drawLine(192, 121, 198, 121, fx);
        }

        // 泡泡卫: bubbles rising out of the bowl
        float bp = (now - bubbleAt) / 3200f;
        if (bubbleAt > 0 && bp >= 0 && bp < 1) {
            fx.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 8; i++) {
                float t = (bp * 1.6f + i * 0.135f) % 1f;
                float x = 158 + (i % 3) * 16 + (float) Math.sin((t + i) * Math.PI * 2) * 7f;
                float y = 166 - t * 96f;
                float r = 3f + (i % 3) * 1.6f;
                int alpha = (int) (200 * (1 - t));
                fx.setColor(alpha << 24 | 0x4FBDB5);
                cv.drawCircle(x, y, r, fx);
                fx.setColor(alpha / 2 << 24 | 0xFFFFFF);
                cv.drawCircle(x - r * 0.3f, y - r * 0.35f, r * 0.35f, fx);
            }
        }

        // 烘干: warm air drifting up off the seat
        float dp = (now - dryAt) / 2800f;
        if (dryAt > 0 && dp >= 0 && dp < 1) {
            fx.setStyle(Paint.Style.STROKE);
            fx.setStrokeWidth(2.6f);
            for (int k = 0; k < 3; k++) {
                fx.setColor((int) (190 * (1 - dp)) << 24 | 0xE0A24A);
                float baseX = 160 + k * 24;
                path.reset();
                for (int i = 0; i <= 18; i++) {
                    float t = i / 18f;
                    float y = 152 - t * 86f - dp * 20f;
                    float x = baseX + (float) Math.sin(t * 5f + phase * Math.PI * 2 + k) * 7f;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                cv.drawPath(path, fx);
            }
        }

        // 清洗: jets rising out of the water; 童洗 is shorter, 妇洗 is wider
        float wp = (now - washAt) / 2200f;
        if (washAt > 0 && wp >= 0 && wp < 1) {
            fx.setStyle(Paint.Style.STROKE);
            fx.setStrokeWidth(2.4f);
            float lift = (float) Math.sin(wp * Math.PI);
            fx.setColor(0xCC0E8C8C);
            if (washKind == 1) {
                float l = lift * 14f;
                cv.drawLine(169, 168, 167, 168 - l, fx);
                cv.drawLine(178, 168, 178, 168 - l, fx);
                oval.set(162, 168 - l - 4, 184, 168 - l + 2);
            } else if (washKind == 2) {
                float l = lift * 24f;
                cv.drawLine(160, 168, 152, 168 - l * 0.9f, fx);
                cv.drawLine(167, 168, 163, 168 - l, fx);
                cv.drawLine(175, 168, 175, 168 - l * 1.05f, fx);
                cv.drawLine(183, 168, 187, 168 - l, fx);
                cv.drawLine(190, 168, 198, 168 - l * 0.9f, fx);
                oval.set(146, 168 - l - 5, 204, 168 - l + 2);
            } else {
                float l = lift * 26f;
                cv.drawLine(164, 168, 160, 168 - l, fx);
                cv.drawLine(173, 168, 173, 168 - l * 1.15f, fx);
                cv.drawLine(182, 168, 186, 168 - l, fx);
                oval.set(156, 168 - l - 5, 190, 168 - l + 2);
            }
            fx.setColor(0x889FE8DF);
            cv.drawOval(oval, fx);
        }
    }

    private boolean effectsRunning() {
        long now = SystemClock.uptimeMillis();
        return (flushAt > 0 && now - flushAt < 2400)
                || (bubbleAt > 0 && now - bubbleAt < 3200)
                || (dryAt > 0 && now - dryAt < 2800)
                || (washAt > 0 && now - washAt < 2200);
    }

    private void drawScanRing(Canvas cv) {
        fx.setStyle(Paint.Style.STROKE);
        fx.setStrokeWidth(2.4f);
        fx.setColor(0x990E8C8C);
        fx.setPathEffect(new DashPathEffect(new float[]{9, 8}, -phase * 60));
        oval.set(74, 88, 234, 216);
        cv.drawArc(oval, 205, 130, false, fx);
        fx.setPathEffect(null);
    }
}
