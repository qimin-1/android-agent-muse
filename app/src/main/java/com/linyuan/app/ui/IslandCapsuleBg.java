package com.linyuan.app.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** 灵动岛胶囊底板（r622 从 BrowserIslandView 内嵌类外提，绘制逐行不变）。 */
final class IslandCapsuleBg extends Drawable {

    private final int fillColor;
    private final int strokeColor;
    private final int strokeWidth;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path outer = new Path();
    private final RectF rect = new RectF();

    private int gapWidth = 0;

    IslandCapsuleBg(int fillColor, int strokeColor, int strokeWidth) {
        this.fillColor = fillColor;
        this.strokeColor = strokeColor;
        this.strokeWidth = strokeWidth;
        fill.setColor(fillColor);
        fill.setStyle(Paint.Style.FILL);
        stroke.setColor(strokeColor);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(strokeWidth);
    }

    void setGap(int w, int centerInView) {
        gapWidth = Math.max(0, w);
        invalidateSelf();
    }

    @Override
    public void draw(Canvas cv) {
        float r = getBounds().height() / 2f;
        rect.set(getBounds());
        float inset = strokeWidth / 2f;
        rect.inset(inset, inset);

        outer.reset();
        outer.addRoundRect(rect, r, r, Path.Direction.CW);
        cv.drawPath(outer, fill);
        if (strokeWidth > 0 && strokeColor != 0) {
            cv.drawPath(outer, stroke);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        fill.setAlpha(alpha);
        stroke.setAlpha(alpha);
    }
    @Override public void setColorFilter(ColorFilter cf) {
        fill.setColorFilter(cf);
        stroke.setColorFilter(cf);
    }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}