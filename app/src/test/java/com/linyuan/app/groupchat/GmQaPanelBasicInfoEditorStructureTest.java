package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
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
 * 锁住 GmQaPanel 的「基础信息」编辑弹窗（第 170 轮把 showBasicInfoEditor 里的
 * 底板 / 标题 / 输入框 / 保存 / 尺寸搬成 buildBasicInfoBox / buildBasicInfoHeader /
 * buildBasicInfoInput / saveBasicInfo / sizeBasicInfoDialog）。
 *
 * <p>这条链路只有群聊里点「基础信息」才会走到：顺序错一位就是空弹窗、保存不进库、
 * 或者窗口占满屏。这里钉的是**装配顺序、五个 helper 的声明与调用次数、
 * 每段关键落点，以及 3 空格缩进**。
 */
public class GmQaPanelBasicInfoEditorStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmQaPanel.java";
    private static final String SIG =
            "   private void showBasicInfoEditor(AppDatabase.GmBasicInfo editing, Runnable onSaved) {";

    private static final String[] HELPER_SIGS = {
        "   private LinearLayout buildBasicInfoBox(final Dialog dlg, AppDatabase.GmBasicInfo editing, Runnable onSaved) {",
        "   private TextView buildBasicInfoHeader(AppDatabase.GmBasicInfo editing) {",
        "   private EditText buildBasicInfoInput(AppDatabase.GmBasicInfo editing) {",
        "   private void saveBasicInfo(Dialog dlg, EditText eBody, AppDatabase.GmBasicInfo editing, Runnable onSaved) {",
        "   private void sizeBasicInfoDialog(Dialog dlg) {",
    };

    private static final String[] HELPER_NAMES = {
        "buildBasicInfoBox", "buildBasicInfoHeader", "buildBasicInfoInput",
        "saveBasicInfo", "sizeBasicInfoDialog",
    };

    private static final String[] ALLOWED = {
        "final Dialog dlg = new Dialog(this.activity);",
        "dlg.setContentView(this.buildBasicInfoBox(dlg, editing, onSaved));",
        "this.sizeBasicInfoDialog(dlg);",
        "dlg.show();",
    };

    private static final String[][] REQUIRED = {
        {
            "LinearLayout box = new LinearLayout(this.activity);",
            "box.setOrientation(1);",
            "bg.setColor(this.col(color.surface));",
            "bg.setCornerRadius((float) this.dp(20));",
            "bg.setStroke(this.dp(1), this.col(color.border));",
            "box.setBackground(bg);",
            "box.setPadding(this.dp(18), this.dp(16), this.dp(18), this.dp(14));",
            "box.addView(this.buildBasicInfoHeader(editing));",
            "final EditText eBody = this.buildBasicInfoInput(editing);",
            "bodyWrap.setMaxHeightPx((int) ((float) this.activity.getResources()",
            "elp.setMargins(0, this.dp(10), 0, 0);",
            "box.addView(bodyWrap, elp);",
            "Button save = this.rowActionButton(editing == null ? GmShellText.saveLabel() : GmQaText.saveEdits(), true, null);",
            "save.setOnClickListener((v) -> this.saveBasicInfo(dlg, eBody, editing, onSaved));",
            "Button cancel = this.rowActionButton(GmShellText.cancelLabel(), false, (v) -> dlg.dismiss());",
            "clp.setMarginStart(this.dp(8));",
            "brlp.setMargins(0, this.dp(14), 0, 0);",
            "box.addView(btnRow, brlp);",
            "return box;",
        },
        {
            "TextView h = new TextView(this.activity);",
            "h.setText(GmQaText.editorTitle(editing == null));",
            "h.setTextColor(this.col(color.text));",
            "h.setTextSize(16.0F);",
            "h.setTypeface((Typeface) null, 1);",
            "return h;",
        },
        {
            "final EditText eBody = new EditText(this.activity);",
            "String init = editing == null ? \"\" : (editing.content == null ? \"\" : editing.content);",
            "eBody.setText(init);",
            "eBody.setHint(",
            "eBody.setBackgroundResource(drawable.bg_edit);",
            "eBody.setPadding(this.dp(12), this.dp(12), this.dp(12), this.dp(12));",
            "eBody.setTextColor(this.col(color.text));",
            "eBody.setHintTextColor(this.col(color.muted));",
            "eBody.setTextSize(13.0F);",
            "eBody.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);",
            "eBody.setMinLines(6);",
            "eBody.setVerticalScrollBarEnabled(false);",
            "eBody.setInputType(android.text.InputType.TYPE_CLASS_TEXT",
            "| android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);",
            "return eBody;",
        },
        {
            "String bo = eBody.getText().toString().trim();",
            "if (bo.isEmpty()) {",
            "this.showToast(GmQaText.needContent());",
            "return;",
            "String ti = bo.length() > 24 ? bo.substring(0, 24) + GmQaText.ellipsis() : bo;",
            "this.db.insertGmBasicInfo(ti, bo, \"\");",
            "this.db.updateGmBasicInfo(editing.id, ti, bo, \"\");",
            "dlg.dismiss();",
            "this.showToast(editing == null ? GmQaText.added() : GmQaText.saved());",
            "if (onSaved != null) onSaved.run();",
        },
        {
            "if (dlg.getWindow() != null) {",
            "dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));",
            "WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();",
            "lp.width = (int) ((float) this.activity.getResources().getDisplayMetrics().widthPixels * 0.9F);",
            "lp.height = -2;",
            "dlg.getWindow().setAttributes(lp);",
        },
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return cache = readLines(f2);
            dir = dir.getParentFile();
        }
        fail("GmQaPanel.java not found from " + new File("").getAbsolutePath());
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

    private static List<String> bodyOf(List<String> lines, String sig) {
        int decl = lines.indexOf(sig);
        assertTrue("method not found: " + sig.trim(), decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method: " + sig.trim());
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

    private static int countCalls(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) {
            if (l.contains(needle) && !l.trim().startsWith("private ")) n++;
        }
        return n;
    }

    @Test
    public void showBasicInfoEditorOnlyAssembles() {
        List<String> b = bodyOf(sourceLines(), SIG);
        assertTrue("showBasicInfoEditor must stay small (was 81 lines): " + b.size(), b.size() <= 8);
        List<String> st = new ArrayList<String>();
        for (String l : b) if (!l.trim().isEmpty()) st.add(l.trim());
        List<String> allowed = Arrays.asList(ALLOWED);
        for (String s : st) {
            assertTrue("unexpected statement in showBasicInfoEditor: " + s, allowed.contains(s));
        }
        // 5 = 检查器里的 6 条去掉方法末尾那个收尾的 }
        assertEquals("showBasicInfoEditor statement count changed", 4, st.size());
    }

    @Test
    public void assemblyOrderIsContentSizeShow() {
        List<String> b = bodyOf(sourceLines(), SIG);
        int dialog = indexOfFrom(b, "final Dialog dlg = new Dialog(this.activity);", 0);
        int content = indexOfFrom(b, "dlg.setContentView(this.buildBasicInfoBox(dlg, editing, onSaved));", 0);
        int size = indexOfFrom(b, "this.sizeBasicInfoDialog(dlg);", 0);
        int show = indexOfFrom(b, "dlg.show();", 0);
        assertTrue("先建窗", dialog >= 0);
        assertTrue("内容先于尺寸", content > dialog && size > content);
        assertTrue("尺寸定完才 show", show > size);
    }

    @Test
    public void everyHelperIsDeclaredOnceWithExpectedCalls() {
        List<String> lines = sourceLines();
        for (String name : HELPER_NAMES) {
            assertEquals("call count for " + name, 1, countCalls(lines, name + "("));
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("showBasicInfoEditor not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = lines.indexOf(sig);
            assertTrue("helper not found after showBasicInfoEditor: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void eachHelperKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helper = bodyOf(lines, HELPER_SIGS[i]);
            int from = 0;
            for (String needle : REQUIRED[i]) {
                int at = indexOfFrom(helper, needle, from);
                assertTrue(HELPER_SIGS[i].trim() + " lost or reordered: " + needle, at >= 0);
                from = at + 1;
            }
        }
    }

    @Test
    public void boxBuildsBackgroundThenHeaderThenInputThenButtons() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[0]);
        int color = indexOfFrom(b, "bg.setColor(this.col(color.surface));", 0);
        int corner = indexOfFrom(b, "bg.setCornerRadius((float) this.dp(20));", 0);
        int stroke = indexOfFrom(b, "bg.setStroke(this.dp(1), this.col(color.border));", 0);
        int background = indexOfFrom(b, "box.setBackground(bg);", 0);
        int header = indexOfFrom(b, "box.addView(this.buildBasicInfoHeader(editing));", 0);
        int input = indexOfFrom(b, "final EditText eBody = this.buildBasicInfoInput(editing);", 0);
        int save = indexOfFrom(b, "Button save = this.rowActionButton(", 0);
        int cancel = indexOfFrom(b, "Button cancel = this.rowActionButton(", 0);
        int returnBox = indexOfFrom(b, "return box;", 0);
        assertTrue("底色先于圆角和描边，再贴到 box 上", color >= 0 && corner > color && stroke > corner
                && background > stroke);
        assertTrue("标题先于输入框", header > background && input > header);
        assertTrue("保存键先于取消键", save > input && cancel > save);
        assertTrue("最后才 return box", returnBox > cancel);
    }

    @Test
    public void saveValidatesThenWritesThenClosesThenNotifies() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[3]);
        int trim = indexOfFrom(b, "String bo = eBody.getText().toString().trim();", 0);
        int guard = indexOfFrom(b, "if (bo.isEmpty()) {", 0);
        int truncate = indexOfFrom(b, "bo.substring(0, 24)", 0);
        int insert = indexOfFrom(b, "this.db.insertGmBasicInfo(ti, bo, \"\");", 0);
        int update = indexOfFrom(b, "this.db.updateGmBasicInfo(editing.id, ti, bo, \"\");", 0);
        int dismiss = indexOfFrom(b, "dlg.dismiss();", 0);
        int toast = indexOfFrom(b, "this.showToast(editing == null ? GmQaText.added() : GmQaText.saved());", 0);
        int saved = indexOfFrom(b, "if (onSaved != null) onSaved.run();", 0);
        assertTrue("先取正文再拦空", trim >= 0 && guard > trim);
        assertTrue("标题按 24 字截断，再入库", truncate > guard && insert > truncate);
        assertTrue("新加与更新两条路都在", update > insert);
        assertTrue("写完关窗 → toast → 回调", dismiss > update && toast > dismiss && saved > toast);
    }

    @Test
    public void sizeDialogDropsBackgroundAndUses90PercentWidth() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[4]);
        int negate = indexOfFrom(b, "dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));", 0);
        int width = indexOfFrom(b, "widthPixels * 0.9F);", 0);
        int height = indexOfFrom(b, "lp.height = -2;", 0);
        int apply = indexOfFrom(b, "dlg.getWindow().setAttributes(lp);", 0);
        assertTrue("先去底色", negate >= 0);
        assertTrue("宽度按屏宽 90%", width > negate);
        assertTrue("高度随内容", height > width);
        assertTrue("最后一次性 setAttributes", apply > height);
    }

    @Test
    public void headerSwitchesTitleByEditing() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[1]);
        int title = indexOfFrom(b, "h.setText(GmQaText.editorTitle(editing == null));", 0);
        int size = indexOfFrom(b, "h.setTextSize(16.0F);", 0);
        int bold = indexOfFrom(b, "h.setTypeface((Typeface) null, 1);", 0);
        assertTrue("标题按「添加 / 编辑」切换", title >= 0);
        assertTrue("16 号字", size > title);
        assertTrue("加粗", bold > size);
    }

    @Test
    public void inputPrefillsOldContentAndStaysMultiLine() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[2]);
        int prefill = indexOfFrom(b, "editing.content == null ? \"\" : editing.content", 0);
        int setText = indexOfFrom(b, "eBody.setText(init);", 0);
        int lines = indexOfFrom(b, "eBody.setMinLines(6);", 0);
        int multi = indexOfFrom(b, "TYPE_TEXT_FLAG_MULTI_LINE);", 0);
        int returnInput = indexOfFrom(b, "return eBody;", 0);
        assertTrue("旧内容要回填", prefill >= 0 && setText > prefill);
        assertTrue("6 行起步", lines > setText);
        assertTrue("多行输入", multi > lines);
        assertTrue("最后才 return eBody", returnInput > multi);
    }

    @Test
    public void noBareBlockScope() {
        for (String l : bodyOf(sourceLines(), SIG)) {
            assertTrue("bare block scope is back: " + l, !l.trim().equals("{"));
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<String> names = new ArrayList<String>();
        names.add("showBasicInfoEditor");
        names.addAll(Arrays.asList(HELPER_NAMES));
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
    }

    private static List<Integer> indentOffenders(List<String> lines, String name) {
        int decl = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if ((t.startsWith("private ") || t.startsWith("public ")) && t.contains(" " + name + "(")) {
                decl = i;
            }
        }
        assertTrue("method not found: " + name, decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        String prev = "";
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty()) continue;
            if (t.startsWith("//") || t.startsWith("/*") || t.startsWith("*")) {
                depth += count(l, '{') - count(l, '}');
                continue;
            }
            boolean close = t.startsWith("}");
            if (close) depth--;
            if (depth < 0) {
                if (ind != 3) bad.add(i + 1);
                return bad;
            }
            if (close || (!t.startsWith("//") && !isContinuation(prev, t))) {
                if (ind != 6 + 3 * depth) bad.add(i + 1);
            }
            if (close) depth++;
            depth += count(l, '{') - count(l, '}');
            prev = t;
        }
        return bad;
    }

    private static boolean isContinuation(String prev, String cur) {
        if (prev.endsWith("+") || prev.endsWith("?") || prev.endsWith(":")
                || prev.endsWith("&&") || prev.endsWith("||") || prev.endsWith("|")
                || prev.endsWith(",") || prev.endsWith("=") || prev.endsWith("(")) {
            return true;
        }
        return cur.startsWith("+") || cur.startsWith("?") || cur.startsWith(":")
                || cur.startsWith("&&") || cur.startsWith("||") || cur.startsWith("|")
                || cur.startsWith(".");
    }
}
