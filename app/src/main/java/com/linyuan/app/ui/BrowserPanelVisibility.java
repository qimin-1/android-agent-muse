package com.linyuan.app.ui;

import android.view.View;
import android.view.ViewGroup;

/** 浏览器面板的显隐与层级：抬升/落下、触摸拦截、置顶与销毁。V3-014 从 BrowserPanel 外提。 */
final class BrowserPanelVisibility {

    private final BrowserPanel p;

    BrowserPanelVisibility(BrowserPanel p) {
        this.p = p;
    }

    void showPanel() {
        p.ui.post(this::raisePanel);
    }

    void raisePanel() {
        p.ensurePanel();
        p.dlog("raisePanel: thread=" + Thread.currentThread().getName()
                + " parent=" + p.panel.getParent());
        View bar = p.activity.findViewById(com.linyuan.app.R.id.settingsBackBar);

        if (!p.visible && bar != null) {
            p.barWasVisible = bar.getVisibility() == View.VISIBLE;
        }
        p.panel.setVisibility(View.VISIBLE);
        p.panel.setAlpha(1f);
        setTouchable(true);
        p.visible = true;

        if (p.island != null) {
            p.island.requestLayout();
            p.island.refreshNow();
        }
        p.dlog("raisePanel done: alpha=" + p.panel.getAlpha()
                + " vis=" + p.panel.getVisibility()
                + " webSize=" + (p.web == null ? "null" : p.web.getWidth() + "x" + p.web.getHeight())
                + " parent=" + p.panel.getParent());
        bringPanelToFront("raise+0ms");

        p.ui.postDelayed(() -> bringPanelToFront("raise+600ms"), 600);

        if (p.statusText != null && !p.hasPage()) {
            p.statusText.setText(BrowserText.emptyStatus());
            p.statusText.setVisibility(View.VISIBLE);
        }
        try {
            if (p.web != null) {
                p.web.onResume();
                p.web.resumeTimers();
                p.web.requestLayout();
                p.web.invalidate();
            }
        } catch (Throwable ignored) { }

        if (bar != null) {
            bar.setVisibility(View.GONE);
        }

        if (p.hasPage()) {
            p.loginFlow.startLoginDetect();
        }
    }

    void close() {
        p.ui.post(this::lowerPanel);
    }

    private void lowerPanel() {
        p.dlog("lowerPanel: stack=" + android.util.Log.getStackTraceString(new Throwable()));
        if (p.panel != null) {

            p.panel.setAlpha(0f);
            setTouchable(false);
        }
        p.visible = false;

        View bar = p.activity.findViewById(com.linyuan.app.R.id.settingsBackBar);
        if (bar != null) {
            bar.setVisibility(p.barWasVisible ? View.VISIBLE : View.GONE);
        }
    }

    void setTouchable(boolean on) {

        if (p.panel instanceof BrowserPanel.PassthroughFrame) {
            ((BrowserPanel.PassthroughFrame) p.panel).setInterceptTouch(on);
        }
        try {
            p.panel.setClickable(on);
            p.panel.setFocusable(on);
        } catch (Throwable ignored) { }
    }

    private void bringPanelToFront(String why) {
        if (p.panel == null) {
            return;
        }
        try {
            ViewGroup parent = (ViewGroup) p.panel.getParent();
            if (parent == null) {
                p.dlog("bringToFront(" + why + "): parent=null");
                return;
            }
            int idx = parent.indexOfChild(p.panel);
            int last = parent.getChildCount() - 1;
            if (idx != last) {
                parent.bringChildToFront(p.panel);
                p.dlog("bringToFront(" + why + "): " + idx + " -> " + parent.indexOfChild(p.panel) + " (last=" + last + ")");
            } else {
                p.dlog("bringToFront(" + why + "): already top idx=" + idx);
            }
        } catch (Throwable t) {
            p.dlog("bringToFront(" + why + ") fail: " + t);
        }
    }

    void destroy() {
        p.ui.post(() -> {
            try {
                if (p.web != null) {
                    p.web.stopLoading();
                    p.web.loadUrl("about:blank");
                    p.web.destroy();
                    p.web = null;
                }
            } catch (Throwable ignored) { }
            try {
                if (p.panel != null) {
                    ViewGroup parent = (ViewGroup) p.panel.getParent();
                    if (parent != null) {
                        parent.removeView(p.panel);
                    }
                }
            } catch (Throwable ignored) { }
            p.panel = null;
        });
    }
}