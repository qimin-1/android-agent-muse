package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.amap.api.services.core.PoiItem;
import com.linyuan.app.R;

/** POI 结果卡片（序号徽标 + 名称/距离行 + 地址两行；r626 从 AmapMapPanel 外提，界面不变）。 */
final class AmapPoiCardView {

    private AmapPoiCardView() { }

    private static int dp(Activity act, int v) {
        return Math.round(v * act.getResources().getDisplayMetrics().density);
    }

    private static int color(Activity act, int id) {
        try {
            return act.getResources().getColor(id);
        } catch (Throwable t) {
            return Color.WHITE;
        }
    }

    private static String nz(String s) { return s == null ? "" : s; }

    static View build(Activity act, final int idx, PoiItem it,
                      final String dStart, final String dEnd, final String dHere,
                      final Runnable onClick) {
        LinearLayout card = buildShell(act, onClick);
        addBadge(act, card, idx);
        LinearLayout col = addNameColumn(act, card, it, dStart, dEnd, dHere);
        addAddress(act, col, it);
        return card;
    }

    /** 卡片外壳：横向、圆角底、内边距、底部 7dp 间距，整卡可点。 */
    private static LinearLayout buildShell(Activity act, final Runnable onClick) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBackgroundResource(R.drawable.card);
        card.setPadding(dp(act, 12), dp(act, 11), dp(act, 12), dp(act, 11));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, dp(act, 7));
        card.setLayoutParams(clp);
        card.setOnClickListener(v -> onClick.run());
        return card;
    }

    /** 左侧序号徽标：22dp 圆点、主色底、反白字。 */
    private static void addBadge(Activity act, LinearLayout card, int idx) {
        TextView badge = new TextView(act);
        badge.setText(String.valueOf(idx));
        badge.setTextColor(color(act, R.color.onAccent));
        badge.setTextSize(12);
        badge.setGravity(Gravity.CENTER);
        badge.setBackgroundResource(R.drawable.btn_primary);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(act, 22), dp(act, 22));
        blp.setMargins(0, dp(act, 1), dp(act, 9), 0);
        card.addView(badge, blp);
    }

    /** 右侧名称行：标题（吃满剩余宽度）+ 可选距离标签；返回纵向容器供地址续接。 */
    private static LinearLayout addNameColumn(Activity act, LinearLayout card, PoiItem it,
                                              String dStart, String dEnd, String dHere) {
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        card.addView(col, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout nameRow = new LinearLayout(act);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(act);
        name.setText(nz(it.getTitle()));
        name.setTextColor(color(act, R.color.text));
        name.setTextSize(14.5f);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        nameRow.addView(name, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        String dTxt = AmapGeoText.poiDistanceText(dStart, dEnd, dHere);
        if (!dTxt.isEmpty()) {
            TextView dist = new TextView(act);
            dist.setText(dTxt);
            dist.setTextColor(color(act, R.color.accent));
            dist.setTextSize(11.5f);
            dist.setSingleLine(true);
            nameRow.addView(dist, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        col.addView(nameRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return col;
    }

    /** 地址两行截断；没有 snippet 就不加这一行。 */
    private static void addAddress(Activity act, LinearLayout col, PoiItem it) {
        String addr = nz(it.getSnippet());
        if (!addr.isEmpty()) {
            TextView sub = new TextView(act);
            sub.setText(addr);
            sub.setTextColor(color(act, R.color.muted));
            sub.setTextSize(12);
            sub.setMaxLines(2);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp2.setMargins(0, dp(act, 3), 0, 0);
            col.addView(sub, slp2);
        }
    }
}