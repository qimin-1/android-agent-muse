package com.linyuan.app.ui;

import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.data.AppDatabase;
import android.webkit.JavascriptInterface;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 网页登录账号记忆（r630 从 BrowserPanel 外提）。
 *
 * <p>为什么自己实现：WebSettings.setSavePassword 自 API 18 起废弃、且在该版本以上不再弹
 * 保存密码框；现代 Android 把这件事交给系统自动填充，而本机（ColorOS）的「密码本」实测
 * 接管不了我们的 WebView（登录成功、无保存提示、重开无预填）。所以只能在 App 自己做：
 * <ul>
 *   <li>页面出现可见的登录表单时，装一个 submit/click 钩子，把账号密码交给原生；</li>
 *   <li>原生按当前页面 URL 的 host 归属、用 SecretBox 加密后落 web_logins 表；</li>
 *   <li>下次再打开这个站点，底部浮一条「🔑 用「xxx」登录」，点一下就把账号密码填进表单
 *       （不自动提交 —— 用户自己点页面上的登录按钮，跟正常浏览器一样）。</li>
 * </ul>
 *
 * <p>安全边界：JavascriptInterface 只暴露 save（只写不读），host 由原生在调用时用
 * web.getUrl() 取，页面无法冒充别的站点，也读不回已存的密码。
 */
final class BrowserLoginFlow {

    interface Host {
        android.app.Activity activity();

        android.os.Handler ui();

        android.webkit.WebView web();

        String evalSync(String js, long timeoutMs);

        String lastUrl();

        void dlog(String msg);

        void dbg(String msg);
    }

    private final Host host;
    private TextView loginBar;
    private volatile String loginHost = "";
    private AppDatabase loginDb;

    BrowserLoginFlow(Host host) {
        this.host = host;
    }

    void bindBar(TextView bar) {
        this.loginBar = bar;
    }

    private android.app.Activity ctx() {
        return host.activity();
    }

    private android.os.Handler ui() {
        return host.ui();
    }

    private AppDatabase loginDb() {
        if (loginDb == null) {
            try { loginDb = new AppDatabase(ctx().getApplicationContext()); }
            catch (Throwable ignored) { }
        }
        return loginDb;
    }

    /** JS 桥：页面提交登录表单时把账号密码交过来。**只写不读**。 */
    final class Bridge {
        @JavascriptInterface
        public void save(String json) {
            host.dbg(BrowserText.bridgeSaveCalled(json == null ? -1 : json.length()));
            try {
                if (json == null || json.length() > 4000) {
                    return;
                }
                org.json.JSONObject o = new org.json.JSONObject(json);
                final String u0 = o.optString("u", "");
                final String p0 = o.optString("p", "");
                host.dbg(BrowserText.parseLengths(u0.length(), p0.length()));
                if (p0.isEmpty() || p0.length() > 512) {
                    return;
                }
                final String u = u0.length() > 256 ? u0.substring(0, 256) : u0;

                // host 由原生取（不信页面报的），且必须回到主线程读 WebView 的当前地址
                ui().post(() -> {
                    final String host = AppDatabase.hostOf(currentUrlSafe());
                    BrowserLoginFlow.this.host.dbg(BrowserText.currentAddress(currentUrlSafe(), host));
                    if (host.isEmpty()) {
                        return;
                    }
                    Thread t = new Thread(() -> {
                        try {
                            AppDatabase d = loginDb();
                            long row = d == null ? -1 : d.saveWebLogin(host, u, p0);
                            BrowserLoginFlow.this.host.dbg(BrowserText.writeResult(row));
                            BrowserLoginFlow.this.host.dlog(BrowserText.loginSaved(host, !u.isEmpty(), p0.length()));
                            ui().post(() -> Toast.makeText(ctx(),
                                    BrowserText.loginSavedToast(host),
                                    Toast.LENGTH_SHORT).show());
                        } catch (Throwable ex) {
                            BrowserLoginFlow.this.host.dbg(BrowserText.saveFailed(String.valueOf(ex)));
                            BrowserLoginFlow.this.host.dlog(BrowserText.saveLoginFailed(String.valueOf(ex)));
                        }
                    }, "vc-login-save");
                    t.setDaemon(true);
                    t.start();
                });
            } catch (Throwable t) {
                host.dbg(BrowserText.parseFailed(String.valueOf(t)));
                host.dlog(BrowserText.parseLoginFailed(String.valueOf(t)));
            }
        }
    }

    Bridge bridge() {
        return new Bridge();
    }

    private String currentUrlSafe() {
        try {
            android.webkit.WebView w = host.web();
            return w == null ? "" : w.getUrl();
        } catch (Throwable t) { return ""; }
    }

    void startLoginDetect() {
        try {
            Thread t = new Thread(this::detectLoginForm, "vc-login-detect");
            t.setDaemon(true);
            t.start();
        } catch (Throwable ignored) { }
    }

