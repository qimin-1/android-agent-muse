package com.linyuan.app;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.linyuan.app.dsh.DshPairUiText;

/** 取景框：四周压暗 + 中央方框四角（V3-018 从 DshPairActivity 外提，绘制参数不变）。 */
final class ScanOverlay extends View {
    private final Paint dim = new Paint();
    private final Paint line = new Paint();
    private final Paint text = new Paint();
    private final RectF box = new RectF();

    ScanOverlay(Activity a) {
        super(a);
        dim.setColor(0x99000000);
        line.setColor(0xFF6AA4FF);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(dp(a, 3));
        line.setStrokeCap(Paint.Cap.ROUND);
        text.setColor(0xFFB9C3D4);
        text.setTextSize(dp(a, 12));
        text.setAntiAlias(true);
    }

    private static float dp(Activity a, float v) {
        return v * a.getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth();
        int h = getHeight();
        float size = Math.min(w, h) * 0.62f;
        float left = (w - size) / 2f;
        float top = h * 0.42f - size / 2f;
        box.set(left, top, left + size, top + size);

        c.drawRect(0, 0, w, box.top, dim);
        c.drawRect(0, box.bottom, w, h, dim);
        c.drawRect(0, box.top, box.left, box.bottom, dim);
        c.drawRect(box.right, box.top, w, box.bottom, dim);

        float len = size * 0.12f;
        c.drawLine(box.left, box.top, box.left + len, box.top, line);
        c.drawLine(box.left, box.top, box.left, box.top + len, line);
        c.drawLine(box.right, box.top, box.right - len, box.top, line);
        c.drawLine(box.right, box.top, box.right, box.top + len, line);
        c.drawLine(box.left, box.bottom, box.left + len, box.bottom, line);
        c.drawLine(box.left, box.bottom, box.left, box.bottom - len, line);
        c.drawLine(box.right, box.bottom, box.right - len, box.bottom, line);
        c.drawLine(box.right, box.bottom, box.right, box.bottom - len, line);

        String tip = DshPairUiText.scanTip();
        float tw = text.measureText(tip);
        c.drawText(tip, (w - tw) / 2f, box.top - dp((Activity) getContext(), 18), text);
    }
}