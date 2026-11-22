package com.linyuan.app.ui;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.SecretBox;
import com.linyuan.app.core.StyledDialog;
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
import android.webkit.JavascriptInterface;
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

    // ==== 网页登录账号记忆（2026-10-18 用户要求）====
    // 为什么自己实现：WebSettings.setSavePassword 自 API 18 起废弃、且在该版本以上不再弹
    // 保存密码框；现代 Android 把这件事交给系统自动填充，而本机（ColorOS）的「密码本」实测
    // 接管不了我们这个 WebView（登录成功、无保存提示、重开无预填）。所以只能在 App 自己做：
    //   · 页面出现可见的登录表单时，装一个 submit/click 钩子，把账号密码交给原生；
    //   · 原生按**当前页面 URL 的 host** 归属、用 SecretBox 加密后落 web_logins 表；
    //   · 下次再打开这个站点，底部浮一条「🔑 用「xxx」登录」，点一下就把账号密码填进表单
    //     （不自动提交 —— 用户自己点页面上的登录按钮，跟正常浏览器一样）。
    //
    // 安全边界：JavascriptInterface 只暴露 save（只写不读），host 由原生在调用时用
    // web.getUrl() 取，页面无法冒充别的站点，也读不回已存的密码。
    private TextView loginBar;
    private volatile String loginHost = "";
    private AppDatabase loginDb;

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
            dlog("paceGate skipped: 在主线程上不等待（避免 ANR）");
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
            dlog("paceGate: 等 " + wait + "ms（人类节奏，防反爬）");
            try { Thread.sleep(wait); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
        return wait;
    }

    public BrowserPanel(Activity activity) {
        this.activity = activity;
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
            dlog("表单/密码保存已开启（saveFormData/savePassword）");
        } catch (Throwable t) {
            dlog("开启表单/密码保存失败（不影响浏览）: " + t);
        }

        try {
            web.addJavascriptInterface(new LoginBridge(), "vcLogin");
        } catch (Throwable t) {
            dlog("注册登录账号 JS 桥失败（不影响浏览）: " + t);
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
        hideLoginBar();

        ui.post(() -> {
            if (statusText != null) {
                statusText.setText("正在加载 " + url + " …");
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
                        "页面打不开：" + d);
            } catch (Throwable ignored) { }
            ui.post(() -> {
                if (statusText != null) {
                    statusText.setText("打不开这个网页（" + d + "）。");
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
        startLoginDetect();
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
        loginBar.setOnClickListener(v -> fillSavedLoginAsync());
        loginBar.setOnLongClickListener(v -> { confirmForgetLogin(); return true; });
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        glp.setMargins(dp(60), 0, dp(60), dp(16));
        panel.addView(loginBar, glp);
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

    private AppDatabase loginDb() {
        if (loginDb == null) {
            try { loginDb = new AppDatabase(activity.getApplicationContext()); }
            catch (Throwable ignored) { }
        }
        return loginDb;
    }

    /** JS 桥：页面提交登录表单时把账号密码交过来。**只写不读**。 */
    private class LoginBridge {
        @JavascriptInterface
        public void save(String json) {
            dbg("LoginBridge.save 被调用 json长度=" + (json == null ? -1 : json.length()));
            try {
                if (json == null || json.length() > 4000) return;
                org.json.JSONObject o = new org.json.JSONObject(json);
                final String u0 = o.optString("u", "");
                final String p0 = o.optString("p", "");
                dbg("  解析：用户名长度=" + u0.length() + " 密码长度=" + p0.length());
                if (p0.isEmpty() || p0.length() > 512) return;
                final String u = u0.length() > 256 ? u0.substring(0, 256) : u0;

                // host 由原生取（不信页面报的），且必须回到主线程读 WebView 的当前地址
                ui.post(() -> {
                    final String host = AppDatabase.hostOf(currentUrlSafe());
                    dbg("  当前地址=" + currentUrlSafe() + " → host=" + host);
                    if (host.isEmpty()) return;
                    Thread t = new Thread(() -> {
                        try {
                            AppDatabase d = loginDb();
                            long row = d == null ? -1 : d.saveWebLogin(host, u, p0);
                            dbg("  写库结果 rowId=" + row);
                            dlog("登录账号已保存 host=" + host
                                    + " 用户名=" + (u.isEmpty() ? "(空)" : "(有)")
                                    + " 密码长度=" + p0.length());
                            ui.post(() -> Toast.makeText(activity,
                                    "已记住 " + host + " 的登录账号（加密存在本机）",
                                    Toast.LENGTH_SHORT).show());
                        } catch (Throwable ex) {
                            dbg("  保存失败: " + ex);
                            dlog("保存登录账号失败: " + ex);
                        }
                    }, "vc-login-save");
                    t.setDaemon(true);
                    t.start();
                });
            } catch (Throwable t) {
                dbg("  解析失败: " + t);
                dlog("解析登录表单数据失败: " + t);
            }
        }
    }

    private String currentUrlSafe() {
        try { return web == null ? "" : web.getUrl(); } catch (Throwable t) { return ""; }
    }

    private void startLoginDetect() {
        try {
            Thread t = new Thread(this::detectLoginForm, "vc-login-detect");
            t.setDaemon(true);
            t.start();
        } catch (Throwable ignored) { }
    }

    private void hideLoginBar() {
        ui.post(() -> { if (loginBar != null) loginBar.setVisibility(View.GONE); });
    }

    private void showLoginBar(final String who) {
        ui.post(() -> {
            if (loginBar == null) return;
            loginBar.setText("🔑 用「" + who + "」登录");
            loginBar.setVisibility(View.VISIBLE);
        });
    }

    /**
     * 检测当前页面有没有可见的登录表单；顺手装好"提交时把账号密码交过来"的钩子。
     * 有表单 + 这个站点存过账号 → 浮出预填条。**必须在非主线程调用**（evalSync 会阻塞）。
     */
    private void detectLoginForm() {
        if (web == null) return;
        final String host = AppDatabase.hostOf(lastUrl == null ? "" : lastUrl);
        final String js = "(function(){try{"
                + "function vis(el){var r=el.getBoundingClientRect();"
                + "if(r.width<1||r.height<1)return false;var s=getComputedStyle(el);"
                + "return s.visibility!=='hidden'&&s.display!=='none'&&s.opacity!=='0';}"
                + "var all=document.querySelectorAll('input'),pws=[],users=[];"
                + "for(var i=0;i<all.length;i++){var el=all[i];if(el.disabled||!vis(el))continue;"
                + "var t=(el.type||'text').toLowerCase();"
                + "if(t==='password')pws.push(el);"
                + "else if(t==='text'||t==='email'||t==='tel')users.push(el);}"
                + "if(!pws.length)return 'none';"
                + "var pw=pws[0],u=null,scope=pw.form?pw.form.querySelectorAll('input'):all;"
                + "for(var j=0;j<scope.length;j++){var el=scope[j];var t=(el.type||'text').toLowerCase();"
                + "if(t==='password'){if(el===pw)break;continue;}"
                + "if((t==='text'||t==='email'||t==='tel')&&vis(el))u=el;}"
                + "if(!u&&users.length)u=users[0];"
                + "window.__vcLoginPw=pw;window.__vcLoginUser=u;"
                + "if(!window.__vcLoginHook){window.__vcLoginHook=1;"
                + "var grab=function(){try{var uv=window.__vcLoginUser?window.__vcLoginUser.value:'';"
                + "var pv=window.__vcLoginPw?window.__vcLoginPw.value:'';"
                + "if(pv&&window.vcLogin)window.vcLogin.save(JSON.stringify({u:uv,p:pv}));"
                + "}catch(e){}};"
                + "if(pw.form){pw.form.addEventListener('submit',grab,true);"
                + "var bs=pw.form.querySelectorAll('button,input[type=submit]');"
                + "for(var k=0;k<bs.length;k++)bs[k].addEventListener('click',"
                + "function(){setTimeout(grab,60);},true);}}"
                + "return JSON.stringify({has:true,user:!!u});"
                + "}catch(e){return 'none';}})()";
        String raw = evalSync(js, 4000);
        String bridge = evalSync("(typeof window.vcLogin)", 3000);
        dbg("detectLoginForm host=" + host + " 结果=" + raw + " 桥=" + bridge);
        if (raw == null || raw.startsWith("none")) { hideLoginBar(); return; }

        AppDatabase.WebLogin w = null;
        try {
            AppDatabase d = loginDb();
            if (d != null) w = d.findWebLoginByHost(host);
        } catch (Throwable ignored) { }
        boolean usable = w != null && ((w.username != null && !w.username.isEmpty())
                || (w.password != null && !w.password.isEmpty()));
        if (!usable) { hideLoginBar(); return; }
        loginHost = host;
        showLoginBar(w.username == null || w.username.isEmpty() ? "已存的账号" : w.username);
    }

    private void fillSavedLoginAsync() {
        final String host = loginHost;
        if (host.isEmpty()) return;
        try {
            Thread t = new Thread(() -> fillSavedLogin(host), "vc-login-fill");
            t.setDaemon(true);
            t.start();
        } catch (Throwable ignored) { }
    }

    /** 把已存的账号密码填进当前页面的登录表单。**不自动提交**。非主线程调用。 */
    private void fillSavedLogin(String host) {
        AppDatabase.WebLogin w = lookupSavedLogin(host);
        if (w == null || w.password == null || w.password.isEmpty()) { hideLoginBar(); return; }
        final String ju = w.username == null ? "" : w.username;
        final String jp = w.password;

        String raw = evalSync(buildLoginFillJs(ju, jp), 5000);
        if (!loginFillSucceeded(raw)) {
            ui.post(() -> Toast.makeText(activity,
                    "没找到登录框（页面可能还没加载完，或登录框在弹层里）",
                    Toast.LENGTH_SHORT).show());
            return;
        }
        markLoginUsed(host);
        hideLoginBar();
        ui.post(() -> Toast.makeText(activity, "账号密码已填入，点页面上的登录按钮即可",
                Toast.LENGTH_SHORT).show());
        dlog("已填入登录账号 host=" + host);
    }

    /** 查这个站点存过的账号；查不到或出错都返回 null。 */
    private AppDatabase.WebLogin lookupSavedLogin(String host) {
        AppDatabase.WebLogin w = null;
        try {
            AppDatabase d = loginDb();
            if (d != null) w = d.findWebLoginByHost(host);
        } catch (Throwable ignored) { }
        return w;
    }

    /** 注入脚本：找可见密码框、必要时重找用户名框，用原生 setter 赋值并派发 input/change。 */
    private String buildLoginFillJs(String ju, String jp) {
        return "(function(){try{"
                + "function vis(el){var r=el.getBoundingClientRect();"
                + "if(r.width<1||r.height<1)return false;var s=getComputedStyle(el);"
                + "return s.visibility!=='hidden'&&s.display!=='none'&&s.opacity!=='0';}"
                + "function set(el,v){if(!el)return false;el.focus();"
                + "var proto=(el.tagName==='TEXTAREA')?window.HTMLTextAreaElement.prototype"
                + ":window.HTMLInputElement.prototype;"
                + "var d=Object.getOwnPropertyDescriptor(proto,'value');"
                + "if(d&&d.set)d.set.call(el,v);else el.value=v;"
                + "el.dispatchEvent(new Event('input',{bubbles:true}));"
                + "el.dispatchEvent(new Event('change',{bubbles:true}));return true;}"
                + "var pw=null,all=document.querySelectorAll('input');"
                + "for(var i=0;i<all.length;i++){var el=all[i];"
                + "if((el.type||'').toLowerCase()==='password'&&vis(el)&&!el.disabled){pw=el;break;}}"
                + "if(!pw)return JSON.stringify({ok:false,why:'nopw'});"
                // 用户名框现场再找一次：不能只靠检测那一趟缓存的 __vcLoginUser
                // （页面可能已经重绘/换过表单，那个引用会失效）。
                + "var u=window.__vcLoginUser||null;"
                + "if(!u||!u.isConnected){u=null;var sc=pw.form?pw.form.querySelectorAll('input'):all;"
                + "for(var j=0;j<sc.length;j++){var e2=sc[j];var t2=(e2.type||'text').toLowerCase();"
                + "if(t2==='password'){if(e2===pw)break;continue;}"
                + "if((t2==='text'||t2==='email'||t2==='tel')&&vis(e2)&&!e2.disabled){u=e2;break;}}"
                + "if(!u&&!pw.form){for(var k=0;k<all.length;k++){var e3=all[k];"
                + "var t3=(e3.type||'text').toLowerCase();"
                + "if((t3==='text'||t3==='email'||t3==='tel')&&vis(e3)&&!e3.disabled){u=e3;break;}}}}"
                + "if(" + (ju.isEmpty() ? "false" : "true") + "&&u)set(u," + jsString(ju) + ");"
                + "set(pw," + jsString(jp) + ");"
                + "return JSON.stringify({ok:true,user:!!u});"
                + "}catch(e){return JSON.stringify({ok:false,why:'err'});}})()";
    }

    /** 脚本回包里的 ok；回包为空或不是 JSON 都按失败处理。 */
    private static boolean loginFillSucceeded(String raw) {
        boolean ok = false;
        if (raw != null) {
            try { ok = new org.json.JSONObject(raw).optBoolean("ok"); } catch (Throwable ignored) { }
        }
        return ok;
    }

    /** 记一次使用（排序/统计用），失败不影响主流程。 */
    private void markLoginUsed(String host) {
        try {
            AppDatabase d = loginDb();
            if (d != null) d.bumpWebLoginUse(host);
        } catch (Throwable ignored) { }
    }

    /** 长按预填条 → 忘掉这个站点的登录账号。 */
    private void confirmForgetLogin() {
        final String host = loginHost.isEmpty()
                ? AppDatabase.hostOf(lastUrl == null ? "" : lastUrl) : loginHost;
        if (host.isEmpty()) return;
        try {
            StyledDialog.confirm(activity, "忘掉这个网站的登录账号？",
                    host + "\n\n密码是加密存在本机的，删掉之后就只剩这一次登录要重输。",
                    CommonLabels.delete(), true, () -> {
                        try {
                            AppDatabase d = loginDb();
                            if (d != null) d.deleteWebLoginByHost(host);
                        } catch (Throwable ignored) { }
                        loginHost = "";
                        hideLoginBar();
                        Toast.makeText(activity, "已删除 " + host + " 的登录账号",
                                Toast.LENGTH_SHORT).show();
                    });
        } catch (Throwable t) {
            dlog("删除登录账号弹窗失败: " + t);
        }
    }

    public void openUrl(final String url) {
        openUrl(url, true);
    }

    public String openUrlAndWait(final String url, long timeoutMs) {
        if (TextUtils.isEmpty(url)) return "{\"ok\":false,\"error\":\"url is empty\"}";
        final String u = normalizeUrl(url);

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
        String pacedNote = paced > 0 ? " (waited " + (paced / 100) / 10.0 + "s between actions to look human)" : "";
        if (finished && (got[1] == null || got[1].isEmpty())) {
            String t = lastTitle == null ? "" : lastTitle;
            return "{\"ok\":true,\"url\":" + jsonStr(got[0]) + ",\"title\":" + jsonStr(t)
                    + ",\"note\":" + jsonStr("Opened." + pacedNote) + "}";
        }
        if (!finished) {

            return "{\"ok\":false,\"pending\":true,\"url\":" + jsonStr(u)
                    + ",\"error\":\"Still not loaded after " + (timeoutMs / 1000) + "s (slow network or unresponsive site). "
                    + "Use browser_read to check the outcome.\"}";
        }
        return "{\"ok\":false,\"url\":" + jsonStr(got[0]) + ",\"error\":" + jsonStr(got[1]) + "}";
    }

    private static String jsonStr(String v) {
        if (v == null) return "\"\"";
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c == '\n') b.append("\\n");
            else if (c == '\r') b.append("\\r");
            else if (c == '\t') b.append("\\t");
            else if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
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
            final String u = normalizeUrl(url);

            if (statusText != null) {
                statusText.setText("正在打开 " + u + " …");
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
                Toast.makeText(activity, "打开失败：" + t.getMessage(), Toast.LENGTH_SHORT).show();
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
            if (!show) { openUrl("https://www.bing.com/search?q=" + enc(t), false); return; }
            search(t);
        }
    }

    private static String enc(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8"); } catch (Throwable t) { return s; }
    }

    private static String normalizeUrl(String url) {
        String u = url.trim();
        if (!u.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) u = "https://" + u;
        return u;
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
            statusText.setText("还没有打开网页 —— 跟我说「搜一下 xxx」或「打开 xxx.com」就行。");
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

        if (hasPage()) startLoginDetect();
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
        if (t.isEmpty() && u.isEmpty()) return "The built-in browser has not opened any page yet.";
        return "Current page: " + (t.isEmpty() ? "(no title)" : t) + "\nURL: " + u;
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
        final String js = clickByTextJs(text);
        String raw = evalSync(js, 5000);
        if (raw == null) return null;
        try {
            org.json.JSONObject o = new org.json.JSONObject(raw);
            if (!o.optBoolean("ok")) return clickFailureText(o, text);
            String href = o.optString("href", "");
            String hit = o.optString("hit", text);

            String nav = postClickNavigation(beforeUrl, href);

            return "Clicked \"" + hit + "\"" + (href.isEmpty() ? " (in-page element)" : " -> " + href) + ". " + nav;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 按可见文本找可点元素：完全匹配优先、其次是包含；同档优先链接/按钮、再取更短文案。 */
    private static String clickByTextJs(String text) {
        return "(function(){try{"
                + "var want=" + jsString(text) + ".toLowerCase();"
                + "function visible(el){if(!el)return false;var r=el.getBoundingClientRect();"
                + "if(r.width<1||r.height<1)return false;var s=getComputedStyle(el);"
                + "return s.visibility!=='hidden'&&s.display!=='none'&&s.opacity!=='0';}"
                + "var cands=[];"
                + "var all=document.querySelectorAll('a,button,input[type=submit],input[type=button],"
                + "[role=button],[onclick],summary,label');"
                + "for(var i=0;i<all.length;i++){var el=all[i];if(!visible(el))continue;"
                + "var t=(el.innerText||el.value||el.getAttribute('aria-label')||el.title||'').trim();"
                + "if(!t)continue;cands.push({el:el,t:t,lt:t.toLowerCase()});}"
                + "function hit(c){return c.lt===want?0:(c.lt.indexOf(want)>=0?1:-1);}"

                + "function isLink(c){var n=c.el.tagName;return n==='A'||n==='BUTTON'"
                + "||(c.el.getAttribute&&c.el.getAttribute('role')==='button');}"
                + "var best=null,bi=-1;"
                + "for(var i=0;i<cands.length;i++){var k=hit(cands[i]);"
                + "if(k<0)continue;"
                + "if(best===null){best=cands[i];bi=i;continue;}"
                + "var kb=hit(best);"
                + "var better=false;"
                + "if(k<kb)better=true;"
                + "else if(k===kb){"
                + "  var cl=isLink(cands[i]),bl=isLink(best);"
                + "  if(cl&&!bl)better=true;"
                + "  else if(cl===bl&&cands[i].t.length<best.t.length)better=true;"
                + "}"
                + "if(better){best=cands[i];bi=i;}"
                + "if(bi<0)return JSON.stringify({ok:false,n:cands.length});"
                + "var el=cands[bi].el;"
                + "el.scrollIntoView({block:'center'});"
                + "el.click();"
                + "return JSON.stringify({ok:true,hit:cands[bi].t.slice(0,80),"
                + "href:(el.href||'').toString().slice(0,300),total:cands.length});"
                + "}catch(e){return JSON.stringify({ok:false,err:String(e)});}})()";
    }

    /** 点击失败的两条文案：脚本异常直说，找不到元素则报可点元素数量并指向 browser_read。 */
    private static String clickFailureText(org.json.JSONObject o, String text) {
        if (o.has("err")) return "Click failed: " + o.optString("err");
        return "No clickable \"" + text + "\" found on the page (the page has " + o.optInt("n")
                + " clickable elements). Use browser_read to see what is actually on the page.";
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
                nav = "The click did not trigger navigation, so its target URL was opened directly. " + nav2;
            } else {
                nav = "Neither the click nor opening the URL directly caused navigation (the link may require login or open in-site via JS). "
                        + "Use browser_read to see the page's current state.";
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
                if (!pageLoading) return "The page has navigated to " + now + "; browser_read can now read the new content.";
                sawLoading = true;
            }
            try { Thread.sleep(step); } catch (InterruptedException ignored) { }
            waited += step;
        }
        if (pageLoading || sawLoading) {
            return "The page is still navigating; **wait a moment before browser_read** (reading now would return the old page).";
        }
        String now = lastUrl == null ? "" : lastUrl;
        if (!now.equals(beforeUrl) && !now.isEmpty()) {
            return "The page navigated to " + now + "; use browser_read for the new content.";
        }
        return "The page URL did not change (it may expand in-page or show a popup, or the element did nothing when clicked). "
                + "Use browser_read or browser_links to check the current state.";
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
        String raw = evalSync(typeIntoJs(text, into, submit), 6000);
        if (raw == null) return null;
        try {
            org.json.JSONObject o = new org.json.JSONObject(raw);
            if (!o.optBoolean("ok")) {
                return typeIntoFailureText(o);
            }
            String where = o.optString("where", "");
            return "Typed \"" + text + "\" into " + (where.isEmpty() ? "the input field" : "the \"" + where + "\" field")
                    + (submit ? " and submitted it (the page should be refreshing/navigating)." : " (not submitted yet; click the search button if needed).");
        } catch (Throwable t) {
            return null;
        }
    }

    private static String typeIntoJs(String text, String into, boolean submit) {
        return "(function(){try{"
                + "var want=" + jsString(text) + ","
                + "hint=" + jsString(into == null ? "" : into) + ","
                + "submit=" + (submit ? "true" : "false") + ";"
                + "function visible(el){var r=el.getBoundingClientRect();"
                + "if(r.width<1||r.height<1)return false;var s=getComputedStyle(el);"
                + "return s.visibility!=='hidden'&&s.display!=='none';}"
                + "function labelOf(el){return ((el.placeholder||'')+' '+(el.getAttribute('aria-label')||'')"
                + "+' '+(el.name||'')+' '+(el.id||'')).toLowerCase();}"
                + "var all=document.querySelectorAll('input,textarea,[contenteditable=true]'),cands=[];"
                + "for(var i=0;i<all.length;i++){var el=all[i];"
                + "if(!visible(el))continue;"
                + "var t=(el.type||'').toLowerCase();"
                + "if(t==='hidden'||t==='submit'||t==='button'||t==='checkbox'||t==='radio'"
                + "||t==='file'||t==='image'||el.disabled||el.readOnly)continue;"
                + "if(t==='password'){cands.push({el:el,pw:true});continue;}"
                + "cands.push({el:el,pw:false,l:labelOf(el)});}"
                + "if(!cands.length)return JSON.stringify({ok:false,why:'no_field'});"
                + "var pick=null;"
                + "if(hint){var hl=hint.toLowerCase();"
                + "for(var i=0;i<cands.length;i++){if(!cands[i].pw&&cands[i].l.indexOf(hl)>=0){pick=cands[i];break;}}}"
                + "if(!pick){var fields=cands.filter(function(c){return !c.pw;});"
                + "if(fields.length===1)pick=fields[0];"
                + "else if(fields.length>1)return JSON.stringify({ok:false,why:'ambiguous',n:fields.length});}"
                + "if(!pick){var pw=cands.filter(function(c){return c.pw;}).length;"
                + "if(pw)return JSON.stringify({ok:false,why:'password_only'});"
                + "return JSON.stringify({ok:false,why:'no_field'});}"
                + "var el=pick.el;"
                + "el.focus();"
                + "if(el.getAttribute('contenteditable')==='true'){el.textContent=want;}"
                + "else{var proto=(el.tagName==='TEXTAREA')?window.HTMLTextAreaElement.prototype"
                + ":window.HTMLInputElement.prototype;"
                + "var d=Object.getOwnPropertyDescriptor(proto,'value');"
                + "if(d&&d.set)d.set.call(el,want);else el.value=want;}"
                + "el.dispatchEvent(new Event('input',{bubbles:true}));"
                + "el.dispatchEvent(new Event('change',{bubbles:true}));"
                + "var submitted=false;"
                + "if(submit){try{var f=el.form;"
                + "if(f&&f.requestSubmit){f.requestSubmit();submitted=true;}"
                + "else if(f&&f.submit){f.submit();submitted=true;}"
                + "}catch(e){}"
                + "if(!submitted){try{"
                + "['keydown','keypress','keyup'].forEach(function(ev){"
                + "el.dispatchEvent(new KeyboardEvent(ev,{key:'Enter',code:'Enter',"
                + "keyCode:13,which:13,bubbles:true,cancelable:true}));});"
                + "submitted=true;}catch(e){}}}"
                + "return JSON.stringify({ok:true,where:(el.placeholder||el.name||el.id||'').slice(0,60),"
                + "submitted:submitted});"
                + "}catch(e){return JSON.stringify({ok:false,why:'err',msg:String(e)});}})()";
    }

    private static String typeIntoFailureText(org.json.JSONObject o) {
        String why = o.optString("why");
        if ("password_only".equals(why)) {
            return "This page only has a password field (or a protected login box). **Never fill in passwords** - leave it to the user.";
        }
        if ("ambiguous".equals(why)) {
            return "The page has " + o.optInt("n") + " input fields and it is unclear which one to fill. "
                    + "Specify which one via the into parameter (use the text or placeholder next to it, e.g. \"搜索\" or \"手机号\").";
        }
        if ("no_field".equals(why)) return "No typeable input field found on this page.";
        return "Input failed: " + o.optString("msg", why);
    }

    private static String jsString(String s) {
        StringBuilder sb = new StringBuilder("'");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '\'': sb.append("\\'"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '<': sb.append("\\u003c"); break;
                case '>': sb.append("\\u003e"); break;
                default: sb.append(c);
            }
        }
        return sb.append("'").toString();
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

