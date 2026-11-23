package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 内置浏览器固定文案与工具回包的精确值（r507 收口）。 */
public class BrowserTextTest {

    @Test
    public void statusBarAndToastsAreExact() {
        assertEquals("正在加载 https://a.com …", BrowserText.loading("https://a.com"));
        assertEquals("页面打不开：ERR_CONNECTION_REFUSED", BrowserText.pageError("ERR_CONNECTION_REFUSED"));
        assertEquals("打不开这个网页（ERR_TIMED_OUT）。", BrowserText.pageErrorStatus("ERR_TIMED_OUT"));
        assertEquals("正在打开 https://b.com …", BrowserText.opening("https://b.com"));
        assertEquals("打开失败：boom", BrowserText.openFailed("boom"));
        assertEquals("还没有打开网页 —— 跟我说「搜一下 xxx」或「打开 xxx.com」就行。", BrowserText.emptyStatus());
    }

    @Test
    public void loginHintsAndDialogsAreExact() {
        assertEquals("🔑 用「me@a.com」登录", BrowserText.loginBar("me@a.com"));
        assertEquals("已存的账号", BrowserText.savedAccountLabel());
        assertEquals("已记住 a.com 的登录账号（加密存在本机）", BrowserText.loginSavedToast("a.com"));
        assertEquals("没找到登录框（页面可能还没加载完，或登录框在弹层里）", BrowserText.loginFormNotFound());
        assertEquals("账号密码已填入，点页面上的登录按钮即可", BrowserText.loginFilled());
        assertEquals("忘掉这个网站的登录账号？", BrowserText.forgetLoginTitle());
        assertEquals("a.com\n\n密码是加密存在本机的，删掉之后就只剩这一次登录要重输。",
                BrowserText.forgetLoginMessage("a.com"));
        assertEquals("已删除 a.com 的登录账号", BrowserText.loginDeletedToast("a.com"));
    }

    @Test
    public void loginLogLinesAreExact() {
        assertEquals("paceGate skipped: 在主线程上不等待（避免 ANR）", BrowserText.paceGateSkipped());
        assertEquals("paceGate: 等 1200ms（人类节奏，防反爬）", BrowserText.paceGateWaiting(1200));
        assertEquals("表单/密码保存已开启（saveFormData/savePassword）", BrowserText.formSaveEnabled());
        assertEquals("开启表单/密码保存失败（不影响浏览）: x", BrowserText.formSaveFailed("x"));
        assertEquals("LoginBridge.save 被调用 json长度=12", BrowserText.bridgeSaveCalled(12));
        assertEquals("  解析：用户名长度=3 密码长度=8", BrowserText.parseLengths(3, 8));
        assertEquals("  当前地址=https://a.com → host=a.com", BrowserText.currentAddress("https://a.com", "a.com"));
        assertEquals("  写库结果 rowId=7", BrowserText.writeResult(7));
        assertEquals("登录账号已保存 host=a.com 用户名=(有) 密码长度=8", BrowserText.loginSaved("a.com", true, 8));
        assertEquals("登录账号已保存 host=a.com 用户名=(空) 密码长度=8", BrowserText.loginSaved("a.com", false, 8));
        assertEquals("detectLoginForm host=a.com 结果=x 桥=y", BrowserText.detectResult("a.com", "x", "y"));
        assertEquals("已填入登录账号 host=a.com", BrowserText.loginFilledLog("a.com"));
    }

    @Test
    public void openAndInfoBodiesAreExact() {
        assertEquals("Opened.", BrowserText.openedNote(0));
        assertEquals("Opened. (waited 2.2s between actions to look human)", BrowserText.openedNote(2200));
        assertEquals("Still not loaded after 9s (slow network or unresponsive site). "
                + "Use browser_read to check the outcome.", BrowserText.pendingError(9000));
        assertEquals("The built-in browser has not opened any page yet.", BrowserText.currentInfoNone());
        assertEquals("Current page: 标题\nURL: https://a.com", BrowserText.currentInfo("标题", "https://a.com"));
        assertEquals("Current page: (no title)\nURL: https://a.com", BrowserText.currentInfo("", "https://a.com"));
    }

    @Test
    public void clickAndNavigationBodiesAreExact() {
        assertEquals("Clicked \"登录\" -> https://a.com/login. nav", BrowserText.clicked("登录", "https://a.com/login", "nav"));
        assertEquals("Clicked \"登录\" (in-page element). nav", BrowserText.clicked("登录", "", "nav"));
        assertEquals("Click failed: boom", BrowserText.clickFailed("boom"));
        assertEquals("No clickable \"登录\" found on the page (the page has 3 clickable elements). "
                + "Use browser_read to see what is actually on the page.", BrowserText.clickNotFound("登录", 3));
        assertEquals("The click did not trigger navigation, so its target URL was opened directly. nav2",
                BrowserText.navDirectOpen("nav2"));
        assertEquals("The page has navigated to https://b.com; browser_read can now read the new content.",
                BrowserText.navDone("https://b.com"));
        assertEquals("The page is still navigating; **wait a moment before browser_read** (reading now would return the old page).",
                BrowserText.navStillLoading());
        assertEquals("The page navigated to https://b.com; use browser_read for the new content.",
                BrowserText.navDoneAfterWait("https://b.com"));
    }

    @Test
    public void typingBodiesAreExact() {
        assertEquals("Typed \"猫\" into the \"搜索\" field and submitted it (the page should be refreshing/navigating).",
                BrowserText.typed("猫", "搜索", true));
        assertEquals("Typed \"x\" into the input field (not submitted yet; click the search button if needed).",
                BrowserText.typed("x", "", false));
        assertEquals("This page only has a password field (or a protected login box). **Never fill in passwords** - leave it to the user.",
                BrowserText.typePasswordOnly());
        assertEquals("The page has 3 input fields and it is unclear which one to fill. "
                        + "Specify which one via the into parameter (use the text or placeholder next to it, e.g. \"搜索\" or \"手机号\").",
                BrowserText.typeAmbiguous(3));
        assertEquals("No typeable input field found on this page.", BrowserText.typeNoField());
        assertEquals("Input failed: boom", BrowserText.typeFailed("boom"));
    }
}