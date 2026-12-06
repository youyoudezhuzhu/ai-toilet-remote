package com.selfop.tmc;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Four-bar RSSI indicator. */
public class SignalView extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int rssi = -100;
    private int activeColor = 0xFF0E8C8C;
    private int inactiveColor = 0xFFDCE6E8;

    public SignalView(Context c) {
        super(c);
    }

    public void setRssi(int r) {
        rssi = r;
        invalidate();
    }

    public void setColors(int active, int inactive) {
        activeColor = active;
        inactiveColor = inactive;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        int bars = rssi >= -55 ? 4 : rssi >= -68 ? 3 : rssi >= -80 ? 2 : rssi >= -92 ? 1 : 0;
        float barW = w / 7f;
        float gap = barW * 0.55f;
        float total = barW * 4 + gap * 3;
        float x = (w - total) / 2f;
        for (int i = 0; i < 4; i++) {
            float bh = h * (0.30f + 0.22f * i);
            p.setColor(i < bars ? activeColor : inactiveColor);
            p.setStyle(Paint.Style.FILL);
            float left = x + i * (barW + gap);
            float top = h - bh;
            c.drawRoundRect(left, top, left + barW, h, barW / 2f, barW / 2f, p);
        }
    }
}
