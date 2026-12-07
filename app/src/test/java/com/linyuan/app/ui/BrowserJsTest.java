package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

/**
 * 浏览器面板的纯 JS 片段与转义（BrowserJs，0% → 实测）。
 *
 * <p>这一层最容易出安全问题：参数要嵌进注入脚本里，引号/换行/尖括号没转义就会破句甚至注入。
 * 所以把两种转义（JSON 字面量与 JS 单引号字面量）逐字符钉住，并把 URL 归一化与失败文案的
 * 分派也一起锁上。
 */
public class BrowserJsTest {

    @Test
    public void jsonStrEscapesQuotesAndControlChars() {
        assertEquals("\"\"", BrowserJs.jsonStr(null));
        assertEquals("\"abc\"", BrowserJs.jsonStr("abc"));
        assertEquals("\"a\\\"b\"", BrowserJs.jsonStr("a\"b"));
        assertEquals("\"a\\\\b\"", BrowserJs.jsonStr("a\\b"));
        assertEquals("\"a\\nb\"", BrowserJs.jsonStr("a\nb"));
        assertEquals("\"a\\rb\"", BrowserJs.jsonStr("a\rb"));
        assertEquals("\"a\\tb\"", BrowserJs.jsonStr("a\tb"));
        assertEquals("\"\\u0001\"", BrowserJs.jsonStr("\u0001"));
        assertEquals("中文原样保留", "\"预算\"", BrowserJs.jsonStr("预算"));
    }

    @Test
    public void jsStringEscapesSingleQuotesAndAngleBrackets() {
        assertEquals("''", BrowserJs.jsString(""));
        assertEquals("'abc'", BrowserJs.jsString("abc"));
        assertEquals("'a\\'b'", BrowserJs.jsString("a'b"));
        assertEquals("'a\\\\b'", BrowserJs.jsString("a\\b"));
        assertEquals("'a\\nb'", BrowserJs.jsString("a\nb"));
        assertEquals("'a\\rb'", BrowserJs.jsString("a\rb"));
        assertEquals("'\\u003cscript\\u003e'", BrowserJs.jsString("<script>"));
        assertEquals("双引号不用转义（外层是单引号）", "'a\"b'", BrowserJs.jsString("a\"b"));
    }

    @Test
    public void urlsGetHttpsWhenSchemeIsMissing() {
        assertEquals("https://example.com", BrowserJs.normalizeUrl("example.com"));
        assertEquals("https://example.com", BrowserJs.normalizeUrl("  example.com  "));
        assertEquals("http://example.com", BrowserJs.normalizeUrl("http://example.com"));
        assertEquals("已带协议就原样保留（不改大小写）",
                "HTTPS://example.com", BrowserJs.normalizeUrl("HTTPS://example.com"));
        assertEquals("ftp://files.example.com", BrowserJs.normalizeUrl("ftp://files.example.com"));
        assertEquals("自定义 scheme 也认", "myapp://open", BrowserJs.normalizeUrl("myapp://open"));
    }

    @Test
    public void urlEncodingIsUtf8() {
        assertEquals("URLEncoder 把空格编成 +（表单口径）", "a+b", BrowserJs.enc("a b"));
        assertEquals("%E9%A2%84%E7%AE%97", BrowserJs.enc("预算"));
        assertEquals("a%2Bb", BrowserJs.enc("a+b"));
    }

    @Test
    public void clickScriptEmbedsTheEscapedText() {
        String js = BrowserJs.clickByTextJs("O'Brien");

        assertTrue("脚本要包成 IIFE", js.startsWith("(function(){"));
        assertTrue("文本要按 JS 单引号字面量嵌入", js.contains("var want='O\\'Brien'.toLowerCase();"));
        assertTrue("找不到元素时返回 ok:false", js.contains("JSON.stringify({ok:false,n:cands.length})"));
        assertTrue("点成功要回报命中文案", js.contains("ok:true,hit:"));
        assertTrue("优先链接/按钮", js.contains("role") && js.contains("tagName"));
    }

    @Test
    public void typeScriptCarriesHintAndSubmitFlag() {
        String withSubmit = BrowserJs.typeIntoJs("预算", "搜索", true);
        assertTrue(withSubmit.contains("var want='预算'"));
        assertTrue(withSubmit.contains("hint='搜索'"));
        assertTrue(withSubmit.contains("submit=true"));
        assertTrue("写值要触发 input/change", withSubmit.contains("new Event('input'"));
        assertTrue("密码框要单独识别", withSubmit.contains("pw:true"));

        String noHint = BrowserJs.typeIntoJs("预算", null, false);
        assertTrue(noHint.contains("hint=''"));
        assertTrue(noHint.contains("submit=false"));
    }

    @Test
    public void clickFailureTextSplitsErrorFromNotFound() throws Exception {
        String err = BrowserJs.clickFailureText(new JSONObject().put("err", "boom"), "登录");
        assertTrue(err, err.contains("boom"));

        String notFound = BrowserJs.clickFailureText(new JSONObject().put("n", 7), "登录");
        assertTrue(notFound, notFound.contains("登录"));
        assertTrue("要报可点元素数量: " + notFound, notFound.contains("7"));
    }

    @Test
    public void typeFailureTextCoversEachReason() throws Exception {
        String pw = BrowserJs.typeIntoFailureText(new JSONObject().put("why", "password_only"));
        String ambiguous = BrowserJs.typeIntoFailureText(
                new JSONObject().put("why", "ambiguous").put("n", 3));
        String none = BrowserJs.typeIntoFailureText(new JSONObject().put("why", "no_field"));
        String other = BrowserJs.typeIntoFailureText(
                new JSONObject().put("why", "err").put("msg", "quota"));

        assertTrue("密码框单独提示", pw.length() > 0);
        assertTrue("歧义要带字段数: " + ambiguous, ambiguous.contains("3"));
        assertTrue("找不到输入框", none.length() > 0);
        assertTrue("其它错误带原文: " + other, other.contains("quota"));
        assertFalse("四条文案不能混成一句",
                pw.equals(ambiguous) || ambiguous.equals(none) || none.equals(other));
    }
}