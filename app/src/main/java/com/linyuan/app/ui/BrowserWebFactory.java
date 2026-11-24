package com.linyuan.app.ui;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.webkit.WebSettings;
import android.webkit.WebView;

import java.util.function.Consumer;

/**
 * 新建面板 WebView 并套上安全设置（L-010 从 BrowserPanel 外提）。
 *
 * <p>安全边界：JS 打开、DomStorage、缩放可用；文件/内容访问关闭，混合内容一律拦截，
 * 多窗口与 JS 弹窗关闭。表单/密码保存的两行是历史声明（实测无效），保留只为显式。
 */
final class BrowserWebFactory {

    private BrowserWebFactory() { }

    @SuppressLint("SetJavaScriptEnabled")
    static WebView create(Activity activity, Object loginBridge, Consumer<String> log) {
        WebView web = new WebView(activity);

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
        // 所以真正的"记住密码"由 BrowserPanel 自己实现：见 LoginBridge + 底部预填条。
        // （WebViewDatabase.setFormDataSaved 在 API 35 已移除，这里不调用。）
        try {
            ws.setSaveFormData(true);
            ws.setSavePassword(true);
            log.accept(BrowserText.formSaveEnabled());
        } catch (Throwable t) {
            log.accept(BrowserText.formSaveFailed(String.valueOf(t)));
        }

        try {
            web.addJavascriptInterface(loginBridge, "vcLogin");
        } catch (Throwable t) {
            log.accept(BrowserText.loginBridgeFailed(String.valueOf(t)));
        }

        return web;
    }
}