package com.linyuan.app.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

/**
 * 把设置页某个折叠段的内容包进限高滚动容器：继承原背景/内边距/高度，插回原父容器的同一位置，
 * 高度上限取屏幕 62%（不低于 360dp）。已包过（tag=wrapped）就原样返回，外层不是 ViewGroup 则不动。
 *
 * <p>整个过程容错：任何异常都退回原 View，绝不让设置页因为包一层容器而崩。
 */
public final class CollapseContentWrapper {

    private CollapseContentWrapper() {
    }

    public static View wrap(Context ctx, View content) {
        try {
            if (content == null) {
                return null;
            }

            if ("wrapped".equals(content.getTag())) {
                View p = (View) content.getParent();
                return (p instanceof NestedLimitScrollView) ? p : content;
            }
            View parent = (View) content.getParent();
            if (!(parent instanceof ViewGroup)) {
                return content;
            }
            ViewGroup vg = (ViewGroup) parent;
            int idx = vg.indexOfChild(content);

            ViewGroup.LayoutParams slotLp = content.getLayoutParams();
            if (!(slotLp instanceof LinearLayout.LayoutParams)) {
                slotLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            }

            int maxH = Math.round(ctx.getResources().getDisplayMetrics().heightPixels * 0.62F);
            maxH = Math.max(maxH, Math.round(360 * ctx.getResources().getDisplayMetrics().density));

            vg.removeViewAt(idx);
            NestedLimitScrollView sv = new NestedLimitScrollView(ctx);
            sv.setMaxHeightPx(maxH);

            sv.setBackground(content.getBackground());
            content.setBackground(null);
            sv.setPadding(content.getPaddingLeft(), content.getPaddingTop(),
                    content.getPaddingRight(), content.getPaddingBottom());
            content.setPadding(0, 0, 0, 0);
            sv.setElevation(content.getElevation());
            content.setElevation(0F);

            sv.setVisibility(content.getVisibility());
            content.setVisibility(View.VISIBLE);

            sv.addView(content, new android.widget.ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            vg.addView(sv, idx, slotLp);
            content.setTag("wrapped");
            return sv;
        } catch (Throwable t) {
            return content;
        }
    }
}