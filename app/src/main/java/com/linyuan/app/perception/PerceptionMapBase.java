package com.linyuan.app.perception;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.PerceptionStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 感知树画布的「数据 / 布局 / 视口」底座（V3-021 从 PerceptionMapView 外提，算法一行未改）。
 *
 * <p>子类只负责手势与绘制；布局异常仍在这里兜底（2026-10-14 实机事故后加：画布崩了
 * = 用户彻底进不去感知树，且重开一次又走同一条路），降级为空画布、数据一条不动。
 */
abstract class PerceptionMapBase extends View {

    private static final int[] PALETTE = {
            0xFF4A90D9, 0xFF5CB85C, 0xFFE8A33D, 0xFF9B59B6,
            0xFF16A085, 0xFFE06C75, 0xFF3D7EDB, 0xFFC08A2E,
    };

    private static final int FIXED_COLOR = 0xFF9AA0A6;

    final float d;
    final TextPaint title = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    List<AppDatabase.PerceptionNode> nodes = new ArrayList<>();
    final Map<Long, List<AppDatabase.PerceptionNode>> byParent = new HashMap<>();
    final Set<Long> collapsed = new HashSet<>();
    final Map<Long, RectF> rects = new HashMap<>();
    final Map<Long, RectF> toggles = new HashMap<>();
    final Map<Long, String> labels = new HashMap<>();
    final Map<Long, Integer> colors = new HashMap<>();
    final Set<Long> withContent = new HashSet<>();
    final RectF bounds = new RectF();
    float rootCx;
    float rootCy;
    float rootR;
    private int lastSize = -1;

    // 视口（子类绘制时直接读）
    float scale = 0f;
    float tx = 0f;
    float ty = 0f;
    boolean userMoved = false;

    PerceptionMapBase(Context ctx) {
        super(ctx);
        d = getResources().getDisplayMetrics().density;
        title.setTypeface(Typeface.DEFAULT_BOLD);
    }

    // ------------------------------------------------------------
    // 数据与布局
    // ------------------------------------------------------------

    /** 换数据。节点数变了（新增/删除）或用户还没动过视口 → 自动适应屏幕；只改内容 → 保持当前视角。 */
    public void setData(List<AppDatabase.PerceptionNode> all) {
        nodes = all == null ? new ArrayList<>() : all;
        boolean sizeChanged = nodes.size() != lastSize;
        lastSize = nodes.size();
        relayout();
        if (scale <= 0f || !userMoved || sizeChanged) { fit(); }
        invalidate();
    }

    /**
     * 布局。异常绝不外抛（2026-10-14 实机事故后加）：这个画布是「感知树」入口的全部内容，
     * 崩在这里 = 用户彻底进不去这个页面——且重开一次又走同一条路，会一直进不去。
     * 异常时降级为空画布（数据一条不动），原因写 logcat。所有调用点（setData / 点折叠圆点）都经这里。
     */
    void relayout() {
        try {
            relayoutInner();
        } catch (Throwable t) {
            android.util.Log.w("VC_PERCEPTION", "画布布局失败（已降级为空视图，数据未动）", t);
            resetLayout();
        }
    }

    private void resetLayout() {
        rects.clear();
        toggles.clear();
        labels.clear();
        colors.clear();
        bounds.setEmpty();
        rootR = 0;
    }

    private void relayoutInner() {
        byParent.clear();
        rects.clear();
        toggles.clear();
        labels.clear();
        colors.clear();
        withContent.clear();
        bounds.setEmpty();

        Map<Long, AppDatabase.PerceptionNode> byId = new HashMap<>();
        indexNodes(byId);
        List<AppDatabase.PerceptionNode> roots = byParent.get(0L);
        if (roots == null || roots.isEmpty()) {
            rootR = 0;
            return;
        }

        // 先量好每个节点的宽度和"深度"，再算出每一层统一的 x 起点 ——
        // 同一层对齐（用户 2026-10-13 晚："不够结构……看不出来哪一层是哪一层"）
        Map<Long, Float> width = new HashMap<>();
        Map<Long, Integer> depth = new HashMap<>();
        int maxDepth = measureNodes(byId, width, depth);
        float[] colX = computeColumnX(width, depth, maxDepth);

        layoutRoots(roots, width, colX);
        layoutRootCircle(roots);
    }

