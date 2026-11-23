package com.linyuan.app.ui;

/**
 * 内置浏览器的全部对外文案（r507 收口）。
 *
 * <p>分三类：① dlog/dbg 诊断行；② 面板内的状态条、提示条、弹窗与 Toast；③ 给模型的工具回包
 * 与人话说明（打开/点击/输入/导航等待）。WebView 里内联的 JS 与 JSON 键不在这里。
 *
 * <p>「已记住 host 的登录账号」这类文案会进 Toast，「忘掉登录账号」会把 host 拼进弹窗正文，
 * 改字必须同步改测试；不给这些字符串加逻辑。
 */
public final class BrowserText {

    private BrowserText() {
    }

    // ==== 诊断（dlog / dbg） ====

    public static String paceGateSkipped() {
        return "paceGate skipped: 在主线程上不等待（避免 ANR）";
    }

    public static String paceGateWaiting(long wait) {
        return "paceGate: 等 " + wait + "ms（人类节奏，防反爬）";
    }

    public static String formSaveEnabled() {
        return "表单/密码保存已开启（saveFormData/savePassword）";
    }

    public static String formSaveFailed(String t) {
        return "开启表单/密码保存失败（不影响浏览）: " + t;
    }

    public static String loginBridgeFailed(String t) {
        return "注册登录账号 JS 桥失败（不影响浏览）: " + t;
    }

    public static String bridgeSaveCalled(int jsonLen) {
        return "LoginBridge.save 被调用 json长度=" + jsonLen;
    }

    public static String parseLengths(int userLen, int pwLen) {
        return "  解析：用户名长度=" + userLen + " 密码长度=" + pwLen;
    }

    public static String currentAddress(String url, String host) {
        return "  当前地址=" + url + " → host=" + host;
    }

    public static String writeResult(long rowId) {
        return "  写库结果 rowId=" + rowId;
    }

    public static String loginSaved(String host, boolean hasUser, int pwLen) {
        return "登录账号已保存 host=" + host + " 用户名=" + (hasUser ? "(有)" : "(空)")
                + " 密码长度=" + pwLen;
    }

    public static String saveFailed(String ex) {
        return "  保存失败: " + ex;
    }

    public static String saveLoginFailed(String ex) {
        return "保存登录账号失败: " + ex;
    }

    public static String parseFailed(String t) {
        return "  解析失败: " + t;
    }

    public static String parseLoginFailed(String t) {
        return "解析登录表单数据失败: " + t;
    }

    public static String detectResult(String host, String raw, String bridge) {
        return "detectLoginForm host=" + host + " 结果=" + raw + " 桥=" + bridge;
    }

    public static String loginFilledLog(String host) {
        return "已填入登录账号 host=" + host;
    }

    public static String forgetDialogFailed(String t) {
        return "删除登录账号弹窗失败: " + t;
    }

    // ==== 面板内的状态条 / 提示条 / 弹窗 / Toast ====

    public static String loading(String url) {
        return "正在加载 " + url + " …";
    }

    public static String pageError(String d) {
        return "页面打不开：" + d;
    }

    public static String pageErrorStatus(String d) {
        return "打不开这个网页（" + d + "）。";
    }

    public static String loginBar(String who) {
        return "🔑 用「" + who + "」登录";
    }

    public static String savedAccountLabel() {
        return "已存的账号";
    }

    public static String loginSavedToast(String host) {
        return "已记住 " + host + " 的登录账号（加密存在本机）";
    }

    public static String loginFormNotFound() {
        return "没找到登录框（页面可能还没加载完，或登录框在弹层里）";
    }

    public static String loginFilled() {
        return "账号密码已填入，点页面上的登录按钮即可";
    }

    public static String forgetLoginTitle() {
        return "忘掉这个网站的登录账号？";
    }

    public static String forgetLoginMessage(String host) {
        return host + "\n\n密码是加密存在本机的，删掉之后就只剩这一次登录要重输。";
    }

    public static String loginDeletedToast(String host) {
        return "已删除 " + host + " 的登录账号";
    }

    public static String opening(String u) {
        return "正在打开 " + u + " …";
    }

    public static String openFailed(String msg) {
        return "打开失败：" + msg;
    }

    public static String emptyStatus() {
        return "还没有打开网页 —— 跟我说「搜一下 xxx」或「打开 xxx.com」就行。";
    }

    // ==== 工具回包（openUrlAndWait / currentInfo / click / waitNav / typeInto） ====

    public static String openedNote(long paced) {
        if (paced <= 0) {
            return "Opened.";
        }
        return "Opened. (waited " + (paced / 100) / 10.0 + "s between actions to look human)";
    }

    public static String pendingError(long timeoutMs) {
        return "Still not loaded after " + (timeoutMs / 1000) + "s (slow network or unresponsive site). "
                + "Use browser_read to check the outcome.";
    }

    public static String currentInfoNone() {
        return "The built-in browser has not opened any page yet.";
    }

    public static String currentInfo(String title, String url) {
        return "Current page: " + (title.isEmpty() ? "(no title)" : title) + "\nURL: " + url;
    }

    public static String clicked(String hit, String href, String nav) {
        return "Clicked \"" + hit + "\"" + (href.isEmpty() ? " (in-page element)" : " -> " + href)
                + ". " + nav;
    }

    public static String clickFailed(String err) {
        return "Click failed: " + err;
    }

    public static String clickNotFound(String text, int n) {
        return "No clickable \"" + text + "\" found on the page (the page has " + n
                + " clickable elements). Use browser_read to see what is actually on the page.";
    }

    public static String navDirectOpen(String nav2) {
        return "The click did not trigger navigation, so its target URL was opened directly. " + nav2;
    }

    public static String navNeither() {
        return "Neither the click nor opening the URL directly caused navigation (the link may require login or open in-site via JS). "
                + "Use browser_read to see the page's current state.";
    }

    public static String navDone(String url) {
        return "The page has navigated to " + url + "; browser_read can now read the new content.";
    }

    public static String navStillLoading() {
        return "The page is still navigating; **wait a moment before browser_read** (reading now would return the old page).";
    }

    public static String navDoneAfterWait(String url) {
        return "The page navigated to " + url + "; use browser_read for the new content.";
    }

    public static String navUnchanged() {
        return "The page URL did not change (it may expand in-page or show a popup, or the element did nothing when clicked). "
                + "Use browser_read or browser_links to check the current state.";
    }

    public static String typed(String text, String where, boolean submit) {
        return "Typed \"" + text + "\" into "
                + (where.isEmpty() ? "the input field" : "the \"" + where + "\" field")
                + (submit ? " and submitted it (the page should be refreshing/navigating)."
                        : " (not submitted yet; click the search button if needed).");
    }

    public static String typePasswordOnly() {
        return "This page only has a password field (or a protected login box). **Never fill in passwords** - leave it to the user.";
    }

    public static String typeAmbiguous(int n) {
        return "The page has " + n + " input fields and it is unclear which one to fill. "
                + "Specify which one via the into parameter (use the text or placeholder next to it, e.g. \"搜索\" or \"手机号\").";
    }

    public static String typeNoField() {
        return "No typeable input field found on this page.";
    }

    public static String typeFailed(String msg) {
        return "Input failed: " + msg;
    }
}