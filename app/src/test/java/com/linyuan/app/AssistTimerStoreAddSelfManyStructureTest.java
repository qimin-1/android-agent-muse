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
 * 锁住第 282 轮对 AssistTimerStore.addSelfMany 的拆分：原来 56 行里「清过期 → 收集已排 → 空入参 →
 * 逐个校验（不合格整批不写）→ 重建新条目（id 避让）→ 合并落盘 → 回填 id」连读，现在清过期、批校验、
 * 建新条目各成一个方法。
 *
 * <p>自排时间是助手给自己定的闹钟：整批只算一次创建（不违反「每 5 分钟最多 1 个」），但每个点仍要过
 * `checkSelfAdd`，同批之间也必须隔 5 分钟；只要一个不合格就整批不写（避免半成功），且已清掉的过期条目
 * 仍要落盘；新 id 从当前时间递增并避开旧条目已用的 id。
 */
public class AssistTimerStoreAddSelfManyStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/data/AssistTimerStore.java";

    private static final String SIG = "    public static AddResult addSelfMany(Context c, List<Long> atList, String note) {";

    private static final String SIG_PRUNE = "    private static void prunePast(List<SelfAt> list, long now) {";

    private static final String SIG_VALIDATE = "    private static AddResult validateBatch(Context c, long now, List<Long> atList, List<Long> exist,";

    private static final String SIG_BUILD = "    private static List<SelfAt> buildNewEntries(List<SelfAt> list, List<Long> atList, String note, long now) {";

    private static final String[] MAIN = {
            "long now = System.currentTimeMillis();",
            "List<SelfAt> list = selfList(c);",
            "prunePast(list, now);",
            "List<Long> exist = new ArrayList<>();",
            "for (SelfAt e : list) exist.add(e.at);",
            "AddResult r = new AddResult();",
            "if (atList == null || atList.isEmpty()) {",
            "r.why = \"no time given\";",
            "return r;",
            "}",
            "// 逐个校验；已接受的也进 exist，这样同批之间也受 5 分钟间隔约束",
            "AddResult bad = validateBatch(c, now, atList, exist, list, lastCreateAt(c));",
            "if (bad != null) return bad;",
            "java.util.Collections.sort(exist);",
            "// 重建列表：保留没过去的旧的 + 新加的",
            "List<SelfAt> out = buildNewEntries(list, atList, note, now);",
            "r.ids = new ArrayList<>();",
            "List<SelfAt> all = new ArrayList<>(list);",
            "all.addAll(out);",
            "// 不设条数上限：用户定的规则只有「每 5 分钟最多创建 1 个」+「最远 15 天」，",
            "// 15 天内的容量按规则自己就是有界的，不需要我再加一层。",
            "writeSelf(c, all);",
            "for (SelfAt s : out) r.ids.add(s.id);",
            "r.id = r.ids.isEmpty() ? -1 : r.ids.get(0);",
            "return r;",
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
        fail("AssistTimerStore.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyDrivesTheBatch() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addSelfMany must stay small (was 56 lines): " + b.size(), b.size() <= 34);
        assertEquals("batch statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerChecksOrBuildsIds() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not run the per-item check", all.contains("AssistFireTimes.checkSelfAdd"));
        assertFalse("main must not mint ids", all.contains("usedIds"));
        assertFalse("main must not prune inline", all.contains("list.remove(i)"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_PRUNE, SIG_VALIDATE, SIG_BUILD}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void pruneKeepsTheCutoff() {
        String b = bodyText(SIG_PRUNE);
        assertTrue(b.contains("for (int i = list.size() - 1; i >= 0; i--) {"));
        assertTrue(b.contains("if (list.get(i).at <= now) list.remove(i);"));
    }

    @Test
    public void validateKeepsWholeBatchRule() {
        String b = bodyText(SIG_VALIDATE);
        assertTrue(b.contains("String why = AssistFireTimes.checkSelfAdd(now, at, exist, lastCreate);"));
        assertTrue(b.contains("r.why = why;"));
        assertTrue(b.contains("writeSelf(c, list);   // 清掉的旧条目仍要落盘"));
        assertTrue(b.contains("exist.add(at);"));
        assertTrue(b.contains("lastCreate = 0;           // 同一批里后续的点不再重复算\"创建节流\""));
        assertTrue(b.contains("return null;"));
        assertTrue(b.contains("return r;"));
    }

    @Test
    public void buildKeepsIdMintingAndNote() {
        String b = bodyText(SIG_BUILD);
        assertTrue(b.contains("java.util.Collections.sort(newOnes);"));
        assertTrue(b.contains("s.id = idBase++;"));
        assertTrue(b.contains("while (usedIds.contains(s.id)) s.id++;"));
        assertTrue(b.contains("s.createdAt = now;"));
        assertTrue(b.contains("s.note = note == null ? \"\" : note.trim();"));
        assertTrue(b.contains("return out;"));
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
        fail("AssistTimerStore.java not found");
    }
}