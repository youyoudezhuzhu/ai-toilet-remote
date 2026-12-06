package com.selfop.tmc;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Small line-art icons drawn on a 24x24 grid, tintable, no image assets. */
public class IconView extends View {

    public static final int TOILET = 0;
    public static final int LID = 1;
    public static final int FLUSH = 2;
    public static final int RING = 3;
    public static final int BUBBLE = 4;
    public static final int DRY = 5;
    public static final int CLEAN = 6;
    public static final int BIDET = 7;
    public static final int CHILD = 8;
    public static final int LADY = 9;
    public static final int LEAF = 10;
    public static final int MOON = 11;
    public static final int LIGHT = 12;
    public static final int THERMO = 13;
    public static final int DROP = 14;
    public static final int PRESSURE = 15;
    public static final int SENSOR = 16;
    public static final int POWER = 17;
    public static final int TUNE = 18;
    public static final int RESET = 19;
    public static final int INFO = 20;
    public static final int LOG = 21;
    public static final int BLUETOOTH = 22;
    public static final int STOP = 23;
    public static final int CHEVRON = 24;
    public static final int RENAME = 25;
    public static final int POSITION = 26;
    public static final int DOWNLOAD = 27;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int type = TOILET;
    private int color = Color.WHITE;

    public IconView(Context c) {
        super(c);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(1.8f);
    }

    public void setIcon(int t) {
        type = t;
        invalidate();
    }

    public void setTint(int c) {
        color = c;
        invalidate();
    }

    @Override protected void onDraw(Canvas cv) {
        float s = Math.min(getWidth(), getHeight());
        if (s <= 0) return;
        cv.save();
        cv.translate((getWidth() - s) / 2f, (getHeight() - s) / 2f);
        cv.scale(s / 24f, s / 24f);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        drawIcon(cv);
        cv.restore();
    }

    private void fill(Canvas c) {
        p.setStyle(Paint.Style.FILL);
    }

    private void stroke() {
        p.setStyle(Paint.Style.STROKE);
    }

