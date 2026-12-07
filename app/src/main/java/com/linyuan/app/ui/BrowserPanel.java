package com.linyuan.app.ui;

import com.linyuan.app.R;
import com.linyuan.app.data.AppDatabase;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

public class BrowserPanel {

    private static final String TAG = "VC_BROWSER";

    public static void dlogStatic(android.content.Context ctx, String msg) {
        try { android.util.Log.i(TAG, msg); } catch (Throwable ignored) { }
    }

    void dlog(String msg) {
        dlogStatic(activity, msg);
    }

    /**
     * 把关键步骤写进文件（2026-10-18 加）。
     * 为什么：ColorOS 的 logcat 几十秒就被清空，登录记忆这条链路的失败
     * 在日志里完全看不到（设备上的既有教训）。写文件才查得动。
     */
    void dbg(String msg) {
        try {
            java.io.File f = new java.io.File(activity.getApplicationContext().getFilesDir(),
                    "web_login_debug.txt");
            if (f.length() > 200000) f.delete();
            java.io.FileWriter w = new java.io.FileWriter(f, true);
            w.write(new java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.CHINA)
                    .format(new java.util.Date()) + "  " + msg + "\n");
            w.close();
        } catch (Throwable ignored) { }
    }

final Activity activity;
    final Handler ui = new Handler(Looper.getMainLooper());

    private final BrowserNavigator nav = new BrowserNavigator(new BrowserNavigator.Host() {
        @Override public android.os.Handler ui() { return ui; }
        @Override public android.app.Activity activity() { return activity; }
        @Override public android.webkit.WebView web() { return web; }
        @Override public android.widget.FrameLayout panel() { return panel; }
        @Override public android.widget.TextView statusText() { return statusText; }
        @Override public void ensurePanel() { BrowserPanel.this.ensurePanel(); }
        @Override public void raisePanel() { BrowserPanel.this.raisePanel(); }
        @Override public void dlog(String msg) { BrowserPanel.this.dlog(msg); }
    });
    FrameLayout panel;
    WebView web;
    ProgressBar progress;
    TextView statusText;

    // ==== 网页登录账号记忆（2026-10-18 用户要求，r630 起实现在 BrowserLoginFlow）====
    // 面板只保留底部预填条本身；检测/预填/忘记与 JS 桥都在 BrowserLoginFlow 里。
    private BrowserOverlayViews overlays;

    final BrowserLoginFlow loginFlow;

    BrowserIslandView island;
    volatile boolean visible = false;

    volatile boolean pageLoading = false;

    volatile String lastUrl = "";
    volatile String lastTitle = "";

    boolean barWasVisible = false;

    private final BrowserPageOps ops = new BrowserPageOps(this);
    private final BrowserPanelVisibility visibility = new BrowserPanelVisibility(this);

    private long paceGate() {
        return ops.paceGate();
    }

    public BrowserPanel(Activity activity) {
        this.activity = activity;
        this.loginFlow = new BrowserLoginFlow(makeLoginHost());
    }

    /** 登录助手只需要「读地址、跑脚本、写日志、回主线程」四件事。 */
    private BrowserLoginFlow.Host makeLoginHost() {
        return new BrowserLoginFlow.Host() {
            @Override public Activity activity() { return activity; }

            @Override public Handler ui() { return ui; }

            @Override public WebView web() { return web; }

            @Override public String evalSync(String js, long timeoutMs) {
                return BrowserPanel.this.evalSync(js, timeoutMs);
            }

            @Override public String lastUrl() { return lastUrl; }

            @Override public void dlog(String msg) { BrowserPanel.this.dlog(msg); }

            @Override public void dbg(String msg) { BrowserPanel.this.dbg(msg); }
        };
    }

    private int color(int resId) {
        try {
            return activity.getResources().getColor(resId, activity.getTheme());
        } catch (Throwable t) {
            return 0xFF888888;
        }
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }

    public boolean isVisible() {
        return visible;
    }

    public BrowserIslandView island() {
        return island;
    }

    public boolean hasPage() {
        return web != null && (!lastUrl.isEmpty() || !lastTitle.isEmpty());
    }

    @SuppressLint("SetJavaScriptEnabled")
    void ensurePanel() {
        if (panel != null) {
            dlog("ensurePanel: reuse panel, parent=" + panel.getParent()
                    + " alpha=" + panel.getAlpha());
            return;
        }
        dlog("ensurePanel: creating, act=" + System.identityHashCode(activity)
                + " panelObj=" + System.identityHashCode(this));

        panel = new PassthroughFrame(activity);

        panel.setFitsSystemWindows(true);
        panel.setClickable(true);
        panel.setFocusable(true);

        createWebView();
        web.setWebViewClient(createWebViewClient());
        web.setWebChromeClient(createChromeClient());

        panel.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        addOverlayViews();
        attachPanelToRoot();
    }

    private void createWebView() {
        web = BrowserWebFactory.create(activity, loginFlow.bridge(), this::dlog);
    }

    private WebViewClient createWebViewClient() {
        return new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                return isAllowedNavigation(req);
            }

            @Override
            public void onPageStarted(WebView v, String url, Bitmap favicon) {
                handlePageStarted(url);
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest req, android.webkit.WebResourceError err) {
                handleReceivedError(req, err);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                handlePageFinished(v, url);
            }
        };
    }

    /** 只放行 http/https：intent:// 、tel: 这类会把面板带走，直接拦掉。 */
    private boolean isAllowedNavigation(WebResourceRequest req) {
        String u = (req == null || req.getUrl() == null) ? "" : req.getUrl().toString();

        if (!u.isEmpty() && !u.startsWith("http://") && !u.startsWith("https://")) {
            dlog("block non-http scheme: " + (u.length() > 120 ? u.substring(0, 120) : u));
            return true;
        }
        return false;
    }

    /** 开始加载：进度条回到 5%，收起登录条，状态栏写「正在加载 …」。 */
    private void handlePageStarted(String url) {
        if (progress != null) {
            progress.setVisibility(View.VISIBLE);
            progress.setProgress(5);
        }
        pageLoading = true;
        loginFlow.hideLoginBar();

        ui.post(() -> {
            if (statusText != null) {
                statusText.setText(BrowserText.loading(url));
                statusText.setVisibility(View.VISIBLE);
            }
        });
    }

    /** 主框架报错：先把等页面的 NavWaiter 叫醒（失败），再把原因写到状态栏。 */
    private void handleReceivedError(WebResourceRequest req, android.webkit.WebResourceError err) {
        if (req != null && req.isForMainFrame()) {
            final String d = err == null ? "" : String.valueOf(err.getDescription());
            pageLoading = false;
            try {
                NavWaiter w = navWaiter;
                if (w != null) w.onDone(req.getUrl() == null ? "" : req.getUrl().toString(),
                        BrowserText.pageError(d));
            } catch (Throwable ignored) { }
            ui.post(() -> {
                if (statusText != null) {
                    statusText.setText(BrowserText.pageErrorStatus(d));
                    statusText.setVisibility(View.VISIBLE);
                }
            });
        }
    }

    /** 加载完成：叫醒 NavWaiter（成功）、记 url/标题、收进度条，再去看有没有登录表单。 */
    private void handlePageFinished(WebView v, String url) {
        try {
            NavWaiter w = navWaiter;
            if (w != null) w.onDone(url, "");
        } catch (Throwable ignored) { }
        dlog("onPageFinished url=" + url
                + " panelAlpha=" + (panel == null ? -1 : panel.getAlpha())
                + " webSize=" + v.getWidth() + "x" + v.getHeight());
        if (progress != null) progress.setVisibility(View.GONE);
        pageLoading = false;

        ui.post(() -> {
            try {
                if (web != null) {
                    web.requestLayout();
                    web.invalidate();
                }
            } catch (Throwable ignored) { }
        });
        lastUrl = url == null ? "" : url;
        try {
            String t = v.getTitle();
            lastTitle = t == null ? "" : t;
        } catch (Throwable ignored) { }
        ui.post(() -> {
            if (statusText != null) statusText.setVisibility(View.GONE);
        });

        // 页面加载完了：看看有没有登录表单，有已存账号就浮出预填条。
        // 注意要放到别的线程 —— evalSync 会阻塞等回调，在主线程上会卡住 UI。
        loginFlow.startLoginDetect();
    }

    private WebChromeClient createChromeClient() {
        return new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int newProgress) {
                if (progress == null) return;
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                progress.setProgress(newProgress);
            }
        };
    }

    private void addOverlayViews() {
        overlays = new BrowserOverlayViews(activity, panel, loginFlow, this::goBackOrClose);
        overlays.addAll();
        progress = overlays.progress();
        statusText = overlays.statusText();
        island = overlays.island();
    }

    private void attachPanelToRoot() {
        ViewGroup rootContent = (ViewGroup) activity.findViewById(android.R.id.content);

        rootContent.addView(panel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        panel.setAlpha(0f);
        panel.setVisibility(View.VISIBLE);
        setTouchable(false);
        dlog("ensurePanel done: idx=" + rootContent.indexOfChild(panel)
                + " sib=" + rootContent.getChildCount() + " parentOk=" + (panel.getParent() == rootContent));
    }

    
    
    
    public void openUrl(final String url) {
        openUrl(url, true);
    }

    public String openUrlAndWait(final String url, long timeoutMs) {
        return ops.openUrlAndWait(url, timeoutMs);
    }

    interface NavWaiter {
        void onDone(String finalUrl, String error);
    }
    volatile NavWaiter navWaiter;

    public void openUrl(final String url, final boolean show) { nav.openUrl(url, show); }

    public void search(final String query) { nav.search(query); }

    public void openSmart(String input, boolean show) { nav.openSmart(input, show); }

    public void showPanel() {
        visibility.showPanel();
    }

    public void raisePanel() {
        visibility.raisePanel();
    }

    public void close() {
        visibility.close();
    }

    private void setTouchable(boolean on) {
        visibility.setTouchable(on);
    }

    static class PassthroughFrame extends FrameLayout {
        private boolean interceptTouch = true;
        PassthroughFrame(android.content.Context c) { super(c); }
        void setInterceptTouch(boolean on) { interceptTouch = on; }
        @Override
        public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
            if (!interceptTouch) return false;
            return super.dispatchTouchEvent(ev);
        }
    }

    private void goBackOrClose() {
        if (web != null && web.canGoBack()) web.goBack();
        else close();
    }

    public boolean handleBack() {
        if (!visible) return false;

        ui.post(() -> {
            if (web != null && web.canGoBack()) web.goBack();
            else close();
        });
        return true;
    }

    public boolean goBackInPage() {
        return ops.goBackInPage();
    }

    public String currentInfo() {
        String t = lastTitle == null ? "" : lastTitle;
        String u = lastUrl == null ? "" : lastUrl;
        if (t.isEmpty() && u.isEmpty()) return BrowserText.currentInfoNone();
        return BrowserText.currentInfo(t, u);
    }

    public String readText(int maxChars) {
        return ops.readText(maxChars);
    }

    public boolean canGoBack() {
        return web != null && web.canGoBack();
    }

    public boolean isLoading() {
        return pageLoading;
    }

    public String clickByText(String text) {
        if (web == null || TextUtils.isEmpty(text)) return null;

        paceGate();
        final String beforeUrl = lastUrl == null ? "" : lastUrl;
        final String js = BrowserJs.clickByTextJs(text);
        String raw = evalSync(js, 5000);
        if (raw == null) return null;
        try {
            org.json.JSONObject o = new org.json.JSONObject(raw);
            if (!o.optBoolean("ok")) return BrowserJs.clickFailureText(o, text);
            String href = o.optString("href", "");
            String hit = o.optString("hit", text);

            String nav = postClickNavigation(beforeUrl, href);

            return BrowserText.clicked(hit, href, nav);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 等点击带来的跳转；若没跳而 href 是外链，就直接打开并再等一次。 */
    private String postClickNavigation(String beforeUrl, String href) {
        String nav = waitNav(beforeUrl, 2500);

        String urlNow = lastUrl == null ? "" : lastUrl;
        if (urlNow.equals(beforeUrl) && !pageLoading
                && href.startsWith("http") && !href.equals(beforeUrl)) {
            loadUrl(href);
            String nav2 = waitNav(beforeUrl, 4000);
            if (!(lastUrl == null ? "" : lastUrl).equals(beforeUrl)) {
                nav = BrowserText.navDirectOpen(nav2);
            } else {
                nav = BrowserText.navNeither();
            }
        }
        return nav;
    }

    private void loadUrl(String url) {
        ops.loadUrl(url);
    }

    private String waitNav(String beforeUrl, long maxMs) {
        return ops.waitNav(beforeUrl, maxMs);
    }

    public String listLinks(int limit) {
        return ops.listLinks(limit);
    }

    private String evalSync(String js, long timeoutMs) {
        return ops.evalSync(js, timeoutMs);
    }

    public String typeInto(String text, String into, boolean submit) {
        if (web == null || text == null) return null;

        paceGate();
        String raw = evalSync(BrowserJs.typeIntoJs(text, into, submit), 6000);
        if (raw == null) return null;
        try {
            org.json.JSONObject o = new org.json.JSONObject(raw);
            if (!o.optBoolean("ok")) {
                return BrowserJs.typeIntoFailureText(o);
            }
            String where = o.optString("where", "");
            return BrowserText.typed(text, where, submit);
        } catch (Throwable t) {
            return null;
        }
    }

    public void destroy() {
        visibility.destroy();
    }
}

