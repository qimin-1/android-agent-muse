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
 * 锁住第 318 轮对 GmProviderPanel.buildModelRow 的拆分：原来 56 行把「行底、勾选框、名字、测试结果、测试按钮
 * （后台线程 + 回主线程改色）、删除按钮」全内联在一个方法里，现在每个控件一个工厂方法，主方法只按顺序挂上去。
 *
 * <p>模型行契约：行底用 bg_edit、内边距 10/8、行间 dp(4)；勾选框直接增删 checkedModels；名字占 1 权重；
 * 结果文字按是否以 ✅ 开头取 accent/danger；测试按钮先显示「…」再起线程调 AiClient.testModel，回主线程写缓存并
 * 重设颜色；删除按钮只从编辑列表移除并立即重绘，真正生效要等保存。
 */
public class GmProviderPanelModelRowStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmProviderEditorPanel.java";

    private static final String SIG = "   private void buildModelRow(final LinearLayout modelListBox, final String mName,";

    private static final String SIG_BOX = "   private LinearLayout buildModelRowBox() {";

    private static final String SIG_CB = "   private CheckBox buildModelCheckbox(String mName, final Set<String> checkedModels) {";

    private static final String SIG_NAME = "   private TextView buildModelNameView(String mName) {";

    private static final String SIG_RES = "   private TextView buildModelResultView(String cached) {";

    private static final String SIG_TEST = "   private Button buildModelTestButton(final TextView resTv, final EditText baseEt, final EditText keyEt,";

    private static final String SIG_DEL = "   private Button buildModelDeleteButton(final String mName, final List<String> models,";

    private static final String[] MAIN = {
            "LinearLayout rowM = buildModelRowBox();",
            "LinearLayout top = new LinearLayout(this.activity);",
            "top.setOrientation(LinearLayout.HORIZONTAL);",
            "top.setGravity(16);",
            "top.addView(buildModelCheckbox(mName, checkedModels), new LinearLayout.LayoutParams(-2, -2));",
            "top.addView(buildModelNameView(mName), new LinearLayout.LayoutParams(0, -2, 1.0F));",
            "String cached = testResults.get(mName);",
            "TextView resTv = buildModelResultView(cached);",
            "top.addView(resTv);",
            "top.addView(buildModelTestButton(resTv, baseEt, keyEt, mName, testResults));",
            "top.addView(buildModelDeleteButton(mName, models, renderModels));",
            "rowM.addView(top);",
            "modelListBox.addView(rowM);",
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
        fail("GmProviderPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyMountsTheParts() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("buildModelRow must stay small (was 56 lines): " + b.size(), b.size() <= 20);
        assertEquals("model row statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsWidgets() {
        String all = bodyText(SIG);
        assertFalse("main must not build check boxes", all.contains("new CheckBox("));
        assertFalse("main must not build text views", all.contains("new TextView("));
        assertFalse("main must not start threads", all.contains("new Thread("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BOX, SIG_CB, SIG_NAME, SIG_RES, SIG_TEST, SIG_DEL}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void rowBoxKeepsEditStyle() {
        String b = bodyText(SIG_BOX);
        assertTrue(b.contains("rowM.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("rowM.setBackgroundResource(drawable.bg_edit);"));
        assertTrue(b.contains("rowM.setPadding(this.dp(10), this.dp(8), this.dp(10), this.dp(8));"));
        assertTrue(b.contains("rmlp.setMargins(0, this.dp(4), 0, 0);"));
        assertTrue(b.contains("return rowM;"));
    }

    @Test
    public void checkboxAndNameKeepRules() {
        String cb = bodyText(SIG_CB);
        assertTrue(cb.contains("cb.setChecked(checkedModels.contains(mName));"));
        assertTrue(cb.contains("if (on) {"));
        assertTrue(cb.contains("checkedModels.add(mName);"));
        assertTrue(cb.contains("} else {"));
        assertTrue(cb.contains("checkedModels.remove(mName);"));
        assertTrue(cb.contains("return cb;"));
        String nm = bodyText(SIG_NAME);
        assertTrue(nm.contains("name.setText(GmProviderText.modelName(mName));"));
        assertTrue(nm.contains("name.setTextColor(this.col(color.text));"));
        assertTrue(nm.contains("name.setTextSize(12.0F);"));
        assertTrue(nm.contains("return name;"));
    }

    @Test
    public void resultViewKeepsColoring() {
        String b = bodyText(SIG_RES);
        assertTrue(b.contains("resTv.setText(cached == null ? \"\" : cached);"));
        assertTrue(b.contains("resTv.setTextSize(10.0F);"));
        assertTrue(b.contains("resTv.setTextColor(cached != null && cached.startsWith(\"\u2705\") ? this.col(color.accent) : this.col(color.danger));"));
        assertTrue(b.contains("resTv.setPadding(0, 0, this.dp(6), 0);"));
        assertTrue(b.contains("return resTv;"));
    }

    @Test
    public void testButtonKeepsBackgroundThread() {
        String b = bodyText(SIG_TEST);
        assertTrue(b.contains("Button testBtn = this.ghostButton(GmProviderText.testButton());"));
        assertTrue(b.contains("resTv.setText(GmProviderText.testingPlaceholder());"));
        assertTrue(b.contains("String bu = baseEt.getText().toString().trim();"));
        assertTrue(b.contains("String ak = keyEt.getText().toString().trim();"));
        assertTrue(b.contains("(new Thread(() -> {"));
        assertTrue(b.contains("String r = AiClient.testModel(bu, ak, mName);"));
        assertTrue(b.contains("this.ui.post(() -> {"));
        assertTrue(b.contains("testResults.put(mName, r);"));
        assertTrue(b.contains("})).start();"));
        assertTrue(b.contains("return testBtn;"));
    }

    @Test
    public void deleteButtonKeepsEditOnlySemantics() {
        String b = bodyText(SIG_DEL);
        assertTrue(b.contains("Button del = this.ghostButton(GmProviderText.deleteModelIcon());"));
        assertTrue(b.contains("this.confirmDanger(GmProviderText.deleteModelTitle(),"));
        assertTrue(b.contains("GmProviderText.deleteModelMessage(mName)"));
        assertTrue(b.contains("models.remove(mName);"));
        assertTrue(b.contains("renderModels[0].run();"));
        assertTrue(b.contains("return del;"));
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
        fail("GmProviderPanel.java not found");
    }
}