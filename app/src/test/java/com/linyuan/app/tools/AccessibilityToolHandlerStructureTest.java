package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * 锁住 tools/AccessibilityToolHandler 的结构（第 158 轮把 handle 的 92 行 14 个 case
 * 拆成 30 行编排 + 12 个具名私有方法之后）。
 *
 * <p>为什么是「读源码」而不是跑逻辑：这些分支全都绑在无障碍服务上（真按屏幕、真读屏、真剪贴板），
 * JVM 单测里没有可注入的东西；但**分派表、参数默认值、对外文案、Host 接口**是可以钉死的。
 *
 * <p>最值钱的一条是 {@link #dispatchTableMatchesTheActionEnumTheModelSees()}：模型看到的
 * action 枚举（在 ToolRegistry 里）和代码真正分派的 action 必须一一对应 —— 少一个，
 * 用户那边表现为「工具不响应」；多一个，模型会调一个没人接的动作。
 */
public class AccessibilityToolHandlerStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/tools/AccessibilityToolHandler.java";

    private static final String TEXT_REL = "src/main/java/com/linyuan/app/tools/AccessibilityToolText.java";
    private static final String REG_REL = "src/main/java/com/linyuan/app/tools/ToolRegistry.java";
    private static final String SIG =
            "    public static String handle(Host host, JSONObject args) throws Exception {";

    /** handle 里必须分派的 14 个 action，顺序 = 执行顺序。 */
    private static final List<String> DISPATCH = Arrays.asList(
            "tap", "swipe", "click_text", "back", "home", "notifications", "recents",
            "wake", "read_screen", "read_clipboard", "copy_clipboard", "paste",
            "type", "set_text");

    /** 每个 action 对应的私有方法签名（含参数）。 */
    private static final String[][] HELPER_SIGS = {
        {"tap", "    private static String tap(JSONObject args) {"},
        {"swipe", "    private static String swipe(JSONObject args) {"},
        {"click_text", "    private static String clickText(JSONObject args) {"},
        {"back", "    private static String back() {"},
        {"home", "    private static String home() {"},
        {"notifications", "    private static String notifications() {"},
        {"recents", "    private static String recents() {"},
        {"wake", "    private static String wake(Host host) {"},
        {"read_screen", "    private static String readScreen() {"},
        {"read_clipboard", "    private static String readClipboard(Host host) {"},
        {"copy_clipboard", "    private static String copyClipboard(JSONObject args) {"},
        {"paste", "    private static String paste(JSONObject args) {"},
        {"type", "    private static String type(Host host, JSONObject args) {"},
        {"set_text", "    private static String setText(Host host, JSONObject args) {"},
    };

    /** 每个分支必须留下的语句（真实 API 调用 + 对外文案），一一对应。 */
    private static final String[][] REQUIRED = {
        {"AssistantAccessibilityService.tap(x, y)", "ok(AccessibilityToolText.tapDone(x, y))",
                "err(AccessibilityToolText.tapFailed())"},
        {"AssistantAccessibilityService.swipe(x1, y1, x2, y2, dur)", "ok(AccessibilityToolText.swiped())",
                "err(AccessibilityToolText.swipeFailed())"},
        {"AssistantAccessibilityService.clickByText(text)", "err(AccessibilityToolText.clickNeedsText())",
                "err(AccessibilityToolText.textNotFound(text))"},
        {"AssistantAccessibilityService.goBack()", "ok(AccessibilityToolText.backDone())",
                "err(AccessibilityToolText.backFailed())"},
        {"AssistantAccessibilityService.goHome()", "ok(AccessibilityToolText.homeDone())",
                "err(AccessibilityToolText.homeFailed())"},
        {"AssistantAccessibilityService.openNotifications()", "ok(AccessibilityToolText.notificationsDone())",
                "err(AccessibilityToolText.notificationsFailed())"},
        {"AssistantAccessibilityService.openRecents()", "ok(AccessibilityToolText.recentsDone())",
                "err(AccessibilityToolText.recentsFailed())"},
        {"AssistantAccessibilityService.isSecureLock(c)", "AssistantAccessibilityService.unlockIfSlidingLock(c)",
                "err(AccessibilityToolText.unlockFailed())"},
        {"AssistantAccessibilityService.getScreenText()", "ok(AccessibilityToolText.noScreenText())"},
        {"ClipboardManager cm = (ClipboardManager)", "ok(AccessibilityToolText.clipboardEmpty())",
                "err(AccessibilityToolText.clipboardReadFailed(e.getMessage()))"},
        {"AssistantAccessibilityService.copyToClipboard(value)", "err(AccessibilityToolText.copyNeedsValue())",
                "ok(AccessibilityToolText.copied(value))"},
        {"AssistantAccessibilityService.paste()", "ok(AccessibilityToolText.pasteDone())",
                "err(AccessibilityToolText.pasteFailed())"},
        {"AssistantAccessibilityService.typeGradually(input, speed)", "host.typeViaIme(input, speed, wantSend)",
                "err(AccessibilityToolText.typeNeedsInput())"},
        {"AssistantAccessibilityService.setText(value)", "host.typeViaIme(value, 1, false)",
                "err(AccessibilityToolText.setNeedsValue())"},
    };

    /** 参数默认值：模型少传参数时的行为，钉死。 */
    private static final String[] DEFAULTS = {
        "args.optDouble(\"x\", 50)",
        "args.optDouble(\"y\", 50)",
        "args.optDouble(\"x2\", 50)",
        "args.optDouble(\"y2\", 20)",
        "args.optInt(\"duration\", 300)",
        "args.optInt(\"speed\", 0)",
    };

    private static List<String> sourceLines() {
        return linesOf(REL);
    }

    private static List<String> linesOf(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return readLines(f);
            File f2 = new File(dir, "app/" + rel);
            if (f2.isFile()) return readLines(f2);
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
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

    private static int countLines(List<String> lines, String exact) {
        int n = 0;
        for (String l : lines) if (l.equals(exact)) n++;
        return n;
    }

    /** 统计对本地方法的调用次数：不算声明本身，也不算 a.b(...) 这种限定调用。 */
    private static int localCalls(List<String> lines, String name) {
        int n = 0;
        for (String l : lines) {
            int from = 0;
            while (true) {
                int at = l.indexOf(name + "(", from);
                if (at < 0) break;
                if (at == 0 || l.charAt(at - 1) != '.') n++;
                from = at + name.length();
            }
        }
        return n;
    }

    /** 从 ToolRegistry 的 action 枚举里抠出模型能看到的那一份。 */
    private static List<String> schemaActions(List<String> lines) {
        String line = null;
        for (String l : lines) {
            if (l.contains("axProps.put(\"action\"")) { line = l; break; }
        }
        assertTrue("the accessibility action enum was not found in ToolRegistry", line != null);
        int at = line.indexOf("\"enum\"");
        assertTrue("the accessibility action enum has no enum block", at >= 0);
        Matcher m = Pattern.compile("\\.put\\(\"([a-z_]+)\"\\)").matcher(line.substring(at));
        List<String> acts = new ArrayList<String>();
        while (m.find()) acts.add(m.group(1));
        return acts;
    }

    @Test
    public void dispatchTableMatchesTheActionEnumTheModelSees() {
        List<String> dispatch = new ArrayList<String>();
        for (String l : body(sourceLines(), SIG)) {
            Matcher m = Pattern.compile("case \"([a-z_]+)\": return").matcher(l);
            if (m.find()) dispatch.add(m.group(1));
        }
        assertEquals("dispatch table order", DISPATCH, dispatch);

        List<String> schema = schemaActions(linesOf(REG_REL));
        assertEquals("schema enum size", DISPATCH.size(), schema.size());
        assertEquals("schema enum and dispatch table must cover the same actions",
                new HashSet<String>(schema), new HashSet<String>(dispatch));
    }

    @Test
    public void handleIsOnlyADispatcher() {
        List<String> body = body(sourceLines(), SIG);
        assertTrue("handle must stay small (was 92 lines before the split): " + body.size(),
                body.size() <= 30);
        int cases = 0;
        for (String l : body) {
            if (l.contains("case \"")) {
                cases++;
                assertTrue("a case branch must delegate in one line: " + l,
                        l.trim().matches("case \"[a-z_]+\": return [A-Za-z0-9_]+\\(.*\\);"));
                assertTrue("a case branch must not keep its own block: " + l, !l.contains("{"));
            }
        }
        assertEquals("case count", DISPATCH.size(), cases);
    }

    @Test
    public void everyActionHasItsOwnHelperDeclaredAndCalledOnce() {
        List<String> lines = sourceLines();
        Set<String> seen = new HashSet<String>();
        for (String[] row : HELPER_SIGS) {
            String sig = row[1];
            assertEquals("declaration count for " + sig, 1, countLines(lines, sig));
            String head = sig.trim();
            head = head.substring(0, head.indexOf('('));
            String name = head.substring(head.lastIndexOf(' ') + 1);
            assertEquals("call count for " + name, 2, localCalls(lines, name)); // 1 次声明 + 1 次分派
            assertTrue("helper called from more than one place: " + name, seen.add(name));
        }
    }

    @Test
    public void helpersAreDeclaredInDispatchOrder() {
        List<String> lines = sourceLines();
        List<String> order = new ArrayList<String>();
        for (String[] row : HELPER_SIGS) {
            int at = lines.indexOf(row[1]);
            assertTrue("helper not found: " + row[1], at >= 0);
            order.add(String.valueOf(at));
        }
        List<String> sorted = new ArrayList<String>(order);
        java.util.Collections.sort(sorted, new java.util.Comparator<String>() {
            @Override public int compare(String a, String b) { return Integer.parseInt(a) - Integer.parseInt(b); }
        });
        assertEquals("helpers must be declared in the order the dispatcher calls them", sorted, order);
    }

    @Test
    public void eachHelperKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helperBody = body(lines, HELPER_SIGS[i][1]);
            for (String needle : REQUIRED[i]) {
                boolean found = false;
                for (String l : helperBody) if (l.contains(needle)) { found = true; break; }
                assertTrue(HELPER_SIGS[i][0] + " lost: " + needle, found);
            }
        }
    }

    @Test
    public void argumentDefaultsAreUnchanged() {
        List<String> lines = sourceLines();
        for (String needle : DEFAULTS) {
            boolean found = false;
            for (String l : lines) if (l.contains(needle)) { found = true; break; }
            assertTrue("lost a default value: " + needle, found);
        }
    }

    @Test
    public void theAccessibilityGuardRunsBeforeTheDispatchAndStillExemptsType() {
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
            if (body.get(i).contains("AccessibilityToolText.serviceOff()")) guardReturns = true;
        }
        assertTrue("the guard must still return the 'service not enabled' error", guardReturns);
        assertTrue("the type action must stay exempt from the guard",
                body.get(guard).contains("!\"type\".equals(action)"));
    }

    @Test
    public void theHostInterfaceIsUntouched() {
        List<String> lines = sourceLines();
        String[] host = {
            "        Context context();",
            "        boolean imeTypingEnabled();",
            "        boolean imeInstalled();",
            "        String typeViaIme(String input, int speed, boolean send);",
        };
        for (String sig : host) {
            assertEquals("Host method: " + sig, 1, countLines(lines, sig));
        }
    }

    @Test
    public void userFacingMessagesAreUnchanged() {
        List<String> lines = linesOf(TEXT_REL);
        String[][] messages = {
            {"无障碍服务未开启。请到 系统设置-无障碍-已下载的服务-lin渊无障碍控制 里打开开关", "1"},
            {"已点击屏幕 ", "1"},
            {"点击失败", "1"},
            {"已滑动", "1"},
            {"滑动失败", "1"},
            {"click_text 需要 text 参数", "1"},
            {"屏幕上没找到「", "1"},
            {"已按返回", "1"},
            {"返回失败", "1"},
            {"已回桌面", "1"},
            {"回桌面失败", "1"},
            {"已打开通知栏", "1"},
            {"打开通知栏失败", "1"},
            {"已打开最近任务", "1"},
            {"打开最近任务失败", "1"},
            {"屏幕现在是安全锁屏（要密码/图案/指纹）。系统不允许应用解锁安全锁屏 —— ", "1"},
            {"我不会去猜密码（连试会触发系统锁定）。请先手动解锁，或告诉我你想做什么，我等你解锁后再操作。", "1"},
            {"已点亮屏幕；", "1"},
            {"已划开锁屏；", "1"},
            {"屏幕本来就是亮的、没锁", "1"},
            {"现在可以操作界面了", "1"},
            {"解锁失败：无障碍服务未生效（划动手势注入不出去）。请检查系统的无障碍里本应用是否开启", "1"},
            {"当前屏幕没有可读文字", "1"},
            {"当前屏幕内容：\\n", "1"},
            {"剪贴板现在是空的", "1"},
            {"剪贴板里没有文字", "1"},
            {"剪贴板内容：\\n", "1"},
            {"读剪贴板失败：", "1"},
            {"copy_clipboard 需要 value 参数", "1"},
            {"已把「", "1"},
            {"放进剪贴板", "1"},
            {"已长按输入框，请在弹出的菜单里点「粘贴」（或输入框已粘贴）", "1"},
            {"粘贴失败：找不到可输入的区域", "1"},
            {"type 需要 input 参数", "1"},
            {"已逐字打进去：", "2"},
            {"注意：发送需要走打字通道或点击发送按钮，本次未发送。", "1"},
            {"只打进去前 ", "1"},
            {"）。输入法通道也不可用。可改用 set_text 一次性填入", "1"},
            {"打不进去，且「输入法打字通道」已在设置里关闭。可改用 set_text / paste", "1"},
            {"这个输入框读不到（微信等应用会屏蔽无障碍读取），需要开启打字通道：", "1"},
            {"到 系统设置→系统与更新→输入法 里勾选「lin渊打字通道」再试。", "1"},
            {"打不进去：请先用 tap/click_text 点一下输入框让光标出现，再试一次", "1"},
            {"set_text 需要 value 参数", "1"},
            {"已把输入框内容整体替换为「", "1"},
            {"已填入「", "1"},
            {"设置失败：找不到可输入的输入框，可改用 paste 粘贴", "1"},
            {"未知无障碍操作", "1"},
        };
        for (String[] row : messages) {
            int hits = 0;
            for (String l : lines) if (l.contains(row[0])) hits++;
            assertEquals("message text: " + row[0], Integer.parseInt(row[1]), hits);
        }
    }

    @Test
    public void handlerOnlyDelegatesUserCopy() {
        String src = String.join("\n", sourceLines());
        String[] gone = {"无障碍服务未开启", "已点击屏幕", "已滑动", "已按返回", "已回桌面",
                "已打开通知栏", "已打开最近任务", "剪贴板现在是空的", "已逐字打进去", "未知无障碍操作"};
        for (String text : gone) {
            assertEquals("handler must delegate: " + text, -1, src.indexOf(text));
        }
    }
}