    void hideLoginBar() {
        ui().post(() -> {
            if (loginBar != null) {
                loginBar.setVisibility(android.view.View.GONE);
            }
        });
    }

    private void showLoginBar(final String who) {
        ui().post(() -> {
            if (loginBar == null) {
                return;
            }
            loginBar.setText(BrowserText.loginBar(who));
            loginBar.setVisibility(android.view.View.VISIBLE);
        });
    }

    /**
     * 检测当前页面有没有可见的登录表单；顺手装好"提交时把账号密码交过来"的钩子。
     * 有表单 + 这个站点存过账号 → 浮出预填条。**必须在非主线程调用**（evalSync 会阻塞）。
     */
    private void detectLoginForm() {
        if (host.web() == null) {
            return;
        }
        final String host = AppDatabase.hostOf(this.host.lastUrl() == null ? "" : this.host.lastUrl());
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
        String raw = this.host.evalSync(js, 4000);
        String bridge = this.host.evalSync("(typeof window.vcLogin)", 3000);
        this.host.dbg(BrowserText.detectResult(host, raw, bridge));
        if (raw == null || raw.startsWith("none")) {
            hideLoginBar();
            return;
        }

        AppDatabase.WebLogin w = null;
        try {
            AppDatabase d = loginDb();
            if (d != null) {
                w = d.findWebLoginByHost(host);
            }
        } catch (Throwable ignored) { }
        boolean usable = w != null && ((w.username != null && !w.username.isEmpty())
                || (w.password != null && !w.password.isEmpty()));
        if (!usable) {
            hideLoginBar();
            return;
        }
        loginHost = host;
        showLoginBar(w.username == null || w.username.isEmpty() ? BrowserText.savedAccountLabel() : w.username);
    }

    void fillSavedLoginAsync() {
        final String host = loginHost;
        if (host.isEmpty()) {
            return;
        }
        try {
            Thread t = new Thread(() -> fillSavedLogin(host), "vc-login-fill");
            t.setDaemon(true);
            t.start();
        } catch (Throwable ignored) { }
    }

    /** 把已存的账号密码填进当前页面的登录表单。**不自动提交**。非主线程调用。 */
    private void fillSavedLogin(String host) {
        AppDatabase.WebLogin w = lookupSavedLogin(host);
        if (w == null || w.password == null || w.password.isEmpty()) {
            hideLoginBar();
            return;
        }
        final String ju = w.username == null ? "" : w.username;
        final String jp = w.password;

        String raw = this.host.evalSync(buildLoginFillJs(ju, jp), 5000);
        if (!loginFillSucceeded(raw)) {
            ui().post(() -> Toast.makeText(ctx(),
                    BrowserText.loginFormNotFound(),
                    Toast.LENGTH_SHORT).show());
            return;
        }
        markLoginUsed(host);
        hideLoginBar();
        ui().post(() -> Toast.makeText(ctx(), BrowserText.loginFilled(),
                Toast.LENGTH_SHORT).show());
        this.host.dlog(BrowserText.loginFilledLog(host));
    }

    /** 查这个站点存过的账号；查不到或出错都返回 null。 */
    private AppDatabase.WebLogin lookupSavedLogin(String host) {
        AppDatabase.WebLogin w = null;
        try {
            AppDatabase d = loginDb();
            if (d != null) {
                w = d.findWebLoginByHost(host);
            }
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
                + "if(" + (ju.isEmpty() ? "false" : "true") + "&&u)set(u," + BrowserJs.jsString(ju) + ");"
                + "set(pw," + BrowserJs.jsString(jp) + ");"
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
            if (d != null) {
                d.bumpWebLoginUse(host);
            }
        } catch (Throwable ignored) { }
    }

    /** 长按预填条 → 忘掉这个站点的登录账号。 */
    void confirmForgetLogin() {
        final String target = loginHost.isEmpty()
                ? AppDatabase.hostOf(host.lastUrl() == null ? "" : host.lastUrl()) : loginHost;
        if (target.isEmpty()) {
            return;
        }
        try {
            StyledDialog.confirm(ctx(), BrowserText.forgetLoginTitle(),
                    BrowserText.forgetLoginMessage(target),
                    CommonLabels.delete(), true, () -> {
                        try {
                            AppDatabase d = loginDb();
                            if (d != null) {
                                d.deleteWebLoginByHost(target);
                            }
                        } catch (Throwable ignored) { }
                        loginHost = "";
                        hideLoginBar();
                        Toast.makeText(ctx(), BrowserText.loginDeletedToast(target),
                                Toast.LENGTH_SHORT).show();
                    });
        } catch (Throwable t) {
            this.host.dlog(BrowserText.forgetDialogFailed(String.valueOf(t)));
        }
    }
}