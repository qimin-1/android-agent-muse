package com.linyuan.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** 灵动岛语音波形（r622 从 BrowserIslandView 内嵌类外提，绘制逐行不变）。 */
final class IslandWaveBarsView extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float level = 0f;

    private float phaseBase = 0f;

    IslandWaveBarsView(Context c) {
        super(c);
        p.setColor(0xFFFFFFFF);
    }

    void setLevel(float v) {
        level = v;
        invalidate();
    }

    void setPhaseBase(float base) {
        phaseBase = base;
    }

    @Override
    protected void onDraw(Canvas cv) {
        int n = 5;
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float bw = w / (n * 2f - 1f);
        long now = System.currentTimeMillis();
        for (int i = 0; i < n; i++) {
            float phase = (float) Math.sin(now / 130.0 + (phaseBase + i) * 1.25);

            float amp = 0.3f + 0.7f * Math.min(1f, level * 2.2f);
            float f = 0.32f + 0.68f * amp * (0.6f + 0.4f * phase);
            float bh = Math.max(bw, Math.min(h, h * f));
            float x = i * bw * 2f;
            p.setAlpha((int) (150 + 105 * Math.min(1f, level * 3f)));
            cv.drawRoundRect(x, (h - bh) / 2f, x + bw, (h + bh) / 2f, bw / 2f, bw / 2f, p);
        }
    }
}