package com.linyuan.app.ui;

import android.app.Activity;
import android.os.Handler;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 面板打开网址的三条入口（openUrl / search / openSmart）（L-010 从 BrowserPanel 外提）。
 *
 * <p>只负责「收起/抬起面板 + 交给 WebView 加载」；视图与加载状态仍由 {@link Host} 持有。
 */
final class BrowserNavigator {

    interface Host {
        Handler ui();

        Activity activity();

        WebView web();

        FrameLayout panel();

        TextView statusText();

        void ensurePanel();

        void raisePanel();

        void dlog(String msg);
    }

    private final Host host;

    BrowserNavigator(Host host) {
        this.host = host;
    }

    void openUrl(final String url, final boolean show) {
        if (android.text.TextUtils.isEmpty(url)) return;
        host.dlog("openUrl(" + url + ", show=" + show
                + ") act=" + System.identityHashCode(host.activity())
                + " panelObj=" + System.identityHashCode(host)
                + " panelView=" + (host.panel() == null ? "null" : System.identityHashCode(host.panel())));

        host.ui().post(() -> {
            host.ensurePanel();
            final String u = BrowserJs.normalizeUrl(url);

            TextView statusText = host.statusText();
            if (statusText != null) {
                statusText.setText(BrowserText.opening(u));
                statusText.setVisibility(View.VISIBLE);
            }
            if (show) host.raisePanel();
            WebView web = host.web();
            if (web == null) {
                return;
            }

            if (web.getWidth() == 0 || web.getHeight() == 0) {
                try {
                    host.panel().requestLayout();
                    web.requestLayout();
                } catch (Throwable ignored) { }
            }
            try {
                web.loadUrl(u);
            } catch (Throwable t) {
                Toast.makeText(host.activity(), BrowserText.openFailed(String.valueOf(t.getMessage())),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    void search(final String query) {
        if (android.text.TextUtils.isEmpty(query)) return;
        String engine = "https://www.bing.com/search?q=";
        try {
            String q = java.net.URLEncoder.encode(query.trim(), "UTF-8");
            openUrl(engine + q);
        } catch (Throwable t) {
            openUrl(engine + query.trim());
        }
    }

    void openSmart(String input, boolean show) {
        if (input == null) return;
        String t = input.trim();
        if (t.isEmpty()) return;
        boolean looksUrl = t.matches("(?i)^(https?://).*")
                || t.matches("^[\\w-]+(\\.[\\w-]+)+(/.*)?$")
                || t.matches("^localhost(:\\d+)?(/.*)?$");
        if (looksUrl) openUrl(t, show);
        else {
            if (!show) { openUrl("https://www.bing.com/search?q=" + BrowserJs.enc(t), false); return; }
            search(t);
        }
    }

    private void openUrl(String url) {
        openUrl(url, true);
    }
}