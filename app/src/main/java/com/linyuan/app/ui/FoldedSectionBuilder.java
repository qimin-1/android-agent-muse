package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;

/**
 * 折叠块的统一骨架：底板 → 头（竖条 + 标题 + 可选尾巴）→ 正文 → 限高滚动 → 点击展开/收起。
 *
 * <p>V3-078 从 MainActivity 原样外提，尺寸、颜色、行距、可见性与 ▴/▾ 文案逐字保留；
 * 只把 {@code dp}/{@code col}/{@code wrapLiveScroll} 交给 Host，便于 Activity 继续提供资源。
 */
public final class FoldedSectionBuilder {

    /** Activity 侧资源与限高滚动的出口。 */
    public interface Host {
        int dp(int value);

        int col(int colorRes);

        ScrollView wrapLiveScroll(View body, int maxHeightDp);
    }

    private final Activity activity;
    private final Host host;

    public FoldedSectionBuilder(Activity activity, Host host) {
        this.activity = activity;
        this.host = host;
    }

    /** 8 参重载：没有右侧尾巴。 */
    public void add(LinearLayout parent, String tag, String title, String bodyText,
                    int accentColor, int bgColor, boolean startCollapsed, boolean mono) {
        add(parent, tag, title, bodyText, accentColor, bgColor, startCollapsed, mono, null);
    }

    /** 9 参重载：titleRowTail 可放删除键等右侧控件。 */
    public void add(LinearLayout parent, String tag, String title, String bodyText,
                    int accentColor, int bgColor, boolean startCollapsed, boolean mono,
                    View titleRowTail) {
        LinearLayout box = buildBox(bgColor);

        final TextView titleView = new TextView(activity);
        LinearLayout head = buildHead(title, accentColor, titleRowTail, titleView);

        final View[] clickTarget = {titleView};
        box.addView(head);

        final TextView body = buildBody(tag, bodyText, mono, startCollapsed);

        box.addView(host.wrapLiveScroll(body, mono ? 140 : 200));

        wireToggle(clickTarget, body, title, startCollapsed);
        parent.addView(box);
    }

    /** 折叠块的底板：圆角 10、10/6 内距、下留 8。 */
    private LinearLayout buildBox(int bgColor) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(host.dp(10));
        box.setBackground(bg);
        box.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMargins(0, 0, 0, host.dp(8));
        box.setLayoutParams(bp);
        return box;
    }

    /** 折叠块的头：左侧竖条 + 「标题 ▾」，可带右侧尾巴（如删除键）。 */
    private LinearLayout buildHead(String title, int accentColor, View titleRowTail,
                                   TextView titleView) {
        LinearLayout head = new LinearLayout(activity);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        if (titleRowTail != null) {
            head.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        View bar = new View(activity);
        bar.setBackgroundColor(accentColor);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(host.dp(3), host.dp(14));
        barLp.setMarginEnd(host.dp(8));
        head.addView(bar, barLp);
        titleView.setText(title + "  ▾");
        titleView.setTextColor(accentColor);
        titleView.setTextSize(12);
        titleView.setTypeface(null, Typeface.BOLD);
        head.addView(titleView);
        if (titleRowTail != null) {
            View spacer = new View(activity);
            LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, 1, 1f);
            head.addView(spacer, spLp);
            LinearLayout.LayoutParams tailLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tailLp.setMarginStart(host.dp(6));
            head.addView(titleRowTail, tailLp);
        }
        return head;
    }

    /** 折叠块的正文：tag 便于外部刷新、等宽可选 11sp、按 startCollapsed 决定初始显隐。 */
    private TextView buildBody(String tag, String bodyText, boolean mono, boolean startCollapsed) {
        final TextView body = new TextView(activity);
        body.setTag("sectionBody_" + tag);
        body.setTextColor(host.col(R.color.text2));
        body.setTextSize(mono ? 11 : 12);
        body.setLineSpacing(host.dp(2), 1.15f);
        if (bodyText != null) {
            body.setText(bodyText);
        }
        body.setPadding(host.dp(11), host.dp(6), 0, host.dp(2));
        body.setVisibility(startCollapsed ? View.GONE : View.VISIBLE);
        return body;
    }

    /** 点标题展开/收起，并换 ▴/▾。 */
    private void wireToggle(View[] clickTarget, TextView body, String title, boolean startCollapsed) {
        final boolean[] open = {!startCollapsed};
        final TextView titleView = (TextView) clickTarget[0];
        titleView.setText(title + (open[0] ? "  ▴" : "  ▾"));
        clickTarget[0].setOnClickListener(v -> {
            open[0] = !open[0];
            body.setVisibility(open[0] ? View.VISIBLE : View.GONE);
            titleView.setText(title + (open[0] ? "  ▴" : "  ▾"));
        });
    }
}