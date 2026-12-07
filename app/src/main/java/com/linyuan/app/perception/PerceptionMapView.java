package com.linyuan.app.perception;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;

import com.linyuan.app.data.AppDatabase;

import java.util.List;
import java.util.Map;

/**
 * 「感知树」画布（2026-10-13 用户需求：知识图谱式层级图）。
 *
 * <p>数据 / 布局 / 视口算法在 {@link PerceptionMapBase}；这里只做手势（拖拽、双指缩放、
 * 点折叠圆点、点节点回调）与绘制。
 */
public class PerceptionMapView extends PerceptionMapBase {

    public interface Listener {
        void onNodeTap(AppDatabase.PerceptionNode n);
    }

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint card = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    private int textColor = 0xFF222222;
    private int surfaceColor = 0xFFF5F6F8;
    private int accentColor = 0xFF4A90D9;

    private Listener listener;
    private final ScaleGestureDetector sgd;
    private final GestureDetector gd;

    private float downX, downY, lastX, lastY;
    private boolean multi = false;

    public PerceptionMapView(Context ctx) {
        super(ctx);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1.4f, 1.8f * d));
        line.setStrokeCap(Paint.Cap.ROUND);

        sgd = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector det) {
                float ns = clampView(scale * det.getScaleFactor(), 0.22f, 3.2f);
                if (scale <= 0f) scale = 1f;
                float fx = det.getFocusX(), fy = det.getFocusY();
                tx = fx - (fx - tx) * (ns / scale);
                ty = fy - (fy - ty) * (ns / scale);
                scale = ns;
                userMoved = true;
                clampPan();
                invalidate();
                return true;
            }
        });
        gd = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) { return true; }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                if (multi || sgd.isInProgress()) return true;
                if (Math.hypot(e.getX() - downX, e.getY() - downY) > 16 * d) return true;
                handleTap(e.getX(), e.getY());
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                fit();
                return true;
            }
        });
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setColors(int text, int surface, int accent) {
        this.textColor = text;
        this.surfaceColor = surface;
        this.accentColor = accent;
    }

    // ------------------------------------------------------------
    // 触摸
    // ------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = e.getX();
                downY = lastY = e.getY();
                multi = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                multi = true;
                break;
            case MotionEvent.ACTION_MOVE:
                if (e.getPointerCount() == 1 && !sgd.isInProgress()) {
                    float x = e.getX(), y = e.getY();
                    tx += x - lastX;
                    ty += y - lastY;
                    lastX = x;
                    lastY = y;
                    if (Math.hypot(x - downX, y - downY) > 8 * d) userMoved = true;
                    clampPan();
                    invalidate();
                }
                break;
            case MotionEvent.ACTION_UP:
                multi = false;
                break;
            default:
                break;
        }
        sgd.onTouchEvent(e);
        gd.onTouchEvent(e);
        return true;
    }

    private void handleTap(float sx, float sy) {
        // 先看收起/展开的小圆点
        for (Map.Entry<Long, RectF> en : toggles.entrySet()) {
            RectF t = en.getValue();
            float cx = tx + t.centerX() * scale;
            float cy = ty + t.centerY() * scale;
            float r = Math.max(15 * d, t.width() / 2f * scale + 8 * d);
            if (Math.hypot(sx - cx, sy - cy) <= r) {
                Long id = en.getKey();
                if (collapsed.contains(id)) collapsed.remove(id);
                else collapsed.add(id);
                relayout();
                clampPan();
                invalidate();
                return;
            }
        }
        float wx = (sx - tx) / (scale <= 0f ? 1f : scale);
        float wy = (sy - ty) / (scale <= 0f ? 1f : scale);
        float slop = 8 * d;
        for (AppDatabase.PerceptionNode n : nodes) {
            RectF r = rects.get(n.id);
            if (r == null) continue;
            if (wx >= r.left - slop && wx <= r.right + slop
                    && wy >= r.top - slop && wy <= r.bottom + slop) {
                if (listener != null) listener.onNodeTap(n);
                return;
            }
        }
    }

    // ------------------------------------------------------------
    // 绘制
    // ------------------------------------------------------------

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (scale <= 0f || rects.isEmpty()) return;

        RectF view = new RectF(-tx / scale - 30 * d, -ty / scale - 30 * d,
                (getWidth() - tx) / scale + 30 * d, (getHeight() - ty) / scale + 30 * d);

        canvas.save();
        canvas.translate(tx, ty);
        canvas.scale(scale, scale);

        // 1) 枝条：根 → 一级
        drawRootBranches(canvas);
        // 2) 枝条：父 → 子（曲线）
        drawChildBranches(canvas, view);
        // 3) 根圆
        drawRootCircle(canvas);
        // 4) 节点牌
        drawNodes(canvas, view);

        canvas.restore();
    }

    private void drawRootBranches(Canvas canvas) {
        if (rootR > 0) {
            List<AppDatabase.PerceptionNode> roots = byParent.get(0L);
            if (roots != null) {
                for (AppDatabase.PerceptionNode r : roots) {
                    RectF rr = rects.get(r.id);
                    if (rr == null) continue;
                    Integer c = colors.get(r.id);
                    line.setColor(withAlpha(c == null ? accentColor : c, 150));
                    canvas.drawLine(rootCx + rootR, rootCy, rr.left, rr.centerY(), line);
                }
            }
        }
    }

    private void drawChildBranches(Canvas canvas, RectF view) {
        for (AppDatabase.PerceptionNode n : nodes) {
            RectF cr = rects.get(n.id);
            if (cr == null) continue;
            RectF pr = rects.get(n.parentId);
            if (pr == null) continue;
            RectF linkBox = new RectF(Math.min(pr.right, cr.left), Math.min(pr.centerY(), cr.centerY()),
                    Math.max(pr.right, cr.left), Math.max(pr.centerY(), cr.centerY()));
            if (!RectF.intersects(view, linkBox)) continue;
            Integer c = colors.get(n.id);
            line.setColor(withAlpha(c == null ? accentColor : c, 165));
            path.reset();
            path.moveTo(pr.right, pr.centerY());
            float mx = (pr.right + cr.left) / 2f;
            path.cubicTo(mx, pr.centerY(), mx, cr.centerY(), cr.left, cr.centerY());
            canvas.drawPath(path, line);
        }
    }

    private void drawRootCircle(Canvas canvas) {
        if (rootR > 0) {
            card.setStyle(Paint.Style.FILL);
            card.setColor(accentColor);
            canvas.drawCircle(rootCx, rootCy, rootR, card);
            title.setTextSize(14 * d);
            title.setColor(0xFFFFFFFF);
            Paint.FontMetrics fm = title.getFontMetrics();
            float base = rootCy - (fm.ascent + fm.descent) / 2f;
            canvas.drawText("📱", rootCx - title.measureText("📱") / 2f, base, title);
        }
    }

    private void drawNodes(Canvas canvas, RectF view) {
        boolean drawText = scale >= 0.32f;
        for (AppDatabase.PerceptionNode n : nodes) {
            RectF r = rects.get(n.id);
            if (r == null || !RectF.intersects(view, r)) continue;
            Integer c = colors.get(n.id);
            int color = c == null ? accentColor : c;

            drawNodeCard(canvas, n, r, color);
            if (drawText) {
                drawNodeTitle(canvas, n, r);
            }
            drawNodeToggle(canvas, n, r, color);
        }
    }

    private void drawNodeCard(Canvas canvas, AppDatabase.PerceptionNode n, RectF r, int color) {
        float radius = 7 * d;
        card.setStyle(Paint.Style.FILL);
        card.setColor(blend(surfaceColor, color, 0.13f));
        canvas.drawRoundRect(r, radius, radius, card);
        card.setStyle(Paint.Style.STROKE);
        card.setStrokeWidth(Math.max(1f, 1.1f * d));
        card.setColor(withAlpha(color, 190));
        canvas.drawRoundRect(r, radius, radius, card);

        // 有内容的小点
        if (withContent.contains(n.id)) {
            dot.setColor(withAlpha(color, 220));
            float dx = r.right - (toggles.containsKey(n.id) ? 6 * d : 7 * d) - 2.4f * d;
            canvas.drawCircle(dx, r.centerY(), 2.4f * d, dot);
        }
    }

    private void drawNodeTitle(Canvas canvas, AppDatabase.PerceptionNode n, RectF r) {
        title.setTextSize(12 * d);
        title.setColor(textColor);
        Paint.FontMetrics fm = title.getFontMetrics();
        float base = r.centerY() - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(labels.get(n.id) == null ? "" : labels.get(n.id), r.left + 9 * d, base, title);
    }

    private void drawNodeToggle(Canvas canvas, AppDatabase.PerceptionNode n, RectF r, int color) {
        // 收起/展开圆点
        RectF t = toggles.get(n.id);
        if (t != null) {
            boolean isC = collapsed.contains(n.id);
            card.setStyle(Paint.Style.FILL);
            card.setColor(blend(surfaceColor, color, 0.30f));
            canvas.drawCircle(t.centerX(), t.centerY(), t.width() / 2f, card);
            card.setStyle(Paint.Style.STROKE);
            card.setStrokeWidth(Math.max(1f, 1.3f * d));
            card.setColor(withAlpha(color, 230));
            canvas.drawCircle(t.centerX(), t.centerY(), t.width() / 2f, card);
            line.setColor(withAlpha(color, 240));
            line.setStrokeWidth(Math.max(1.4f, 1.8f * d));
            float g = 3.4f * d;
            canvas.drawLine(t.centerX() - g, t.centerY(), t.centerX() + g, t.centerY(), line);
            if (isC) canvas.drawLine(t.centerX(), t.centerY() - g, t.centerX(), t.centerY() + g, line);
        }
    }

    // ------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------

    private static float clampView(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    /** color 按 t 混进 base（t=0 全 base，t=1 全 color）。 */
    private static int blend(int base, int color, float t) {
        int br = (base >> 16) & 0xFF, bg = (base >> 8) & 0xFF, bb = base & 0xFF;
        int cr = (color >> 16) & 0xFF, cg = (color >> 8) & 0xFF, cb = color & 0xFF;
        int r = (int) (br + (cr - br) * t);
        int g = (int) (bg + (cg - bg) * t);
        int b = (int) (bb + (cb - bb) * t);
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }
}