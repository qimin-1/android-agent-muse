package com.linyuan.app.ui;

/**
 * 浏览器面板的页面操作与同步桥：打开并等待、读正文、列链接、执行 JS、等待跳转、
 * 直接加载与页内后退。V3-014 从 BrowserPanel 外提，面板只保留门面与回调。
 */
final class BrowserPageOps {

    private static final long PACE_MIN_MS = 2200;
    private static final long PACE_JITTER_MS = 1800;

    private final BrowserPanel p;

    private long lastActionAt = 0L;

    BrowserPageOps(BrowserPanel p) {
        this.p = p;
    }

    long paceGate() {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            p.dlog(BrowserText.paceGateSkipped());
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
            p.dlog(BrowserText.paceGateWaiting(wait));
            try {
                Thread.sleep(wait);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        return wait;
    }

    String openUrlAndWait(final String url, long timeoutMs) {
        if (android.text.TextUtils.isEmpty(url)) {
            return "{\"ok\":false,\"error\":\"url is empty\"}";
        }
        final String u = BrowserJs.normalizeUrl(url);

        long paced = paceGate();

        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final String[] got = {"", ""};
        p.navWaiter = new BrowserPanel.NavWaiter() {
            @Override public void onDone(String finalUrl, String err) {
                got[0] = finalUrl == null ? "" : finalUrl;
                got[1] = err == null ? "" : err;
                latch.countDown();
            }
        };
        p.openUrl(u, true);
        boolean finished;
        try {
            finished = latch.await(Math.max(1000, timeoutMs), java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            finished = false;
        }
        p.navWaiter = null;
        if (finished && (got[1] == null || got[1].isEmpty())) {
            String t = p.lastTitle == null ? "" : p.lastTitle;
            return "{\"ok\":true,\"url\":" + BrowserJs.jsonStr(got[0]) + ",\"title\":" + BrowserJs.jsonStr(t)
                    + ",\"note\":" + BrowserJs.jsonStr(BrowserText.openedNote(paced)) + "}";
        }
        if (!finished) {

            return "{\"ok\":false,\"pending\":true,\"url\":" + BrowserJs.jsonStr(u)
                    + ",\"error\":" + BrowserJs.jsonStr(BrowserText.pendingError(timeoutMs)) + "}";
        }
        return "{\"ok\":false,\"url\":" + BrowserJs.jsonStr(got[0]) + ",\"error\":" + BrowserJs.jsonStr(got[1]) + "}";
    }

    String readText(int maxChars) {

        if (p.web == null) {
            return null;
        }
        final int cap = maxChars <= 0 ? 6000 : Math.min(maxChars, 30000);
        String text = evalSync(
                "(function(){try{var t=document.body?document.body.innerText:'';"
                        + "return t.replace(/\\n{3,}/g,'\\n\\n').slice(0," + cap + ");}catch(e){return '';}})()",
                6000);
        if (text == null) {
            return null;
        }
        text = text.trim();
        return text.isEmpty() ? null : text;
    }

    String listLinks(int limit) {
        if (p.web == null) {
            return null;
        }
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

    String evalSync(String js, long timeoutMs) {
        if (p.web == null) {
            return null;
        }
        final String[] out = new String[]{null};
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        p.ui.post(() -> {
            try {
                p.web.evaluateJavascript(js, value -> {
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

    void loadUrl(String url) {
        if (url == null || url.isEmpty()) {
            return;
        }
        final java.util.concurrent.CountDownLatch l = new java.util.concurrent.CountDownLatch(1);
        p.ui.post(() -> {
            try {
                if (p.web != null) {
                    p.web.loadUrl(url);
                }
            } catch (Throwable ignored) { }
            l.countDown();
        });
        try { l.await(3, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
    }

    String waitNav(String beforeUrl, long maxMs) {
        long step = 100;
        long waited = 0;
        boolean sawLoading = false;
        while (waited < maxMs) {
            if (p.pageLoading) {
                sawLoading = true;
            }
            String now = p.lastUrl == null ? "" : p.lastUrl;
            if (!now.equals(beforeUrl) && !now.isEmpty()) {
                if (!p.pageLoading) {
                    return BrowserText.navDone(now);
                }
                sawLoading = true;
            }
            try { Thread.sleep(step); } catch (InterruptedException ignored) { }
            waited += step;
        }
        if (p.pageLoading || sawLoading) {
            return BrowserText.navStillLoading();
        }
        String now = p.lastUrl == null ? "" : p.lastUrl;
        if (!now.equals(beforeUrl) && !now.isEmpty()) {
            return BrowserText.navDoneAfterWait(now);
        }
        return BrowserText.navUnchanged();
    }

    boolean goBackInPage() {
        final boolean[] ok = {false};

        paceGate();

        final String before = p.lastUrl == null ? "" : p.lastUrl;
        final java.util.concurrent.CountDownLatch l = new java.util.concurrent.CountDownLatch(1);
        p.ui.post(() -> {
            try {
                if (p.web != null && p.web.canGoBack()) {
                    p.web.goBack();
                    ok[0] = true;
                }
            } catch (Throwable ignored) { }
            l.countDown();
        });
        try { l.await(3, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
        if (ok[0]) {
            waitNav(before, 2500);
        }
        return ok[0];
    }
}