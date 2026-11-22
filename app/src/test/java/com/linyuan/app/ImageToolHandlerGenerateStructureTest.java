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
 * 锁住第 257 轮对 ImageToolHandler.generate 的拆分：原来 66 行里「解析 prompt/尺寸/模型/张数 → 密钥池兜底
 * → 组并发跑图并逐个等 240 秒 → 收结果（成功拼路径 / 失败拼原因）→ 全失败即报错 → 回执 JSON」连读，
 * 现在解析留在主方法，跑图、收结果、拼回执各成一个方法。
 *
 * <p>生图是最贵的工具调用：并发上限 3、每张 240 秒超时、超时也必须留一条「超时或中断」进错误集合，
 * 否则用户会看到「生图失败：未知原因」。回执里的 note 决定模型会不会重复罗列路径、会不会说明设计思路。
 */
public class ImageToolHandlerGenerateStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/tools/ImageToolHandler.java";

    private static final String SIG = "    private static String generate(Host host, JSONObject args) throws Exception {";

    private static final String SIG_RUN = "    private static List<ImageGen.GenResult> runGenerations(Context ctx, AppSettings settings, String prompt,";

    private static final String SIG_COLLECT = "    private static int collectResults(List<ImageGen.GenResult> results, List<String> pathList,";

    private static final String SIG_RESP = "    private static String buildGenerateResponse(int okN, String model, String size,";

    private static final String[] MAIN = {
            "String prompt = args.optString(\"prompt\", \"\").trim();",
            "if (prompt.isEmpty()) return err(\"prompt 是必填：写清楚要画什么\");",
            "AppSettings settings = host.settings();",
            "String size = normalizeSize(args.optString(\"size\", \"\").trim());",
            "String model = normalizeModel(args.optString(\"model\", \"\").trim(), settings.imageGenModel);",
            "int count = clampCount(args.optInt(\"count\", 1));",
            "if (ImageGen.poolSize() == 0) ImageGen.refreshPool(settings);",
            "if (ImageGen.poolSize() == 0) return err(\"生图密钥池为空，检查 AppSettings.BUILTIN_IMAGE_KEY_POOL\");",
            "final Context ctx = host.context();",
            "final String fPrompt = prompt, fSize = size, fModel = model;",
            "final int fCount = count;",
            "List<ImageGen.GenResult> results = runGenerations(ctx, settings, fPrompt, fCount, fModel, fSize);",
            "StringBuilder paths = new StringBuilder();",
            "StringBuilder errs = new StringBuilder();",
            "List<String> pathList = new ArrayList<>();",
            "int okN = collectResults(results, pathList, paths, errs);",
            "if (okN == 0) {",
            "return err(\"生图失败：\" + (errs.length() > 0 ? errs.toString() : \"未知原因\"));",
            "}",
            "host.rememberGenerated(pathList, fModel);",
            "return buildGenerateResponse(okN, fModel, fSize, paths, errs);",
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
        fail("ImageToolHandler.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyResolvesThenDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("generate must stay small (was 66 lines): " + b.size(), b.size() <= 34);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerRunsThreadsOrBuildsJson() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not create executors", all.contains("Executors."));
        assertFalse("main must not submit tasks", all.contains(".submit("));
        assertFalse("main must not wait on futures", all.contains(".get(GEN_TIMEOUT_SECONDS"));
        assertFalse("main must not append result paths", all.contains("paths.append("));
        assertFalse("main must not build the response", all.contains("new JSONObject()"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_RUN, SIG_COLLECT, SIG_RESP}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void runKeepsThreeWayConcurrencyAndTimeout() {
        String b = bodyText(SIG_RUN);
        assertTrue(b.contains("ExecutorService ex = Executors.newFixedThreadPool(Math.min(count, 3));"));
        assertTrue(b.contains("futs.add(ex.submit(() -> ImageGen.generateAndSave(ctx, settings, prompt, model, size)));"));
        assertTrue(b.contains("results.add(f.get(GEN_TIMEOUT_SECONDS, TimeUnit.SECONDS));"));
        assertTrue(b.contains("bad.error = \"超时或中断：\" + e.getMessage();"));
        assertTrue(b.contains("ex.shutdown();"));
        assertTrue(b.contains("return results;"));
    }

    @Test
    public void collectKeepsSuccessAndErrorShapes() {
        String b = bodyText(SIG_COLLECT);
        assertTrue(b.contains("if (r != null && r.ok && r.localPath != null) {"));
        assertTrue(b.contains("if (paths.length() > 0) paths.append(\"\\n\");"));
        assertTrue(b.contains("pathList.add(r.localPath);"));
        assertTrue(b.contains("} else if (r != null && r.error != null && !r.error.isEmpty()) {"));
        assertTrue(b.contains("if (errs.length() > 0) errs.append(\"；\");"));
        assertTrue(b.contains("return okN;"));
    }

    @Test
    public void responseKeepsReceiptFieldsAndNote() {
        String b = bodyText(SIG_RESP);
        assertTrue(b.contains("out.put(\"ok\", true);"));
        assertTrue(b.contains("out.put(\"count\", okN);"));
        assertTrue(b.contains("out.put(\"model\", model);"));
        assertTrue(b.contains("out.put(\"size\", size);"));
        assertTrue(b.contains("out.put(\"paths\", paths.toString());"));
        assertTrue(b.contains("+ \"同时自动存进「画廊」（主对话输入框 ＋ 面板第二页的「画廊」可看全部历史、保存到相册、看参数）。\""));
        assertTrue(b.contains("+ \"请用一两句话说说你画了什么、为什么这么设计，不要重复列出图片路径。\");"));
        assertTrue(b.contains("if (errs.length() > 0) out.put(\"partial_errors\", errs.toString());"));
        assertTrue(b.contains("return out.toString();"));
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
        fail("ImageToolHandler.java not found");
    }
}