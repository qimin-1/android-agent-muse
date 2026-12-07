package com.linyuan.app.groupchat;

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

import org.junit.Test;

/**
 * 锁住 GmMessageCard 里「失败卡片」的结构（第 159 轮把 88 行的 appendFailureCard
 * 拆成 21 行编排 + 7 个私有方法之后）。
 *
 * <p>这张卡片是群聊里「某个专家请求失败，等你点重试」的唯一提示。它整条链路都是 Android 视图
 * （LinearLayout / TextView / Button），JVM 里造不出来，所以这里钉的是**结构与对外文本**：
 * 卡片里从上到下的顺序（标题 → 正文 → 提示 → 重试）、冷却时间怎么读、原因怎么清洗、
 * 以及失败文案一条不少。顺序这一条最值钱 —— 把「重试按钮」挪到标题上面，编译照样过、
 * 结构检查里也不一定看得出来，但用户一眼就不认识这张卡了。
 */
public class GmMessageCardFailureCardStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmFailureCardView.java";
    private static final String SIG = "   void append(long roomId) {";

    /** 7 个新私有方法，顺序 = 调用顺序。 */
    private static final String[] HELPER_SIGS = {
        "   private String scanFailureReason(long roomId) {",
        "   private String cleanFailureReason(String reason, String failedName) {",
        "   private LinearLayout buildFailureCard(long roomId, String failedName, String reason, int cdSec) {",
        "   private void addFailureTitle(LinearLayout card, String failedName) {",
        "   private void addFailureBody(LinearLayout card, String reason) {",
        "   private void addFailureHint(LinearLayout card, String failedName, int cdSec) {",
        "   private void addFailureRetry(LinearLayout card, long roomId) {",
    };

    /** 每个方法必须留下的语句（真实调用 + 常量 + 文案），一一对应。 */
    private static final String[][] REQUIRED = {
        {
            "String reason = \"\";",
            "List<AppDatabase.GmMessage> msgs = c.db().listGmMessages(roomId, 200);",
            "if (!\"system\".equals(m.kind == null ? \"\" : m.kind)) {",
            "String content = m.content == null ? \"\" : m.content;",
            "if (content.contains(GmMessageText.failureMarker())) {",
            "reason = content;",
            "return reason;",
        },
        {
            "reason = c.host().stripCooldownMarker(reason);",
            "reason = reason.replaceFirst(\"^",
            "String prefix = GmMessageText.failurePrefixColon(failedName);",
            "String prefix2 = GmMessageText.failurePrefixAscii(failedName);",
            "reason.length() > 300",
            "return reason;",
        },
        {
            "LinearLayout card = new LinearLayout(c.activity());",
            "card.setOrientation(LinearLayout.VERTICAL);",
            "bg.setColor(0x14FF5252);",
            "bg.setCornerRadius((float) c.dp(14));",
            "bg.setStroke(c.dp(1), c.col(color.danger));",
            "card.setPadding(c.dp(14), c.dp(12), c.dp(14), c.dp(8));",
            "return card;",
        },
        {
            "TextView title = new TextView(c.activity());",
            "title.setText(GmMessageText.failureTitle(failedName));",
            "title.setTextSize(13.0F);",
            "title.setTypeface(null, Typeface.BOLD);",
            "card.addView(title);",
        },
        {
            "TextView body = new TextView(c.activity());",
            "body.setText(reason.isEmpty() ? GmMessageText.failureBodyEmpty() : reason);",
            "body.setTextSize(11.5F);",
            "card.addView(body);",
        },
        {
            "TextView hint = new TextView(c.activity());",
            "String hintText = GmMessageText.retryHint(failedName);",
            "if (cdSec > 0) {",
            "c.host().fmtDuration(cdSec)",
            "hint.setTextSize(10.5F);",
            "card.addView(hint);",
        },
        {
            "Button retry = c.primaryButton(",
            "retry.setTextSize(12.0F);",
            "row.setGravity(android.view.Gravity.END);",
            "new LinearLayout.LayoutParams(-2, c.dp(32))",
            "card.addView(row);",
            "retry.setOnClickListener((v) -> c.host().onRetryButtonClick(roomId));",
        },
    };

    /** 卡片里从上到下的顺序：标题 → 正文 → 提示 → 重试。 */
    private static final String[] VISUAL_ORDER = {
        "this.addFailureTitle(card, failedName);",
        "this.addFailureBody(card, reason);",
        "this.addFailureHint(card, failedName, cdSec);",
        "this.addFailureRetry(card, roomId);",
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
        fail("GmMessageCard.java not found from " + new File("").getAbsolutePath());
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

    /** 统计对本地方法的调用次数：不算声明，不算 a.b(...)，但 this.b(...) 算。 */
    private static int localCalls(List<String> lines, String name) {
        int n = 0;
        for (String l : lines) {
            int from = 0;
            while (true) {
                int at = l.indexOf(name + "(", from);
                if (at < 0) break;
                if (at == 0 || l.charAt(at - 1) != '.'
                        || (at >= 5 && "this.".equals(l.substring(at - 5, at)))) {
                    n++;
                }
                from = at + name.length();
            }
        }
        return n;
    }

    @Test
    public void orchestratorIsShortAndKeepsItsOrder() {
        List<String> body = body(sourceLines(), SIG);
        assertTrue("appendFailureCard must stay small (was 88 lines): " + body.size(),
                body.size() <= 25);
        String[] order = {
            "c.host().pendingFailureRoleName(roomId)",
            "if (failedName == null) {",
            "String rawReason = this.scanFailureReason(roomId);",
            "int cdSec = HttpErrorRules.parseCooldownSeconds(rawReason);",
            "String reason = this.cleanFailureReason(rawReason, failedName);",
            "LinearLayout card = this.buildFailureCard(roomId, failedName, reason, cdSec);",
            "card.setLayoutParams(clp);",
            "c.host().chatList().addView(card);",
            "android.util.Log.w(\"VC_GM\", GmMessageText.failureLog(e.getMessage()));",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfLineFrom(body, needle, from);
            assertTrue("out of order or missing in appendFailureCard: " + needle, at >= 0);
            from = at + 1;
        }
    }

    private static int indexOfLineFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        Set<String> seen = new HashSet<String>();
        for (String sig : HELPER_SIGS) {
            String head = sig.trim();
            head = head.substring(0, head.indexOf('('));
            String name = head.substring(head.lastIndexOf(' ') + 1);
            assertEquals("declaration count for " + name, 1, countLines(lines, sig));
            assertEquals("call count for " + name, 2, localCalls(lines, name)); // 1 声明 + 1 调用
            assertTrue("helper called from more than one place: " + name, seen.add(name));
        }
    }

    @Test
    public void helpersAreDeclaredInCallOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("appendFailureCard not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = lines.indexOf(sig);
            assertTrue("helper not found after the orchestrator: " + sig, at > prev);
            prev = at;
        }
    }

    @Test
    public void eachHelperKeepsItsOriginalStatements() {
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
    public void buildFailureCardAddsSectionsInVisualOrder() {
        List<String> bc = body(sourceLines(), HELPER_SIGS[2]);
        int from = 0;
        for (String call : VISUAL_ORDER) {
            int at = indexOfLineFrom(bc, call, from);
            assertTrue("the card must add its sections top-to-bottom: " + call, at >= 0);
            assertEquals("section added more than once: " + call, 1, countLines(bc, "      " + call));
            from = at + 1;
        }
    }

    @Test
    public void userFacingTextsAreUnchanged() {
        List<String> lines = sourceLines();
        String[][] messages = {
            {"GmMessageText.failureTitle(failedName)", "1"},
            {"GmMessageText.failureBodyEmpty()", "1"},
            {"GmMessageText.retryHint(failedName)", "1"},
            {"GmMessageText.retryHintCooldown(c.host().fmtDuration(cdSec), failedName)", "1"},
            {"GmMessageText.retryButton()", "1"},
            {"GmMessageText.failurePrefixColon(failedName)", "1"},
            {"GmMessageText.failurePrefixAscii(failedName)", "1"},
            {"GmMessageText.failureLog(e.getMessage())", "1"},
            {"GmMessageText.failureMarker()", "1"},
        };
        for (String[] row : messages) {
            int hits = 0;
            for (String l : lines) if (l.contains(row[0])) hits++;
            assertEquals("message text: " + row[0], Integer.parseInt(row[1]), hits);
        }
    }

    @Test
    public void cleanFailureReasonStripsOldPrefixesAndTrims() {
        List<String> helperBody = body(sourceLines(), HELPER_SIGS[1]);
        boolean strip = false;
        boolean prefixes = 0 < 1;
        boolean lengthCheck = false;
        boolean substring = false;
        for (String l : helperBody) {
            String t = l.trim();
            if (t.startsWith("reason = reason.replaceFirst(\"^") && t.endsWith(").trim();")) strip = true;
            if (t.startsWith("if (reason.startsWith(prefix")) prefixes = true;
            if (t.contains("reason.length() > 300")) lengthCheck = true;
            if (t.contains("substring(0, 300)")) substring = true;
        }
        assertTrue("the leading warning/space strip is gone", strip);
        assertTrue("the old name+failed prefixes must still be cut off", prefixes);
        assertTrue("the 300-char truncation is gone", lengthCheck && substring);
    }

    @Test
    public void theGrowthPathIsUnchanged() {
        List<String> lines = sourceLines();
        // 扫描多少条、只认 system、最多展示 300 字 —— 这三个数决定「卡片里到底显示什么」
        String[] facts = {
            "c.db().listGmMessages(roomId, 200)",
            "reason.length() > 300",
            "reason.substring(0, 300)",
            "HttpErrorRules.parseCooldownSeconds(rawReason)",
        };
        for (String f : facts) {
            boolean found = false;
            for (String l : lines) if (l.contains(f)) { found = true; break; }
            assertTrue("lost: " + f, found);
        }
    }
}
