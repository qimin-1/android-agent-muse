package com.linyuan.app.ui;

import com.linyuan.app.R;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 地图面板的顶栏、状态行与底部工具按钮刷新（L-010 从 AmapMapPanel 外提）。
 */
final class AmapChrome {

    private AmapChrome() { }

    static void buildTopBar(AmapMapPanel p) {
        LinearLayout bar = new LinearLayout(p.activity);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xE6121419);
        bar.setPadding(p.dp(8), p.dp(6), p.dp(8), p.dp(6));
        p.titleText = new TextView(p.activity);
        p.titleText.setTextColor(AmapMapPanel.ON_DARK_BAR);
        p.titleText.setTextSize(14);
        p.titleText.setSingleLine(true);
        p.titleText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(p.titleText, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.TOP;
        p.panel.addView(bar, blp);
    }

    static void buildStatusText(AmapMapPanel p) {
        p.statusText = new TextView(p.activity);
        p.statusText.setTextColor(AmapMapPanel.ON_DARK_BAR);
        p.statusText.setTextSize(13);
        p.statusText.setBackgroundColor(0xE6121419);
        p.statusText.setPadding(p.dp(12), p.dp(8), p.dp(12), p.dp(8));
        p.statusText.setVisibility(View.GONE);
    }

    static void refreshToolButtons(AmapMapPanel p) {
        p.paintToggle(p.trafficBtn, p.trafficOn);
        p.paintToggle(p.satelliteBtn, p.satelliteOn);
    }

    static void buildListScroll(AmapMapPanel p) {
        ScrollView scroll = new ScrollView(p.activity);
        scroll.setBackgroundResource(R.drawable.bg_panel);
        scroll.setPadding(p.dp(8), p.dp(8), p.dp(8), p.dp(8));
        scroll.setVisibility(View.GONE);
        p.listBox = new LinearLayout(p.activity);
        p.listBox.setOrientation(LinearLayout.VERTICAL);

        scroll.addView(p.listBox, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        p.listScroll = scroll;
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, p.dp(330));
        llp.gravity = Gravity.BOTTOM;
        llp.setMargins(p.dp(8), 0, p.dp(8), p.dp(96));
        p.panel.addView(scroll, llp);
    }

    static void buildBottomBar(AmapMapPanel p) {
        LinearLayout bottomWrap = new LinearLayout(p.activity);
        bottomWrap.setOrientation(LinearLayout.VERTICAL);
        bottomWrap.setPadding(p.dp(8), p.dp(6), p.dp(8), p.dp(10));

        LinearLayout rowBar = new LinearLayout(p.activity);
        rowBar.setOrientation(LinearLayout.HORIZONTAL);
        rowBar.setGravity(Gravity.CENTER_VERTICAL);

        Button backBtn = p.mkSmallBtn(MapText.backGlyph());
        backBtn.setTextSize(20f);
        backBtn.setOnClickListener(v -> p.goBackOrClose());
        LinearLayout.LayoutParams bklp = new LinearLayout.LayoutParams(p.dp(42), p.dp(42));
        bklp.setMargins(0, 0, p.dp(6), 0);
        rowBar.addView(backBtn, bklp);

        p.toolBar = new LinearLayout(p.activity);
        p.toolBar.setOrientation(LinearLayout.HORIZONTAL);
        p.toolBar.setGravity(Gravity.CENTER_VERTICAL);
        p.trafficBtn = p.mkToolBtn(MapText.trafficBtnLabel(), v -> p.toggleTraffic());
        p.satelliteBtn = p.mkToolBtn(MapText.satelliteBtnLabel(), v -> p.toggleSatellite());
        p.locateBtn = p.mkToolBtn(MapText.locateBtnLabel(), v -> p.locateMe(null));
        p.toolBar.addView(p.trafficBtn);
        p.toolBar.addView(p.satelliteBtn);
        p.toolBar.addView(p.locateBtn);
        rowBar.addView(p.toolBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        bottomWrap.addView(rowBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.setMargins(0, p.dp(6), 0, 0);
        bottomWrap.addView(p.statusText, stlp);

        FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.gravity = Gravity.BOTTOM;
        p.panel.addView(bottomWrap, wlp);
    }
}
