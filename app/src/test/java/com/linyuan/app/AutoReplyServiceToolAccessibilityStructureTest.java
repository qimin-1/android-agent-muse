package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * 锁住 AutoReplyService 里「无障碍工具」的结构（第 157 轮把 toolAccessibility 的 93 行
 * 10 个 case 拆成 10 个具名私有方法之后）。
 *
 * <p>为什么是「读源码」而不是跑逻辑：这个工具的每个分支都要真的按屏幕、真的打字、真的读屏，
 * JVM 单测里没有这些东西可注入；但**分派表、参数默认值、等待时长、对外文案**是可以钉死的，
 * 而且其中「模型看到的 action 枚举」与「代码实际分派的 action」必须一致 —— 这一条最值钱：
 * 少一个 action，模型就会调一个不存在的动作，用户那边表现为「工具不响应」。
 */
public class AutoReplyServiceToolAccessibilityStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/AutoReplyService.java";
    private static final String SIG = "    private String toolAccessibility(JSONObject args) throws Exception {";

    private static final List<String> ACTIONS = Arrays.asList(
            "tap", "swipe", "click_text", "back", "home", "read_screen",
            "type", "set_text", "copy_clipboard", "paste");

    private static final String[] HELPER_SIGS = {
        "    private String accessibilityTap(JSONObject args) throws Exception {",
        "    private String accessibilitySwipe(JSONObject args) throws Exception {",
        "    private String accessibilityClickText(JSONObject args) throws Exception {",
        "    private String accessibilityBack() throws Exception {",
        "    private String accessibilityHome() throws Exception {",
        "    private String accessibilityReadScreen() {",
        "    private String accessibilityType(JSONObject args) {",
        "    private String accessibilitySetText(JSONObject args) {",
        "    private String accessibilityCopyClipboard(JSONObject args) {",
        "    private String accessibilityPaste() throws Exception {",
    };

    /** 每个分支必须留下的语句（API 调用 + 等待 + 对外文案），一一对应。 */
    private static final String[][] REQUIRED = {
        {"AssistantAccessibilityService.tap(x, y);", "Thread.sleep(900);", "err(\"Tap failed\")"},
        {"AssistantAccessibilityService.swipe(x1, y1, x2, y2, dur);", "Thread.sleep(700);", "err(\"Swipe failed\")"},
        {"AssistantAccessibilityService.clickByText(text);", "Thread.sleep(900);", "err(\"click_text needs text\")"},
        {"AssistantAccessibilityService.goBack();", "Thread.sleep(900);", "err(\"Back failed\")"},
        {"AssistantAccessibilityService.goHome();", "Thread.sleep(800);", "err(\"Home failed\")"},
        {"AssistantAccessibilityService.getScreenText();", "t.length() > 3000", "No text can be read from this screen"},
        {"AssistantAccessibilityService.typeGradually(input, speed);", "ImeTypingChannel.type(this, st, input, speed, wantSend)", "err(\"type needs input\")"},
        {"AssistantAccessibilityService.setText(value)", "ImeTypingChannel.type(this, st2, value, 1, false)", "err(\"set_text needs value\")"},
        {"AssistantAccessibilityService.copyToClipboard(v);", "err(\"copy_clipboard needs value\")", "ok(\"Copied to clipboard\")"},
        {"AssistantAccessibilityService.paste();", "Thread.sleep(600);", "err(\"Paste failed: no input box found\")"},
    };

    private static List<String> sourceLines() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return readLines(f);
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return readLines(f2);
            dir = dir.getParentFile();
        }
        fail("AutoReplyService.java not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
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

    private static List<String> body(List<String> lines, String sig) {
        int i = lines.indexOf(sig);
        assertTrue("method not found: " + sig, i >= 0);
        int depth = 0;
        boolean started = false;
        for (int j = i; j < lines.size(); j++) {
            String l = lines.get(j);
            depth += count(l, '{') - count(l, '}');
            if (l.contains("{")) started = true;
            if (started && depth == 0) {
                return lines.subList(i + 1, j);
            }
        }
        throw new AssertionError("unterminated method: " + sig);
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    /** 整行等于 exact 的行数。 */
    private static int countLines(List<String> lines, String exact) {
        int n = 0;
        for (String l : lines) if (l.equals(exact)) n++;
        return n;
    }

    /** 从 buildAutoReplyTools 的 enum 里抠出 action 列表（模型看到的那一份）。 */
    private static List<String> schemaActions(List<String> lines) {
        int start = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).contains("private static JSONArray buildAutoReplyTools()")) {
                start = i;
                break;
            }
        }
        assertTrue("buildAutoReplyTools not found", start >= 0);
        List<String> end = body(lines, lines.get(start));
        Pattern p = Pattern.compile("\\.put\\(\"([a-z_]+)\"\\)");
        List<String> acts = new ArrayList<String>();
        boolean inEnum = false;
        for (String l : end) {
            if (!inEnum) {
                if (!l.contains("\"enum\"")) continue;
                inEnum = true;
            }
            Matcher m = p.matcher(l);
            while (m.find()) acts.add(m.group(1));
            if (l.contains("));")) break;
        }
        return acts;
    }

    @Test
    public void dispatchTableMatchesTheActionEnumTheModelSees() {
        List<String> lines = sourceLines();
        List<String> schema = schemaActions(lines);
        List<String> dispatch = new ArrayList<String>();
        for (String l : body(lines, SIG)) {
            Matcher m = Pattern.compile("case \"([a-z_]+)\": return").matcher(l);
            if (m.find()) dispatch.add(m.group(1));
        }
        assertEquals("dispatch table action count", ACTIONS.size(), dispatch.size());
        assertEquals("dispatch table order", ACTIONS, dispatch);
        assertEquals("schema enum order", ACTIONS, schema);
    }

    @Test
    public void everyActionHasItsOwnHelperCalledExactlyOnce() {
        List<String> lines = sourceLines();
        Set<String> seen = new LinkedHashSet<String>();
        for (String sig : HELPER_SIGS) {
            assertEquals("declaration count for " + sig, 1, countLines(lines, sig));
            String head = sig.trim();
            head = head.substring(0, head.indexOf('('));
            String name = head.substring(head.lastIndexOf(' ') + 1);
            int calls = 0;
            for (String l : lines) {
                int from = 0;
                while (true) {
                    int at = l.indexOf(name + "(", from);
                    if (at < 0) break;
                    calls++;
                    from = at + name.length();
                }
            }
            assertEquals("call count for " + name, 2, calls); // 1 次声明 + 1 次分派
            assertTrue("helper called from more than one place: " + name, seen.add(name));
        }
    }

    @Test
    public void eachBranchKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helperBody = body(lines, HELPER_SIGS[i]);
            for (String needle : REQUIRED[i]) {
                boolean found = false;
                for (String l : helperBody) if (l.contains(needle)) { found = true; break; }
                assertTrue(HELPER_SIGS[i].trim() + " lost: " + needle, found);
            }
        }
    }

    @Test
    public void theServiceGuardRunsBeforeTheDispatch() {
        List<String> body = body(sourceLines(), SIG);
        int guard = -1;
        int dispatch = -1;
        for (int i = 0; i < body.size(); i++) {
            if (guard < 0 && body.get(i).contains("AssistantAccessibilityService.isEnabled()")) guard = i;
            if (dispatch < 0 && body.get(i).contains("switch (action)")) dispatch = i;
        }
        assertTrue("guard missing", guard >= 0);
        assertTrue("dispatch missing", dispatch >= 0);
        assertTrue("the guard must run before the dispatch", guard < dispatch);
        boolean guardReturns = false;
        for (int i = guard; i < dispatch; i++) {
            if (body.get(i).contains("The accessibility service is not enabled")) guardReturns = true;
        }
        assertTrue("the guard must still return the 'service not enabled' error", guardReturns);
    }

    @Test
    public void userFacingMessagesAreUnchanged() {
        List<String> lines = sourceLines();
        String[][] messages = {
            {"The accessibility service is not enabled; the phone cannot be operated.", "1"},
            {"Unsupported action: ", "1"},
            {"ok(\"Tapped ", "2"},           // tap 与 click_text 各一处
            {"Tap failed", "1"},
            {"ok(\"Swiped\")", "1"},
            {"Swipe failed", "1"},
            {"click_text needs text", "1"},
            {"No element found containing ", "1"},
            {"ok(\"Went back\")", "1"},
            {"Back failed", "1"},
            {"ok(\"Went home\")", "1"},
            {"Home failed", "1"},
            {"(No text can be read from this screen - ", "1"},
            {"type needs input", "1"},
            {"ok(\"Typed: ", "2"},           // send 与 not-send 两处
            {"Only the first ", "1"},
            {"Could not type: tap the input box once so the cursor appears, then try again", "1"},
            {"set_text needs value", "1"},
            {"ok(\"Filled in: ", "2"},       // 直接填 与 IME 通道两处
            {"Could not fill in: tap the input box first so the cursor appears", "1"},
            {"copy_clipboard needs value", "1"},
            {"ok(\"Copied to clipboard\")", "1"},
            {"ok(\"Pasted\")", "1"},
            {"Paste failed: no input box found", "1"},
        };
        for (String[] row : messages) {
            int hits = 0;
            for (String l : lines) if (l.contains(row[0])) hits++;
            assertEquals("message text: " + row[0], Integer.parseInt(row[1]), hits);
        }
    }
}