    /** 收齐父→子索引，顺便记下哪些节点有内容。 */
    private void indexNodes(Map<Long, AppDatabase.PerceptionNode> byId) {
        for (AppDatabase.PerceptionNode n : nodes) {
            byId.put(n.id, n);
            List<AppDatabase.PerceptionNode> l = byParent.get(n.parentId);
            if (l == null) {
            l = new ArrayList<>();
            byParent.put(n.parentId, l);
        }
            l.add(n);
            if (n.content != null && !n.content.trim().isEmpty()) { withContent.add(n.id); }
        }
    }

    /** 量出每个节点的渲染宽度与深度，返回最大深度。 */
    private int measureNodes(Map<Long, AppDatabase.PerceptionNode> byId,
                            Map<Long, Float> width, Map<Long, Integer> depth) {
        int maxDepth = 0;
        for (AppDatabase.PerceptionNode n : nodes) {
            List<AppDatabase.PerceptionNode> kids = byParent.get(n.id);
            boolean hasKids = kids != null && !kids.isEmpty();
            width.put(n.id, measureWidth(n, hasKids));
            int dpt = depthOf(n, byId);
            depth.put(n.id, dpt);
            if (dpt > maxDepth) { maxDepth = dpt; }
        }
        return maxDepth;
    }

    private float[] computeColumnX(Map<Long, Float> width, Map<Long, Integer> depth, int maxDepth) {
        float colGap = 34 * d;
        // 列坐标：摆进 colX[c] 的节点 place 深度为 c（place 深度 = depthOf+1；
        // 根 depthOf=0 落在 colX[1]）。最深一层 depthOf=maxDepth 落在 colX[maxDepth+1]，
        // 所以数组必须 maxDepth+2 格 —— 2026-10-14 修：树里只剩根时 maxDepth=0，
        // 旧代码 new float[1] 后写 colX[1] 越界崩溃（删到只剩根就崩、之后入口永远点不开）。
        float[] colX = new float[maxDepth + 2];
        colX[1] = 0f;
        for (int lev = 1; lev <= maxDepth; lev++) {
            // 给这一列往后让位的宽度 = 摆在本列（depthOf=lev-1）里最宽的那个节点；
            // 旧代码用的是"下一层"的宽度，窄标题跟在宽标题后面时会撞位。
            float maxW = 0;
            for (Map.Entry<Long, Integer> en : depth.entrySet()) {
                if (en.getValue() == lev - 1) {
                    Float w = width.get(en.getKey());
                    if (w != null) { maxW = Math.max(maxW, w); }
                }
            }
            colX[lev + 1] = colX[lev] + maxW + colGap;
        }
        return colX;
    }

    private void layoutRoots(List<AppDatabase.PerceptionNode> roots, Map<Long, Float> width,
                            float[] colX) {
        float[] cursor = {0f};
        int i = 0;
        for (AppDatabase.PerceptionNode r : roots) {
            boolean fixed = PerceptionStore.isFrameworkRow(r);
            int color = fixed ? FIXED_COLOR : PALETTE[i % PALETTE.length];
            place(r, 1, color, cursor, width, colX, fixed);
            i++;
        }
    }

    private void layoutRootCircle(List<AppDatabase.PerceptionNode> roots) {
        // 根圆：所有一级目录左侧
        float minLeft = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (AppDatabase.PerceptionNode r : roots) {
            RectF rr = rects.get(r.id);
            if (rr == null) { continue; }
            minLeft = Math.min(minLeft, rr.left);
            top = Math.min(top, rr.centerY());
            bottom = Math.max(bottom, rr.centerY());
        }
        if (minLeft == Float.MAX_VALUE) { return; }
        rootR = 15 * d;
        rootCx = minLeft - 30 * d - rootR;
        rootCy = (top + bottom) / 2f;
        bounds.union(rootCx - rootR, rootCy - rootR, rootCx + rootR, rootCy + rootR);
    }

    /** 节点的渲染宽度（标题量完 + 给折叠圆点留位置）。 */
    private float measureWidth(AppDatabase.PerceptionNode n, boolean hasKids) {
        String label = n.title == null ? "" : n.title.trim();
        if (PerceptionStore.isFrameworkRow(n)) { label = "🔒 " + label; }
        title.setTextSize(12 * d);
        CharSequence cs = TextUtils.ellipsize(label, title, 128 * d, TextUtils.TruncateAt.END);
        float tw = title.measureText(cs.toString());
        return Math.max(46 * d, tw + 9 * d * 2 + (hasKids ? 12 * d : 0));
    }