    private void drawIcon(Canvas c) {
        RectF r = new RectF();
        Path path = new Path();
        switch (type) {
            case TOILET:
                c.drawRoundRect(8.2f, 2.4f, 17.8f, 8.6f, 1.6f, 1.6f, p);
                path.reset();
                path.moveTo(5.2f, 10.8f);
                path.cubicTo(5.2f, 9.2f, 6.6f, 8.4f, 8.6f, 8.4f);
                path.lineTo(19.4f, 8.4f);
                path.cubicTo(21.1f, 8.4f, 22.0f, 9.3f, 22.0f, 10.8f);
                path.lineTo(22.0f, 12.2f);
                path.cubicTo(22.0f, 16.9f, 18.3f, 20.1f, 13.6f, 20.1f);
                path.cubicTo(8.9f, 20.1f, 5.2f, 16.9f, 5.2f, 12.2f);
                path.close();
                c.drawPath(path, p);
                c.drawOval(8.2f, 11.2f, 19.0f, 17.6f, p);
                c.drawLine(8.7f, 20.0f, 7.7f, 22.0f, p);
                c.drawLine(18.5f, 20.0f, 19.5f, 22.0f, p);
                break;
            case LID:
                c.drawRoundRect(4.2f, 7.4f, 19.8f, 16.8f, 2.6f, 2.6f, p);
                c.drawLine(7.2f, 13.8f, 16.8f, 13.8f, p);
                c.drawArc(9.2f, 3.4f, 14.8f, 9.0f, 180f, 180f, false, p);
                break;
            case FLUSH:
                c.drawPath(drop(12f, 3.2f, 5.8f, 8.6f), p);
                c.drawArc(6.6f, 14.4f, 17.4f, 21.4f, 200f, 140f, false, p);
                break;
            case RING:
                c.drawCircle(12f, 12f, 7.2f, p);
                c.drawOval(8.4f, 9.4f, 15.6f, 15.0f, p);
                break;
            case BUBBLE:
                c.drawCircle(8.8f, 13.6f, 3.0f, p);
                c.drawCircle(15.6f, 8.6f, 2.2f, p);
                c.drawCircle(16.0f, 16.2f, 2.1f, p);
                c.drawArc(7.4f, 11.8f, 10.2f, 14.6f, 210f, 80f, false, p);
                break;
            case DRY:
                path.reset();
                path.moveTo(3.6f, 8.4f);
                path.lineTo(13.6f, 8.4f);
                r.set(11.2f, 6.0f, 16.0f, 10.8f);
                path.arcTo(r, 0f, -220f);
                c.drawPath(path, p);
                path.reset();
                path.moveTo(3.6f, 12.4f);
                path.lineTo(16.8f, 12.4f);
                r.set(14.4f, 10.0f, 19.2f, 14.8f);
                path.arcTo(r, 0f, 220f);
                c.drawPath(path, p);
                c.drawLine(3.6f, 16.4f, 8.6f, 16.4f, p);
                break;
            case CLEAN:
                path.reset();
                path.moveTo(11.4f, 2.8f);
                path.lineTo(13.1f, 8.4f);
                path.lineTo(18.7f, 10.1f);
                path.lineTo(13.1f, 11.8f);
                path.lineTo(11.4f, 17.4f);
                path.lineTo(9.7f, 11.8f);
                path.lineTo(4.1f, 10.1f);
                path.lineTo(9.7f, 8.4f);
                path.close();
                c.drawPath(path, p);
                path.reset();
                path.moveTo(18.4f, 15.2f);
                path.lineTo(19.1f, 17.3f);
                path.lineTo(21.2f, 18.0f);
                path.lineTo(19.1f, 18.7f);
                path.lineTo(18.4f, 20.8f);
                path.lineTo(17.7f, 18.7f);
                path.lineTo(15.6f, 18.0f);
                path.lineTo(17.7f, 17.3f);
                path.close();
                c.drawPath(path, p);
                break;
            case BIDET:
                c.drawPath(drop(12f, 3.2f, 4.2f, 7.2f), p);
                c.drawLine(7.0f, 16.6f, 7.0f, 20.2f, p);
                c.drawLine(12.0f, 17.4f, 12.0f, 21.2f, p);
                c.drawLine(17.0f, 16.6f, 17.0f, 20.2f, p);
                break;
            case CHILD:
                c.drawCircle(12f, 6.4f, 2.5f, p);
                c.drawLine(12f, 8.9f, 12f, 15.4f, p);
                c.drawLine(12f, 15.4f, 9.0f, 20.2f, p);
                c.drawLine(12f, 15.4f, 15.0f, 20.2f, p);
                c.drawLine(12f, 11.2f, 8.4f, 13.8f, p);
                c.drawLine(12f, 11.2f, 15.6f, 13.8f, p);
                break;
            case LADY:
                c.drawCircle(12f, 6.2f, 2.5f, p);
                path.reset();
                path.moveTo(12f, 9.0f);
                path.cubicTo(12f, 9.0f, 7.8f, 13.8f, 7.8f, 17.8f);
                path.cubicTo(7.8f, 20.0f, 9.8f, 21.0f, 12f, 21.0f);
                path.cubicTo(14.2f, 21.0f, 16.2f, 20.0f, 16.2f, 17.8f);
                path.cubicTo(16.2f, 13.8f, 12f, 9.0f, 12f, 9.0f);
                path.close();
                c.drawPath(path, p);
                break;
            case LEAF:
                path.reset();
                path.moveTo(4.6f, 19.4f);
                path.cubicTo(4.6f, 10.4f, 11.6f, 4.4f, 19.8f, 4.2f);
                path.cubicTo(19.8f, 13.2f, 13.6f, 19.8f, 4.6f, 19.4f);
                path.close();
                c.drawPath(path, p);
                path.reset();
                path.moveTo(5.2f, 18.8f);
                path.cubicTo(8.6f, 15.0f, 12.4f, 11.4f, 16.8f, 7.8f);
                c.drawPath(path, p);
                break;
            case MOON:
                path.reset();
                path.moveTo(15.2f, 3.6f);
                path.cubicTo(9.0f, 5.2f, 6.0f, 12.6f, 9.6f, 17.6f);
                path.cubicTo(12.2f, 21.2f, 16.8f, 21.6f, 19.8f, 18.8f);
                path.cubicTo(14.4f, 18.0f, 11.8f, 11.2f, 15.2f, 3.6f);
                path.close();
                c.drawPath(path, p);
                break;
            case LIGHT:
                path.reset();
                path.moveTo(9.2f, 13.4f);
                path.cubicTo(7.2f, 11.8f, 6.4f, 9.2f, 7.4f, 6.8f);
                path.cubicTo(8.8f, 3.6f, 12.6f, 2.4f, 15.6f, 4.2f);
                path.cubicTo(19.0f, 6.2f, 19.6f, 10.2f, 17.0f, 13.4f);
                path.cubicTo(16.2f, 14.4f, 15.8f, 15.2f, 15.8f, 16.4f);
                path.lineTo(8.6f, 16.4f);
                path.cubicTo(8.6f, 15.2f, 8.4f, 14.4f, 9.2f, 13.4f);
                path.close();
                c.drawPath(path, p);
                c.drawLine(9.2f, 19.0f, 14.8f, 19.0f, p);
                c.drawLine(10.2f, 21.0f, 13.8f, 21.0f, p);
                break;
            case THERMO:
                c.drawRoundRect(10.2f, 2.8f, 13.8f, 15.0f, 1.8f, 1.8f, p);
                c.drawCircle(12f, 17.2f, 3.0f, p);
                c.drawLine(12f, 8.0f, 12f, 15.0f, p);
                break;
            case DROP:
                c.drawPath(drop(12f, 3.4f, 6.4f, 9.2f), p);
                break;
            case PRESSURE:
                c.drawArc(3.4f, 6.0f, 20.6f, 23.2f, 190f, 160f, false, p);
                c.drawLine(12f, 16.4f, 16.2f, 9.6f, p);
                fill(c);
                c.drawCircle(12f, 16.4f, 1.4f, p);
                stroke();
                break;
            case SENSOR:
                c.drawArc(3.0f, 7.0f, 21.0f, 25.0f, 200f, 140f, false, p);
                c.drawArc(6.0f, 10.0f, 18.0f, 22.0f, 205f, 130f, false, p);
                c.drawArc(9.0f, 13.0f, 15.0f, 19.0f, 210f, 120f, false, p);
                fill(c);
                c.drawCircle(12f, 18.6f, 1.5f, p);
                stroke();
                break;
            case POWER:
                c.drawArc(3.8f, 3.8f, 20.2f, 20.2f, -60f, 300f, false, p);
                c.drawLine(12f, 2.6f, 12f, 11.0f, p);
                break;
            case TUNE:
                c.drawLine(3.4f, 7.0f, 20.6f, 7.0f, p);
                c.drawLine(3.4f, 12.0f, 20.6f, 12.0f, p);
                c.drawLine(3.4f, 17.0f, 20.6f, 17.0f, p);
                fill(c);
                c.drawCircle(9.4f, 7.0f, 1.9f, p);
                c.drawCircle(15.4f, 12.0f, 1.9f, p);
                c.drawCircle(7.4f, 17.0f, 1.9f, p);
                stroke();
                break;
            case RESET:
                c.drawArc(4.4f, 4.4f, 19.6f, 19.6f, 40f, 280f, false, p);
                path.reset();
                path.moveTo(18.6f, 3.4f);
                path.lineTo(19.8f, 7.6f);
                path.lineTo(15.6f, 7.0f);
                c.drawPath(path, p);
                break;
            case INFO:
                c.drawCircle(12f, 12f, 8.8f, p);
                fill(c);
                c.drawCircle(12f, 7.6f, 1.2f, p);
                stroke();
                c.drawLine(12f, 11.0f, 12f, 16.8f, p);
                break;
            case LOG:
                c.drawRoundRect(5.0f, 3.0f, 19.0f, 21.0f, 2.2f, 2.2f, p);
                c.drawLine(8.4f, 8.0f, 15.6f, 8.0f, p);
                c.drawLine(8.4f, 12.0f, 15.6f, 12.0f, p);
                c.drawLine(8.4f, 16.0f, 13.0f, 16.0f, p);
                break;
            case BLUETOOTH:
                path.reset();
                path.moveTo(7.4f, 7.2f);
                path.lineTo(16.8f, 16.8f);
                path.lineTo(12f, 21.4f);
                path.lineTo(12f, 2.6f);
                path.lineTo(16.8f, 7.2f);
                path.lineTo(7.4f, 16.8f);
                c.drawPath(path, p);
                break;
            case STOP:
                c.drawRoundRect(6.6f, 6.6f, 17.4f, 17.4f, 3.0f, 3.0f, p);
                break;
            case CHEVRON:
                path.reset();
                path.moveTo(9.4f, 4.8f);
                path.lineTo(16.4f, 12f);
                path.lineTo(9.4f, 19.2f);
                c.drawPath(path, p);
                break;
            case DOWNLOAD:
                c.drawLine(12.0f, 3.4f, 12.0f, 15.0f, p);
                path.reset();
                path.moveTo(8.4f, 11.4f);
                path.lineTo(12.0f, 15.0f);
                path.lineTo(15.6f, 11.4f);
                c.drawPath(path, p);
                path.reset();
                path.moveTo(4.2f, 17.0f);
                path.lineTo(4.2f, 21.0f);
                path.lineTo(19.8f, 21.0f);
                path.lineTo(19.8f, 17.0f);
                c.drawPath(path, p);
                break;
            case POSITION:
                c.drawLine(4.0f, 16.0f, 20.0f, 16.0f, p);
                path.reset();
                path.moveTo(7.0f, 13.4f);
                path.lineTo(4.2f, 16.0f);
                path.lineTo(7.0f, 18.6f);
                c.drawPath(path, p);
                path.reset();
                path.moveTo(17.0f, 13.4f);
                path.lineTo(19.8f, 16.0f);
                path.lineTo(17.0f, 18.6f);
                c.drawPath(path, p);
                fill(c);
                c.drawCircle(12.0f, 16.0f, 2.5f, p);
                stroke();
                break;
            case RENAME:
                path.reset();
                path.moveTo(5.2f, 18.8f);
                path.lineTo(6.4f, 13.6f);
                path.lineTo(15.8f, 4.2f);
                path.lineTo(19.8f, 8.2f);
                path.lineTo(10.4f, 17.6f);
                path.close();
                c.drawPath(path, p);
                c.drawLine(8.4f, 15.6f, 12.4f, 11.6f, p);
                break;
            default:
                c.drawCircle(12f, 12f, 7f, p);
                break;
        }
    }

    private Path drop(float cx, float top, float w, float h) {
        Path path = new Path();
        float half = w / 2f;
        path.moveTo(cx, top);
        path.cubicTo(cx, top, cx - half, top + h * 0.62f, cx - half, top + h);
        path.cubicTo(cx - half, top + h * 1.27f, cx - half * 0.55f, top + h * 1.42f, cx, top + h * 1.42f);
        path.cubicTo(cx + half * 0.55f, top + h * 1.42f, cx + half, top + h * 1.27f, cx + half, top + h);
        path.cubicTo(cx + half, top + h * 0.62f, cx, top, cx, top);
        path.close();
        return path;
    }
}
