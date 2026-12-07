package com.linyuan.app.ui;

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
 * 锁住第 181 轮对 SubAgentManagerPanel.showSubAgentEditor 的拆分：原来 80 行里塞着
 * 「建表单 + 校验 + 写回 + 存盘 + 提示」五件事，现在主方法只剩 19 条语句，
 * 细节分给 buildEditorForm / saveSubAgent / subAgentSaveError / applySubAgentFields /
 * applySubAgentPrompt / subAgentSaveToast，表单输入项打包进持有类 EditorInputs。
 *
 * <p>这条链路决定子智能体能不能存进去：名字空、重名、模型没地址这三条拦不住，
 * 用户就会存进一个残缺的子智能体；锁定态的提示词正文要是被表单里的只读镜像覆盖，
 * 屏幕代理的提示词就废了 —— 所以这里逐段钉住语句与顺序。
 */
public class SubAgentManagerPanelEditorStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/SubAgentEditorSheet.java";

    private static final String[] MAIN_SIG = {
        "    private void showSubAgentEditor(final String agentId, final SubAgentStore.Sub existing,",
        "                                    final Runnable onSaved) {",
    };

    private static final String[] HELPERS = {
        "buildEditorForm", "saveSubAgent", "subAgentSaveError",
        "applySubAgentFields", "applySubAgentPrompt", "subAgentSaveToast", "EditorInputs",
    };


    private static final String[] MAIN = {
            "final SubAgentStore.Sub cur = existing == null ? new SubAgentStore.Sub() : existing;",
            "final Dialog d = new Dialog(act);",
            "LinearLayout root = new LinearLayout(act);",
            "root.setOrientation(LinearLayout.VERTICAL);",
            "GradientDrawable bg = new GradientDrawable();",
            "bg.setColor(host.col(R.color.surface));",
            "bg.setCornerRadius(host.dp(18));",
            "bg.setStroke(host.dp(1), host.col(R.color.border));",
            "root.setBackground(bg);",
            "root.setPadding(host.dp(16), host.dp(12), host.dp(16), host.dp(10));",
            "final boolean locked = cur.fixed && SubAgentStore.SCREEN_AGENT_ID.equals(cur.id);",
            "final EditorInputs in = buildEditorForm(root, existing, cur, locked);",
            "LinearLayout outer = wrapEditorBody(root, bg);",
            "TextView save = addEditorFooter(outer, d);",
            "applyEditorWindow(d, outer);",
            "save.setOnClickListener(v -> saveSubAgent(d, agentId, cur, locked, onSaved, in));",
            "d.show();",
    };

    private static final String[][] HELPER_BODY = {
            {
                    "addEditorTitle(root, existing, cur, locked);",
                    "final EditText nameEd = addNameField(root, cur);",
                    "final EditText purposeEd = addPurposeField(root, cur);",
                    "final String[] mo = {cur.model};",
                    "final String[] bo = {cur.baseUrl};",
                    "final String[] ko = {cur.apiKey};",
                    "addModelRow(root, mo, bo, ko);",
                    "final int[] lv = {cur.thinkLevel};",
                    "addThinkRow(root, lv);",
                    "final EditText ctxEd = addCtxField(root, cur);",
                    "final List<String> toolSel = new ArrayList<>(cur.toolList());",
                    "if (toolSel.isEmpty()) {",
                    "toolSel.addAll(SubAgentStore.subList(SubAgentStore.DEFAULT_TOOLS));",
                    "}",
                    "addToolsRow(root, toolSel);",
                    "final EditText promptEd = addPromptSection(root, cur, locked);",
                    "final EditText appendEd = addAppendField(root, cur);",
                    "return new EditorInputs(nameEd, purposeEd, promptEd, appendEd, ctxEd,",
                    "mo, bo, ko, lv, toolSel);",
            },
            {
                    "final String nm = in.name.getText() == null ? \"\" : in.name.getText().toString().trim();",
                    "final String bad = subAgentSaveError(agentId, cur, nm, in);",
                    "if (bad != null) {",
                    "host.toast(bad);",
                    "return;",
                    "}",
                    "applySubAgentFields(cur, in, nm);",
                    "applySubAgentPrompt(cur, in, locked);",
                    "SubAgentStore.save(act, agentId, cur);",
                    "host.toast(subAgentSaveToast(cur, locked));",
                    "d.dismiss();",
                    "if (onSaved != null) {",
                    "onSaved.run();",
                    "}",
            },
            {
                    "if (nm.isEmpty()) {",
                    "return SubAgentManagerText.nameRequired();",
                    "}",
                    "SubAgentStore.Sub other = SubAgentStore.byName(act, agentId, nm);",
                    "if (other != null && !other.id.equals(cur.id)) {",
                    "return SubAgentManagerText.nameDuplicate(nm);",
                    "}",
                    "if (notBlank(in.model[0]) && !notBlank(in.baseUrl[0])) {",
                    "return SubAgentManagerText.modelNeedsBaseUrl();",
                    "}",
                    "return null;",
            },
            {
                    "cur.model = in.model[0] == null ? \"\" : in.model[0].trim();",
                    "cur.baseUrl = in.baseUrl[0] == null ? \"\" : in.baseUrl[0].trim();",
                    "cur.apiKey = in.apiKey[0] == null ? \"\" : in.apiKey[0].trim();",
                    "// 只有提示词正文例外：锁定态一律从代码取，表单里那份是只读镜像，",
                    "// 不读它 —— 万一有人绕过 UI 改了内存里的文本，保存也不会把它写下去。",
                    "cur.name = nm;",
                    "cur.purpose = in.purpose.getText() == null ? \"\"",
                    ": in.purpose.getText().toString().trim();",
                    "cur.thinkLevel = in.think[0];",
                    "cur.ctxTokens = parseCtx(in.ctx.getText() == null ? \"\" : in.ctx.getText().toString());",
                    "cur.setTools(in.tools);",
                    "cur.promptAppend = in.append.getText() == null ? \"\"",
                    ": in.append.getText().toString().trim();",
            },
            {
                    "if (locked) {",
                    "cur.prompt = SubAgentStore.builtinScreenPrompt();",
                    "cur.promptCustom = false;",
                    "} else {",
                    "String newPrompt = in.prompt.getText() == null ? \"\"",
                    ": in.prompt.getText().toString().trim();",
                    "if (newPrompt.isEmpty()) {",
                    "cur.promptCustom = false;",
                    "} else if (!newPrompt.equals(cur.prompt == null ? \"\" : cur.prompt.trim())) {",
                    "cur.promptCustom = true;",
                    "}",
                    "cur.prompt = newPrompt;",
                    "}",
            },
            {
                    "return SubAgentManagerText.saveToast(cur.name, notBlank(cur.model), locked);",
            },
            {
                    "final EditText name;",
                    "final EditText purpose;",
                    "final EditText prompt;",
                    "final EditText append;",
                    "final EditText ctx;",
                    "final String[] model;",
                    "final String[] baseUrl;",
                    "final String[] apiKey;",
                    "final int[] think;",
                    "final List<String> tools;",
                    "EditorInputs(EditText name, EditText purpose, EditText prompt, EditText append, EditText ctx,",
                    "String[] model, String[] baseUrl, String[] apiKey, int[] think, List<String> tools) {",
                    "this.name = name;",
                    "this.purpose = purpose;",
                    "this.prompt = prompt;",
                    "this.append = append;",
                    "this.ctx = ctx;",
                    "this.model = model;",
                    "this.baseUrl = baseUrl;",
                    "this.apiKey = apiKey;",
                    "this.think = think;",
                    "this.tools = tools;",
                    "}",
            },
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readLines(sourceFile());
    }

    private static File sourceFile() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return f;
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return f2;
            dir = dir.getParentFile();
        }
        fail("SubAgentManagerPanel.java not found from " + new File("").getAbsolutePath());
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

    /** 签名按「首行 + 第二行」逐字相等定位，避免命中同名的另一个重载。 */
    private static int signatureAt(List<String> lines, String[] sig) {
        int hit = -1;
        for (int i = 0; i + sig.length <= lines.size(); i++) {
            boolean same = true;
            for (int k = 0; k < sig.length; k++) {
                if (!lines.get(i + k).equals(sig[k])) {
                    same = false;
                    break;
                }
            }
            if (same) {
                if (hit >= 0) fail("signature appears more than once: " + sig[0].trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig[0].trim(), hit >= 0);
        return hit;
    }

    /** 方法体：不含方法自己的收尾 }。 */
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

    private static List<String> bodyOf(List<String> lines, String[] sig) {
        return bodyAt(lines, signatureAt(lines, sig));
    }

    private static int declIndex(List<String> lines, String name) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            boolean isClass = t.equals("private static final class " + name + " {");
            if (isClass || (t.startsWith("private ") && t.contains(" " + name + "("))) {
                if (hit >= 0) fail("helper declared twice: " + name);
                hit = i;
            }
        }
        assertTrue("helper not found: " + name, hit >= 0);
        return hit;
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static void assertInOrder(List<String> body, String... needles) {
        int from = 0;
        for (String needle : needles) {
            int at = indexOfFrom(body, needle, from);
            assertTrue("missing or out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void mainIsAShortSkeleton() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        assertTrue("showSubAgentEditor must stay small (was 80 lines): " + b.size(), b.size() <= 22);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainKeepsItsBlankLineLayout() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        List<Integer> blanks = new ArrayList<Integer>();
        for (int i = 0; i < b.size(); i++) if (b.get(i).trim().isEmpty()) blanks.add(i);
        assertEquals("分段空行的位置变了", Arrays.asList(10, 12, 14), blanks);
    }

    @Test
    public void mainNoLongerCarriesTheSaveFlow() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        String all = String.join("\n", b);
        assertFalse("main must not toast directly", all.contains("host.toast("));
        assertFalse("main must not write fields", all.contains("cur.model ="));
        assertFalse("main must not save", all.contains("SubAgentStore.save("));
        assertFalse("main must not validate", all.contains("byName("));
    }

    @Test
    public void mainCallsFormBuilderThenSave() {
        List<String> b = statements(bodyOf(sourceLines(), MAIN_SIG));
        assertInOrder(b,
                "final EditorInputs in = buildEditorForm(root, existing, cur, locked);",
                "save.setOnClickListener(v -> saveSubAgent(d, agentId, cur, locked, onSaved, in));",
                "d.show();");
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (int h = 0; h < HELPERS.length; h++) {
            String name = HELPERS[h];
            int decl = 0;
            int calls = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.equals("private static final class " + name + " {")
                        || (t.startsWith("private ") && t.contains(" " + name + "("))) decl++;
                if (t.contains(name + "(") && !t.startsWith("private ")) calls++;
            }
            assertEquals("decl count for " + name, 1, decl);
            if (name.equals("EditorInputs")) {
                int ctor = 0;
                for (String l : lines) if (l.contains("new EditorInputs(")) ctor++;
                assertEquals("EditorInputs should be constructed once", 1, ctor);
            } else {
                assertEquals("call count for " + name, 1, calls);
            }
        }
    }

    @Test
    public void helperBodiesArePinned() {
        List<String> lines = sourceLines();
        for (int h = 0; h < HELPERS.length; h++) {
            String name = HELPERS[h];
            List<String> got = statements(bodyAt(lines, declIndex(lines, name)));
            assertEquals("body of " + name + " changed", Arrays.asList(HELPER_BODY[h]), got);
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, MAIN_SIG);
        for (String name : HELPERS) {
            int at = declIndex(lines, name);
            assertTrue(name + " must be declared after the previous step", at > prev);
            prev = at;
        }
    }

    @Test
    public void formBuilderBuildsEveryInput() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private EditorInputs buildEditorForm(LinearLayout root, SubAgentStore.Sub existing,"});
        assertInOrder(b,
                "addEditorTitle(root, existing, cur, locked);",
                "final EditText nameEd = addNameField(root, cur);",
                "final EditText purposeEd = addPurposeField(root, cur);",
                "final String[] mo = {cur.model};",
                "final String[] bo = {cur.baseUrl};",
                "final String[] ko = {cur.apiKey};",
                "addModelRow(root, mo, bo, ko);",
                "final int[] lv = {cur.thinkLevel};",
                "addThinkRow(root, lv);",
                "final EditText ctxEd = addCtxField(root, cur);",
                "final List<String> toolSel = new ArrayList<>(cur.toolList());",
                "if (toolSel.isEmpty()) {",
                "toolSel.addAll(SubAgentStore.subList(SubAgentStore.DEFAULT_TOOLS));",
                "}",
                "addToolsRow(root, toolSel);",
                "final EditText promptEd = addPromptSection(root, cur, locked);",
                "final EditText appendEd = addAppendField(root, cur);",
                "return new EditorInputs(nameEd, purposeEd, promptEd, appendEd, ctxEd,");
    }

    @Test
    public void saveFlowRunsInOrder() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private void saveSubAgent(final Dialog d, final String agentId, final SubAgentStore.Sub cur,"});
        assertInOrder(b,
                "final String nm = in.name.getText() == null ? \"\" : in.name.getText().toString().trim();",
                "final String bad = subAgentSaveError(agentId, cur, nm, in);",
                "if (bad != null) {",
                "host.toast(bad);",
                "applySubAgentFields(cur, in, nm);",
                "applySubAgentPrompt(cur, in, locked);",
                "SubAgentStore.save(act, agentId, cur);",
                "host.toast(subAgentSaveToast(cur, locked));",
                "d.dismiss();",
                "if (onSaved != null) {",
                "onSaved.run();",
                "}");
    }

    @Test
    public void threeGuardsKeepTheirOrderAndWording() {
        List<String> b = statements(bodyOf(sourceLines(), new String[]{
            "    private String subAgentSaveError(String agentId, SubAgentStore.Sub cur, String nm, EditorInputs in) {"}));
        assertInOrder(b,
                "if (nm.isEmpty()) {",
                    "return SubAgentManagerText.nameRequired();",
                    "}",
                "SubAgentStore.Sub other = SubAgentStore.byName(act, agentId, nm);",
                "if (other != null && !other.id.equals(cur.id)) {",
                "if (notBlank(in.model[0]) && !notBlank(in.baseUrl[0])) {",
                "return null;");
        assertEquals("三道校验之外不能再有别的判断", 11, b.size());
    }

    @Test
    public void fieldsAreWrittenBack() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private void applySubAgentFields(SubAgentStore.Sub cur, EditorInputs in, String nm) {"});
        assertInOrder(b,
                "cur.model = in.model[0] == null ? \"\" : in.model[0].trim();",
                "cur.baseUrl = in.baseUrl[0] == null ? \"\" : in.baseUrl[0].trim();",
                "cur.apiKey = in.apiKey[0] == null ? \"\" : in.apiKey[0].trim();",
                "cur.name = nm;",
                "cur.purpose = in.purpose.getText() == null ? \"\"",
                "cur.thinkLevel = in.think[0];",
                "cur.ctxTokens = parseCtx(in.ctx.getText() == null ? \"\" : in.ctx.getText().toString());",
                "cur.setTools(in.tools);",
                "cur.promptAppend = in.append.getText() == null ? \"\"");
    }

    @Test
    public void lockedPromptStillComesFromCode() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private void applySubAgentPrompt(SubAgentStore.Sub cur, EditorInputs in, boolean locked) {"});
        assertInOrder(b,
                "if (locked) {",
                "cur.prompt = SubAgentStore.builtinScreenPrompt();",
                "cur.promptCustom = false;",
                "} else {",
                "if (newPrompt.isEmpty()) {",
                "cur.promptCustom = false;",
                "} else if (!newPrompt.equals(cur.prompt == null ? \"\" : cur.prompt.trim())) {",
                "cur.promptCustom = true;",
                "cur.prompt = newPrompt;");
    }

    @Test
    public void saveToastKeepsItsThreeWording() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private String subAgentSaveToast(SubAgentStore.Sub cur, boolean locked) {"});
        assertInOrder(b,
                "return SubAgentManagerText.saveToast(cur.name, notBlank(cur.model), locked);");
    }

    @Test
    public void editorInputsHoldsTenFields() {
        List<String> b = statements(bodyOf(sourceLines(), new String[]{
            "    private static final class EditorInputs {"}));
        int fields = 0;
        for (String s : b) if (s.startsWith("final ") && s.endsWith(";")) fields++;
        assertEquals("EditorInputs 的字段数", 10, fields);
        assertInOrder(b,
                "final EditText name;",
                "final EditText purpose;",
                "final EditText prompt;",
                "final EditText append;",
                "final EditText ctx;",
                "final String[] model;",
                "final String[] baseUrl;",
                "final String[] apiKey;",
                "final int[] think;",
                "final List<String> tools;");
    }

    @Test
    public void noBareBlockScope() {
        for (String l : bodyOf(sourceLines(), MAIN_SIG)) {
            assertFalse("bare block scope is back", l.trim().equals("{"));
        }
    }

    @Test
    public void fileStaysCrlfOnly() {
        try {
            String text = new String(Files.readAllBytes(sourceFile().toPath()), StandardCharsets.UTF_8);
            assertTrue("SubAgentManagerPanel.java must stay CRLF", text.contains("\r\n"));
            for (String line : text.split("\n", -1)) {
                assertFalse("bare LF found", line.length() > 0 && !line.endsWith("\r")
                        && line.indexOf("\r") < 0);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<Integer> bad = indentOffenders(lines, signatureAt(lines, MAIN_SIG));
        assertTrue("showSubAgentEditor: " + bad, bad.isEmpty());
        for (String name : HELPERS) {
            bad = indentOffenders(lines, declIndex(lines, name));
            assertTrue(name + ": " + bad, bad.isEmpty());
        }
    }

    /** 4 空格一档，子块 = 语句首行 + 4，收块行 = 开块行；跨行续写不查缩进。 */
    private static List<Integer> indentOffenders(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        List<Integer> child = new ArrayList<Integer>();
        List<Integer> opener = new ArrayList<Integer>();
        child.add(8);
        opener.add(4);
        String prev = "";
        int stmtInd = 8;
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty()) continue;
            boolean comment = t.startsWith("//") || t.startsWith("/*") || t.startsWith("*");
            boolean cont = !comment && prev != "" && !prev.endsWith(";")
                    && !prev.endsWith("{") && !prev.endsWith("}");
            if (!cont) stmtInd = ind;
            int lead = 0;
            while (lead < t.length() && t.charAt(lead) == '}') lead++;
            int expect = lead > 0 ? opener.get(opener.size() - 1) : child.get(child.size() - 1);
            if (!cont && ind != expect) bad.add(i + 1);
            if (lead > 0 && child.size() == 1) {
                if (ind != 4) bad.add(i + 1);
                return bad;
            }
            String body = t.substring(lead);
            for (int k = 0; k < Math.min(lead, child.size() - 1); k++) {
                child.remove(child.size() - 1);
                opener.remove(opener.size() - 1);
            }
            int net = count(body, '{') - count(body, '}');
            if (net > 0) {
                for (int k = 0; k < net; k++) {
                    child.add(stmtInd + 4);
                    opener.add(stmtInd);
                }
            } else if (net < 0) {
                for (int k = 0; k < Math.min(-net, child.size() - 1); k++) {
                    child.remove(child.size() - 1);
                    opener.remove(opener.size() - 1);
                }
            }
            prev = comment ? "" : t;
        }
        return bad;
    }
}
