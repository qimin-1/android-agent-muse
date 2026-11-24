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

    private void dlog(String msg) {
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

    private final Activity activity;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private FrameLayout panel;
    private WebView web;
    private ProgressBar progress;
    private TextView statusText;

    // ==== 网页登录账号记忆（2026-10-18 用户要求，r630 起实现在 BrowserLoginFlow）====
    // 面板只保留底部预填条本身；检测/预填/忘记与 JS 桥都在 BrowserLoginFlow 里。
    private TextView loginBar;

    private final BrowserLoginFlow loginFlow;

    private BrowserIslandView island;
    private volatile boolean visible = false;

    private volatile boolean pageLoading = false;

    private volatile String lastTitle = "";
    private volatile String lastUrl = "";

    private boolean barWasVisible = false;

    private static final long PACE_MIN_MS = 2200;
    private static final long PACE_JITTER_MS = 1800;

    private long lastActionAt = 0L;

    private long paceGate() {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            dlog(BrowserText.paceGateSkipped());
            return 0L;
        }
        long wait;
        synchronized (this) {
            long want = PACE_MIN_MS + (long) (Math.random() * PACE_JITTER_MS);
            long since = System.currentTimeMillis() - lastActionAt;
            wait = lastActionAt == 0L ? 0L : Math.max(0L, want - since);

            lastActionAt = System.currentTimeMillis() + wait;
        }
        if (wait > 0) {
            dlog(BrowserText.paceGateWaiting(wait));
            try { Thread.sleep(wait); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
        return wait;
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
    private void ensurePanel() {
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
        web = new WebView(activity);

        web.setBackgroundColor(0xFFFFFFFF);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setSupportZoom(true);

        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        ws.setSupportMultipleWindows(false);
        ws.setJavaScriptCanOpenWindowsAutomatically(false);
        ws.setUserAgentString(ws.getUserAgentString());

        // 表单/密码保存（2026-10-18 用户要求）。这两行**实测无效**，留着只是无害的显式声明：
        //  · setSavePassword 自 API 18 起废弃，且在该版本以上不再弹"保存密码"框；
        //  · 现代 Android 把这件事交给系统自动填充服务，而本机的「密码本」
        //    （com.coloros.codebook）实测接管不了我们的 WebView
        //    （在 saucedemo.com 完整登录过：无保存提示、重开无预填、app_webview 里搜不到）。
        // 所以真正的"记住密码"由本类自己实现：见下面的 LoginBridge + 底部预填条。
        // （WebViewDatabase.setFormDataSaved 在 API 35 已移除，这里不调用。）
        try {
            ws.setSaveFormData(true);
            ws.setSavePassword(true);
            dlog(BrowserText.formSaveEnabled());
        } catch (Throwable t) {
            dlog(BrowserText.formSaveFailed(String.valueOf(t)));
        }

        try {
            web.addJavascriptInterface(loginFlow.bridge(), "vcLogin");
        } catch (Throwable t) {
            dlog(BrowserText.loginBridgeFailed(String.valueOf(t)));
        }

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
        addProgressBar();
        addStatusText();
        addIsland();
        addBackButton();
        addLoginBar();
    }

    /** 顶部 3dp 细进度条（首页加载进度）。 */
    private void addProgressBar() {
        progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        plp.gravity = Gravity.TOP;
        panel.addView(progress, plp);
    }

    /** 进度条下面那条状态文字（白色半透明底）。 */
    private void addStatusText() {
        statusText = new TextView(activity);
        statusText.setTextSize(11.5f);
        statusText.setTextColor(color(R.color.text));
        statusText.setBackgroundColor(0xE6FFFFFF);
        statusText.setPadding(dp(14), dp(7), dp(14), dp(7));
        statusText.setVisibility(View.GONE);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.gravity = Gravity.TOP;
        slp.topMargin = dp(3);
        panel.addView(statusText, slp);
    }

    /** 顶部居中的 34dp 小岛（页面标题滚动条）。 */
    private void addIsland() {
        island = new BrowserIslandView(activity);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        ilp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        ilp.topMargin = dp(10);
        panel.addView(island, ilp);
        island.setVisibility(View.GONE);
    }

    /** 左下角「‹」返回键（悬浮 42dp）。 */
    private void addBackButton() {
        Button back = new Button(activity);
        back.setText("‹");
        back.setTextSize(20f);
        back.setAllCaps(false);
        back.setBackgroundResource(R.drawable.btn_secondary);
        back.setTextColor(color(R.color.text));
        back.setMinWidth(0);
        back.setMinimumWidth(0);
        back.setAlpha(0.72f);
        back.setPadding(0, 0, 0, dp(2));
        back.setOnClickListener(v -> goBackOrClose());
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(42), dp(42));
        blp.gravity = Gravity.BOTTOM | Gravity.START;
        blp.setMargins(dp(10), 0, 0, dp(14));
        panel.addView(back, blp);
    }

    /** 底部居中的「已存账号」预填条：点一下填，长按忘掉。 */
    private void addLoginBar() {
        loginBar = new TextView(activity);
        loginBar.setTextSize(12f);
        loginBar.setTextColor(color(R.color.text));
        loginBar.setBackgroundResource(R.drawable.btn_secondary);
        loginBar.setPadding(dp(14), dp(8), dp(14), dp(8));
        loginBar.setSingleLine(true);
        loginBar.setEllipsize(android.text.TextUtils.TruncateAt.END);
        loginBar.setAlpha(0.94f);
        loginBar.setVisibility(View.GONE);
        loginBar.setOnClickListener(v -> loginFlow.fillSavedLoginAsync());
        loginBar.setOnLongClickListener(v -> { loginFlow.confirmForgetLogin(); return true; });
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        glp.setMargins(dp(60), 0, dp(60), dp(16));
        panel.addView(loginBar, glp);
        loginFlow.bindBar(loginBar);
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
        if (TextUtils.isEmpty(url)) return "{\"ok\":false,\"error\":\"url is empty\"}";
        final String u = BrowserJs.normalizeUrl(url);

        long paced = paceGate();

        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final String[] got = {"", ""};
        navWaiter = new NavWaiter() {
            @Override public void onDone(String finalUrl, String err) {
                got[0] = finalUrl == null ? "" : finalUrl;
                got[1] = err == null ? "" : err;
                latch.countDown();
            }
        };
        openUrl(u, true);
        boolean finished;
        try {
            finished = latch.await(Math.max(1000, timeoutMs), java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            finished = false;
        }
        navWaiter = null;
        if (finished && (got[1] == null || got[1].isEmpty())) {
            String t = lastTitle == null ? "" : lastTitle;
            return "{\"ok\":true,\"url\":" + BrowserJs.jsonStr(got[0]) + ",\"title\":" + BrowserJs.jsonStr(t)
                    + ",\"note\":" + BrowserJs.jsonStr(BrowserText.openedNote(paced)) + "}";
        }
        if (!finished) {

            return "{\"ok\":false,\"pending\":true,\"url\":" + BrowserJs.jsonStr(u)
                    + ",\"error\":" + BrowserJs.jsonStr(BrowserText.pendingError(timeoutMs)) + "}";
        }
        return "{\"ok\":false,\"url\":" + BrowserJs.jsonStr(got[0]) + ",\"error\":" + BrowserJs.jsonStr(got[1]) + "}";
    }

    private interface NavWaiter {
        void onDone(String finalUrl, String error);
    }
    private volatile NavWaiter navWaiter;

    public void openUrl(final String url, final boolean show) {
        if (TextUtils.isEmpty(url)) return;
        dlog("openUrl(" + url + ", show=" + show
                + ") act=" + System.identityHashCode(activity)
                + " panelObj=" + System.identityHashCode(this)
                + " panelView=" + (panel == null ? "null" : System.identityHashCode(panel)));

        ui.post(() -> {
            ensurePanel();
            final String u = BrowserJs.normalizeUrl(url);

            if (statusText != null) {
                statusText.setText(BrowserText.opening(u));
                statusText.setVisibility(View.VISIBLE);
            }
            if (show) raisePanel();
            if (web == null) {
                return;
            }

            if (web.getWidth() == 0 || web.getHeight() == 0) {
                try {
                    panel.requestLayout();
                    web.requestLayout();
                } catch (Throwable ignored) { }
            }
            try {
                web.loadUrl(u);
            } catch (Throwable t) {
                Toast.makeText(activity, BrowserText.openFailed(String.valueOf(t.getMessage())), Toast.LENGTH_SHORT).show();
            }
        });
    }

    public void search(final String query) {
        if (TextUtils.isEmpty(query)) return;
        String engine = "https://www.bing.com/search?q=";
        try {
            String q = java.net.URLEncoder.encode(query.trim(), "UTF-8");
            openUrl(engine + q);
        } catch (Throwable t) {
            openUrl(engine + query.trim());
        }
    }

    public void openSmart(String input, boolean show) {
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

    public void showPanel() {
        ui.post(this::raisePanel);
    }

    public void raisePanel() {
        ensurePanel();
        dlog("raisePanel: thread=" + Thread.currentThread().getName()
                + " parent=" + panel.getParent());
        View bar = activity.findViewById(R.id.settingsBackBar);

        if (!visible && bar != null) {
            barWasVisible = bar.getVisibility() == View.VISIBLE;
        }
        panel.setVisibility(View.VISIBLE);
        panel.setAlpha(1f);
        setTouchable(true);
        visible = true;

        if (island != null) {
            island.requestLayout();
            island.refreshNow();
        }
        dlog("raisePanel done: alpha=" + panel.getAlpha()
                + " vis=" + panel.getVisibility()
                + " webSize=" + (web == null ? "null" : web.getWidth() + "x" + web.getHeight())
                + " parent=" + panel.getParent());
        bringPanelToFront("raise+0ms");

        ui.postDelayed(() -> bringPanelToFront("raise+600ms"), 600);

        if (statusText != null && !hasPage()) {
            statusText.setText(BrowserText.emptyStatus());
            statusText.setVisibility(View.VISIBLE);
        }
        try {
            if (web != null) {
                web.onResume();
                web.resumeTimers();
                web.requestLayout();
                web.invalidate();
            }
        } catch (Throwable ignored) { }

        if (bar != null) bar.setVisibility(View.GONE);

        if (hasPage()) loginFlow.startLoginDetect();
    }

    public void close() {
        ui.post(this::lowerPanel);
    }

    private void lowerPanel() {
        dlog("lowerPanel: stack=" + android.util.Log.getStackTraceString(new Throwable()));
        if (panel != null) {

            panel.setAlpha(0f);
            setTouchable(false);
        }
        visible = false;

        View bar = activity.findViewById(R.id.settingsBackBar);
        if (bar != null) bar.setVisibility(barWasVisible ? View.VISIBLE : View.GONE);
    }

    private void setTouchable(boolean on) {

        if (panel instanceof PassthroughFrame) ((PassthroughFrame) panel).setInterceptTouch(on);
        try {
            panel.setClickable(on);
            panel.setFocusable(on);
        } catch (Throwable ignored) { }
    }

    private void bringPanelToFront(String why) {
        if (panel == null) return;
        try {
            ViewGroup p = (ViewGroup) panel.getParent();
            if (p == null) { dlog("bringToFront(" + why + "): parent=null"); return; }
            int idx = p.indexOfChild(panel);
            int last = p.getChildCount() - 1;
            if (idx != last) {
                p.bringChildToFront(panel);
                dlog("bringToFront(" + why + "): " + idx + " -> " + p.indexOfChild(panel) + " (last=" + last + ")");
            } else {
                dlog("bringToFront(" + why + "): already top idx=" + idx);
            }
        } catch (Throwable t) {
            dlog("bringToFront(" + why + ") fail: " + t);
        }
    }

    private static class PassthroughFrame extends FrameLayout {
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
        final boolean[] ok = {false};

        paceGate();

        final String before = lastUrl == null ? "" : lastUrl;
        final java.util.concurrent.CountDownLatch l = new java.util.concurrent.CountDownLatch(1);
        ui.post(() -> {
            try {
                if (web != null && web.canGoBack()) {
                    web.goBack();
                    ok[0] = true;
                }
            } catch (Throwable ignored) { }
            l.countDown();
        });
        try { l.await(3, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
        if (ok[0]) waitNav(before, 2500);
        return ok[0];
    }

    public String currentInfo() {
        String t = lastTitle == null ? "" : lastTitle;
        String u = lastUrl == null ? "" : lastUrl;
        if (t.isEmpty() && u.isEmpty()) return BrowserText.currentInfoNone();
        return BrowserText.currentInfo(t, u);
    }

    public String readText(int maxChars) {

        if (web == null) return null;
        final int cap = maxChars <= 0 ? 6000 : Math.min(maxChars, 30000);
        String text = evalSync(
                "(function(){try{var t=document.body?document.body.innerText:'';"
                        + "return t.replace(/\\n{3,}/g,'\\n\\n').slice(0," + cap + ");}catch(e){return '';}})()",
                6000);
        if (text == null) return null;
        text = text.trim();
        return text.isEmpty() ? null : text;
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
        if (url == null || url.isEmpty()) return;
        final java.util.concurrent.CountDownLatch l = new java.util.concurrent.CountDownLatch(1);
        ui.post(() -> {
            try {
                if (web != null) web.loadUrl(url);
            } catch (Throwable ignored) { }
            l.countDown();
        });
        try { l.await(3, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
    }

    private String waitNav(String beforeUrl, long maxMs) {
        long step = 100;
        long waited = 0;
        boolean sawLoading = false;
        while (waited < maxMs) {
            if (pageLoading) sawLoading = true;
            String now = lastUrl == null ? "" : lastUrl;
            if (!now.equals(beforeUrl) && !now.isEmpty()) {
                if (!pageLoading) return BrowserText.navDone(now);
                sawLoading = true;
            }
            try { Thread.sleep(step); } catch (InterruptedException ignored) { }
            waited += step;
        }
        if (pageLoading || sawLoading) {
            return BrowserText.navStillLoading();
        }
        String now = lastUrl == null ? "" : lastUrl;
        if (!now.equals(beforeUrl) && !now.isEmpty()) {
            return BrowserText.navDoneAfterWait(now);
        }
        return BrowserText.navUnchanged();
    }

    public String listLinks(int limit) {
        if (web == null) return null;
        final int cap = limit <= 0 ? 40 : Math.min(limit, 120);
        final String js = "(function(){try{"
                + "function visible(el){var r=el.getBoundingClientRect();"
                + "if(r.width<1||r.height<1)return false;var s=getComputedStyle(el);"
                + "return s.visibility!=='hidden'&&s.display!=='none';}"
                + "var out=[],seen={};"
                + "var all=document.querySelectorAll('a,button,[role=button],input[type=submit]');"
                + "for(var i=0;i<all.length&&out.length<" + cap + ";i++){var el=all[i];"
                + "if(!visible(el))continue;"
                + "var t=(el.innerText||el.value||el.getAttribute('aria-label')||'').replace(/\\s+/g,' ').trim();"
                + "if(!t||t.length>60)continue;"
                + "var key=t+'|'+(el.href||'');if(seen[key])continue;seen[key]=1;"
                + "out.push(t+(el.href?(' -> '+String(el.href).slice(0,160)):''));}"
                + "return out.join('\\n');"
                + "}catch(e){return '';}})()";
        return evalSync(js, 5000);
    }

    private String evalSync(String js, long timeoutMs) {
        if (web == null) return null;
        final String[] out = new String[]{null};
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        ui.post(() -> {
            try {
                web.evaluateJavascript(js, value -> {
                    try {
                        if (value != null && !"null".equals(value)) {

                            out[0] = new org.json.JSONArray("[" + value + "]").optString(0, "");
                        }
                    } catch (Throwable ignored) { }
                    latch.countDown();
                });
            } catch (Throwable t) {
                latch.countDown();
            }
        });
        try { latch.await(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS); }
        catch (InterruptedException ignored) { }
        return out[0];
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
        ui.post(() -> {
            try {
                if (web != null) {
                    web.stopLoading();
                    web.loadUrl("about:blank");
                    web.destroy();
                    web = null;
                }
            } catch (Throwable ignored) { }
            try {
                if (panel != null) {
                    ViewGroup p = (ViewGroup) panel.getParent();
                    if (p != null) p.removeView(panel);
                }
            } catch (Throwable ignored) { }
            panel = null;
        });
    }
}