    /** 第几层（根目录=1）。 */
    private int depthOf(AppDatabase.PerceptionNode n, Map<Long, AppDatabase.PerceptionNode> byId) {
        int d = 0;
        long cur = n.parentId;
        int guard = 0;
        while (cur != 0 && guard++ < 64) {
            AppDatabase.PerceptionNode p = byId.get(cur);
            if (p == null) { break; }
            d++;
            cur = p.parentId;
        }
        return d;
    }

    /**
     * 摆放一个节点（含其可见子树）。
     * @return 该节点的中心 y
     */
    private float place(AppDatabase.PerceptionNode n, int depth, int color,
                        float[] cursor, Map<Long, Float> width, float[] colX, boolean fixed) {
        String label = n.title == null ? "" : n.title.trim();
        if (fixed) { label = "🔒 " + label; }
        List<AppDatabase.PerceptionNode> kids = byParent.get(n.id);
        boolean hasKids = kids != null && !kids.isEmpty();

        float x = colX[Math.min(depth, colX.length - 1)];
        float w = width.get(n.id) == null ? 46 * d : width.get(n.id);
        float h = 26 * d;

        float cy;
        List<AppDatabase.PerceptionNode> vis = collapsed.contains(n.id) ? null : kids;
        if (vis == null || vis.isEmpty()) {
            cy = cursor[0] + h / 2f;
            cursor[0] += h + 11 * d;
        } else {
            float first = 0;
        float last = 0;
            for (int i = 0; i < vis.size(); i++) {
                float ky = place(vis.get(i), depth + 1, color, cursor, width, colX, false);
                if (i == 0) { first = ky; }
                last = ky;
            }
            cy = (first + last) / 2f;
        }

        RectF rect = new RectF(x, cy - h / 2f, x + w, cy + h / 2f);
        rects.put(n.id, rect);
        title.setTextSize(12 * d);
        CharSequence cs = TextUtils.ellipsize(label, title, 128 * d, TextUtils.TruncateAt.END);
        labels.put(n.id, cs.toString());
        colors.put(n.id, color);
        bounds.union(rect);
        if (hasKids) {
            float r = 8 * d;
            RectF t = new RectF(rect.right + 8 * d, cy - r, rect.right + 8 * d + r * 2, cy + r);
            toggles.put(n.id, t);
            bounds.union(t);
        }
        return cy;
    }

    // ------------------------------------------------------------
    // 视口
    // ------------------------------------------------------------

    public void fit() {
        if (bounds.isEmpty() || getWidth() == 0 || getHeight() == 0) { return; }
        float pad = 18 * d;
        float cw = Math.max(1f, bounds.width());
        float ch = Math.max(1f, bounds.height());
        float s = Math.min((getWidth() - 2 * pad) / cw, (getHeight() - 2 * pad) / ch);
        s = clamp(Math.min(s, 1.15f), 0.22f, 3.2f);
        scale = s;
        tx = (getWidth() - cw * scale) / 2f - bounds.left * scale;
        ty = (getHeight() - ch * scale) / 2f - bounds.top * scale;
        if (ch * scale > getHeight() - 2 * pad) { ty = pad - bounds.top * scale; }
        userMoved = false;
        clampPan();
        invalidate();
    }

    /** 以视口中心为锚点缩放（弹窗下方 −/＋ 按钮用）。 */
    public void zoomBy(float factor) {
        if (scale <= 0f) { scale = 1f; }
        float fx = getWidth() / 2f;
        float fy = getHeight() / 2f;
        float ns = clamp(scale * factor, 0.22f, 3.2f);
        tx = fx - (fx - tx) * (ns / scale);
        ty = fy - (fy - ty) * (ns / scale);
        scale = ns;
        userMoved = true;
        clampPan();
        invalidate();
    }

    void clampPan() {
        if (bounds.isEmpty() || getWidth() == 0) { return; }
        float vis = 44 * d;
        float loX = vis - bounds.right * scale;
        float hiX = getWidth() - vis - bounds.left * scale;
        if (loX > hiX) {
            tx = (getWidth() - (bounds.left + bounds.right) * scale) / 2f;
        }
        else {
            tx = clamp(tx, loX, hiX);
        }
        float loY = vis - bounds.bottom * scale;
        float hiY = getHeight() - vis - bounds.top * scale;
        if (loY > hiY) {
            ty = (getHeight() - (bounds.top + bounds.bottom) * scale) / 2f;
        }
        else {
            ty = clamp(ty, loY, hiY);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (scale <= 0f) {
            fit();
        }
        else {
            clampPan();
        }
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}