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
 * 锁住第 261 轮对 TapScriptToolHandler.delete 的拆分：原来 65 行里「录制中拦截 → 收集目标（整条流程 / ids+id）
 * → 拼确认框正文 → 等确认 → 真删并记日志」连读，现在收集、预览、执行各成一个方法，主方法只剩拦截与确认。
 *
 * <p>删除是唯一不可恢复的操作：录制中必须拦（录制层会挡住确认框）、没点确认必须明确告诉模型「一个都没删」、
 * 预览要带应用名并在超过 10 个时补「… 等共 N 个」。任何一句文案或分支走动都会导致误删或模型谎报「删好了」。
 */
public class TapScriptToolHandlerDeleteStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/tools/TapScriptToolHandler.java";

    private static final String SIG = "    private static String delete(Host host, JSONObject args) throws Exception {";

    private static final String SIG_COLLECT = "    private static String collectDeleteTargets(AppDatabase db, JSONObject args, String flow,";

    private static final String SIG_PREVIEW = "    private static String buildDeletePreview(Host host, String flow, List<AppDatabase.TapScript> targets) {";

    private static final String SIG_APPLY = "    private static int applyDelete(AppDatabase db, String flow, List<AppDatabase.TapScript> targets) {";

    private static final String[] MAIN = {
            "if (host.recording()) {",
            "return err(\"现在正在录制中，删点位会跟屏幕上的录制层打架（确认框会被挡住点不到）。\"",
            "+ \"请让用户先点「完成录制」或说一声结束录制，然后再删。\");",
            "}",
            "AppDatabase db = host.db();",
            "String flow = args.optString(\"flow\", \"\").trim();",
            "List<AppDatabase.TapScript> targets = new ArrayList<>();",
            "String targetError = collectDeleteTargets(db, args, flow, targets);",
            "if (targetError != null) return err(targetError);",
            "boolean confirmed = host.confirmDelete(\"删除已保存的点击点位？\", buildDeletePreview(host, flow, targets));",
            "if (!confirmed) {",
            "return err(\"用户没有点确认（取消或没回应），**一个点位都没删**。\"",
            "+ \"不要跟用户说删好了；他要是还想删，你再说一次我来弹框。\");",
            "}",
            "int removed = applyDelete(db, flow, targets);",
            "return ok(\"用户点了确认，已删除 \" + removed + \" 个点位。\");",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("TapScriptToolHandler.java not found from " + new File("").getAbsolutePath());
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

    @Test
    public void mainOnlyGuardsConfirmsAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("delete must stay small (was 65 lines): " + b.size(), b.size() <= 26);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerWalksIdsOrWritesPreview() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not read ids", all.contains("optJSONArray(\"ids\")"));
        assertFalse("main must not scan labels", all.contains("t.label"));
        assertFalse("main must not append preview lines", all.contains("sb.append("));
        assertFalse("main must not call the db deletes", all.contains("deleteTapScript"));
    }

    @Test
    public void helpersFollowTheMainMethodInPhaseOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_COLLECT, SIG_PREVIEW, SIG_APPLY}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void collectKeepsBothModesAndThreeMessages() {
        String b = bodyText(SIG_COLLECT);
        assertTrue(b.contains("targets.addAll(db.listTapScriptsByFlow(flow));"));
        assertTrue(b.contains("if (targets.isEmpty()) return \"没有叫「\" + flow + \"」的流程\";"));
        assertTrue(b.contains("LinkedHashSet<Long> want = new LinkedHashSet<>();"));
        assertTrue(b.contains("long v = (long) idsArr.optDouble(i, -1);"));
        assertTrue(b.contains("if (v > 0) want.add(v);"));
        assertTrue(b.contains("if (want.isEmpty()) return \"要给 id、ids 或 flow\";"));
        assertTrue(b.contains("if (targets.isEmpty()) return \"这些点位都不存在了（可能之前已经删过）\";"));
        assertTrue(b.contains("return null;"));
    }

    @Test
    public void previewKeepsTopTenAndIrreversibleNote() {
        String b = bodyText(SIG_PREVIEW);
        assertTrue(b.contains("StringBuilder sb = new StringBuilder(\"将删除\");"));
        assertTrue(b.contains("sb.append(flow.isEmpty() ? (targets.size() + \" 个点位\")"));
        assertTrue(b.contains("int showN = Math.min(targets.size(), 10);"));
        assertTrue(b.contains("sb.append(t.label == null || t.label.isEmpty() ? (\"点位 \" + t.id) : t.label);"));
        assertTrue(b.contains("sb.append(\"（\").append(host.appLabel(t.packageName)).append(\"）\");"));
        assertTrue(b.contains("if (targets.size() > showN) sb.append(\"… 等共 \").append(targets.size()).append(\" 个\\n\");"));
        assertTrue(b.contains("sb.append(\"\\n删除后无法恢复。\");"));
        assertTrue(b.contains("return sb.toString();"));
    }

    @Test
    public void applyKeepsFlowVsIdPathsAndLog() {
        String b = bodyText(SIG_APPLY);
        assertTrue(b.contains("db.deleteTapScriptFlow(flow);"));
        assertTrue(b.contains("removed = targets.size();"));
        assertTrue(b.contains("db.deleteTapScript(t.id);"));
        assertTrue(b.contains("removed++;"));
        assertTrue(b.contains("android.util.Log.i(\"VC_TAPSCRIPT\", \"用户确认后删除 \" + removed + \" 个点位\""));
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
        fail("TapScriptToolHandler.java not found");
    }
}