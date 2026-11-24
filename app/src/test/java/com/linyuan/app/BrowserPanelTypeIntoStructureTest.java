package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 234 轮对 BrowserPanel.typeInto 的拆分：原来 75 行里 49 行是内联 JS 字符串，剩下才是调用与
 * 文案，现在 JS 进 `typeIntoJs`、失败原因进 `typeIntoFailureText`，主方法只跑一次 evalSync 并分派。
 *
 * <p>网页输入是浏览器代理的写入口：候选只认可见且非禁用/只读的输入框、密码框永不填写、有提示词时
 * 按占位/aria/name/id 匹配、多字段无提示要报 ambiguous、赋值要绕开 React 的原生 setter 并派发
 * input+change、要提交时优先 requestSubmit 再 submit 最后补三个 Enter 键事件。
 */
public class BrowserPanelTypeIntoStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/BrowserPanel.java";

    /** r630 起纯 JS 片段与失败文案搬到 BrowserJs。 */
    private static final String REL_JS = "src/main/java/com/linyuan/app/ui/BrowserJs.java";

    private static final String SIG = "    public String typeInto(String text, String into, boolean submit) {";

    private static final String SIG_JS = "    static String typeIntoJs(String text, String into, boolean submit) {";

    private static final String SIG_FAIL = "    static String typeIntoFailureText(org.json.JSONObject o) {";

    private static final String[] MAIN = {
            "if (web == null || text == null) return null;",
            "paceGate();",
            "String raw = evalSync(BrowserJs.typeIntoJs(text, into, submit), 6000);",
            "if (raw == null) return null;",
            "try {",
            "org.json.JSONObject o = new org.json.JSONObject(raw);",
            "if (!o.optBoolean(\"ok\")) {",
            "return BrowserJs.typeIntoFailureText(o);",
            "}",
            "String where = o.optString(\"where\", \"\");",
            "return BrowserText.typed(text, where, submit);",
            "} catch (Throwable t) {",
            "return null;",
            "}",
    };

    private static List<String> cache;

    private static List<String> jsCache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readFrom(REL, "BrowserPanel.java");
    }

    private static synchronized List<String> jsLines() {
        if (jsCache != null) return jsCache;
        return jsCache = readFrom(REL_JS, "BrowserJs.java");
    }

    private static List<String> readFrom(String rel, String name) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return readLines(f);
            dir = dir.getParentFile();
        }
        fail(name + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<String> readLines(File f) {
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            List<String> out = new ArrayList<String>();
            for (String line : text.split("\n", -1)) {
                out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
            }
            return out;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static int signatureAt(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("signature appears more than once: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    private static String jsBodyText(String sig) {
        List<String> lines = jsLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyEvalsOnceAndDispatches() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("typeInto must stay small (was 75 lines): " + b.size(), b.size() <= 20);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerHoldsTheJs() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build JS", all.contains("querySelectorAll"));
        assertFalse("main must not know the failure copy", all.contains("Never fill in passwords"));
        assertFalse("main must not read why", all.contains("optString(\"why\")"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        // 面板内只剩主方法与跳转；脚本与失败文案在 BrowserJs 里按「先脚本后文案」排列
        List<String> js = jsLines();
        assertTrue("failure text must follow the JS builder",
                signatureAt(js, SIG_FAIL) > signatureAt(js, SIG_JS));
        assertTrue("main must still exist in the panel",
                signatureAt(sourceLines(), SIG) >= 0);
    }

    @Test
    public void jsKeepsCandidateFiltering() {
        String b = jsBodyText(SIG_JS);
        assertTrue(b.contains("document.querySelectorAll('input,textarea,[contenteditable=true]')"));
        assertTrue(b.contains("if(!visible(el))continue;"));
        assertTrue(b.contains("if(t==='hidden'||t==='submit'||t==='button'||t==='checkbox'||t==='radio'"));
        assertTrue(b.contains("||t==='file'||t==='image'||el.disabled||el.readOnly)continue;"));
        assertTrue(b.contains("if(t==='password'){cands.push({el:el,pw:true});continue;}"));
        assertTrue(b.contains("if(!cands.length)return JSON.stringify({ok:false,why:'no_field'});"));
    }

    @Test
    public void jsKeepsHintMatchAndAmbiguity() {
        String b = jsBodyText(SIG_JS);
        assertTrue(b.contains("if(hint){var hl=hint.toLowerCase();"));
        assertTrue(b.contains("cands[i].l.indexOf(hl)>=0"));
        assertTrue(b.contains("if(fields.length===1)pick=fields[0];"));
        assertTrue(b.contains("else if(fields.length>1)return JSON.stringify({ok:false,why:'ambiguous',n:fields.length});"));
        assertTrue(b.contains("if(pw)return JSON.stringify({ok:false,why:'password_only'});"));
    }

    @Test
    public void jsKeepsNativeSetterAndEvents() {
        String b = jsBodyText(SIG_JS);
        assertTrue(b.contains("if(el.getAttribute('contenteditable')==='true'){el.textContent=want;}"));
        assertTrue(b.contains("Object.getOwnPropertyDescriptor(proto,'value')"));
        assertTrue(b.contains("if(d&&d.set)d.set.call(el,want);else el.value=want;"));
        assertTrue(b.contains("el.dispatchEvent(new Event('input',{bubbles:true}));"));
        assertTrue(b.contains("el.dispatchEvent(new Event('change',{bubbles:true}));"));
    }

    @Test
    public void jsKeepsSubmitStrategies() {
        String b = jsBodyText(SIG_JS);
        assertTrue(b.contains("if(f&&f.requestSubmit){f.requestSubmit();submitted=true;}"));
        assertTrue(b.contains("else if(f&&f.submit){f.submit();submitted=true;}"));
        assertTrue(b.contains("['keydown','keypress','keyup'].forEach(function(ev){"));
        assertTrue(b.contains("keyCode:13,which:13,bubbles:true,cancelable:true"));
        assertTrue(b.contains("submitted:submitted});"));
        assertTrue(b.contains("catch(e){return JSON.stringify({ok:false,why:'err',msg:String(e)});}})()"));
    }

    @Test
    public void failureTextKeepsFourReasons() {
        String b = jsBodyText(SIG_FAIL);
        assertTrue(b.contains("if (\"password_only\".equals(why)) {"));
        assertTrue(b.contains("return BrowserText.typePasswordOnly();"));
        assertTrue(b.contains("if (\"ambiguous\".equals(why)) {"));
        assertTrue(b.contains("return BrowserText.typeAmbiguous(o.optInt(\"n\"));"));
        assertTrue(b.contains("if (\"no_field\".equals(why)) {"));
        assertTrue(b.contains("return BrowserText.typeNoField();"));
        assertTrue(b.contains("return BrowserText.typeFailed(o.optString(\"msg\", why));"));
    }

    @Test
    public void fileKeepsOneConsistentLineEnding() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    int crlf = text.split("\r\n", -1).length - 1;
                    int lf = text.split("\n", -1).length - 1;
                    if (crlf > 0) assertEquals("no bare LF lines allowed when CRLF is used", crlf, lf);
                    else assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("BrowserPanel.java not found");
    }
}