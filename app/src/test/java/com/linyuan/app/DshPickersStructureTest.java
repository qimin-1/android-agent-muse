package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 338 轮把电脑端三个选择器从 MainActivity 搬进 ui/DshPickers：模型（含思考档位）、专家角色、
 * 以及两者的清单/应用 RPC 流程。
 *
 * <p>契约：模型清单来自 models.list、应用走 models.set（带 conversationId / provider / model，可带
 * reasoningEffort）；专家角色来自 presets.list、应用走 presets.use（「跟随默认」写空 id）；三个弹窗都是
 * 0.92 宽的卡片，列表限高 360/320dp；应用成功后刷新控制页状态。
 */
public class DshPickersStructureTest {

    private static final String ACT_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String PICK_REL = "src/main/java/com/linyuan/app/ui/DshPickers.java";

    private static final String[] SIGS = {
            "    private TextView dshPickRow(LinearLayout parent, String title, String sub, Runnable onClick) {",
            "    private LinearLayout dshPickerCard(String title, String hint) {",
            "    public void showDshModelPicker() {",
            "    private NestedLimitScrollView buildDshScroll(int maxHeightDp) {",
            "    private void addDshModelGroups(LinearLayout list, JSONArray groups,",
            "    private void addDshModelRow(LinearLayout list, JSONObject group, JSONObject m,",
            "    private void attachDshPickerCard(LinearLayout card, NestedLimitScrollView scroll,",
            "    private void showDshEffortPicker(String provider, String modelId, JSONObject reasoning, Runnable onApplied) {",
            "    private void applyDshModel(String provider, String modelId, String effort, Runnable onApplied) {",
            "    public void showDshPresetPicker() {",
            "    private void addDshDefaultPresetRow(LinearLayout list, final android.app.Dialog[] holder) {",
            "    private void addDshPresetRows(LinearLayout list, JSONArray presets,",
            "    private void addDshPresetRow(LinearLayout list, JSONObject p, final android.app.Dialog[] holder) {",
    };

    private static List<String> cacheAct;

    private static List<String> cachePick;

    private static synchronized List<String> actLines() {
        if (cacheAct == null) cacheAct = readLines(ACT_REL);
        return cacheAct;
    }

    private static synchronized List<String> pickLines() {
        if (cachePick == null) cachePick = readLines(PICK_REL);
        return cachePick;
    }

    private static List<String> readLines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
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
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static int at(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(sig)) {
                if (hit >= 0) fail("duplicate: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static String body(List<String> lines, String sig) {
        int decl = at(lines, sig);
        int open = decl;
        while (open < lines.size() && !lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return String.join("\n", lines.subList(open + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void mainActivityDelegatesToPickersWithHost() {
        String all = String.join("\n", actLines());
        // r339 起两处弹窗入口随控制面板搬进 ui/DshControl，这里只锁 Activity 的 Host 接线。
        assertTrue(all.contains("private DshPickers.Host dshPickerHost() {"));
        assertTrue(all.contains("import com.linyuan.app.ui.DshPickers;"));
        String ctrl = String.join("\n", readLines("src/main/java/com/linyuan/app/dsh/DshControl.java"));
        assertTrue(ctrl.contains("new DshPickers(pickersHost()).showDshModelPicker()"));
        assertTrue(ctrl.contains("new DshPickers(pickersHost()).showDshPresetPicker()"));
        for (String gone : new String[]{"private TextView dshPickRow(", "private void showDshModelPicker()",
                "private void showDshPresetPicker()", "private void applyDshModel(", "private void showDshEffortPicker("}) {
            assertFalse(gone, all.contains(gone));
        }
    }

    @Test
    public void pickersKeepDeclarationOrder() {
        List<String> p = pickLines();
        int prev = -1;
        for (String sig : SIGS) {
            int x = at(p, sig);
            assertTrue("order changed at: " + sig.trim(), x > prev);
            prev = x;
        }
        assertTrue(String.join("\n", p).contains("public final class DshPickers {"));
    }

    @Test
    public void hostExposesOnlyWhatActivityMustProvide() {
        String all = String.join("\n", pickLines());
        assertTrue(all.contains("public interface Host {"));
        for (String sig : new String[]{"Activity activity();", "int dp(int value);", "int col(int colorRes);",
                "void toast(String message);", "void dshRpc(String op, JSONObject args, DshClient.RpcCallback callback);",
                "long conversationId();", "void refreshStatus();", "String jsonText(JSONObject obj, String key);"}) {
            assertTrue("Host missing " + sig, all.contains(sig));
        }
        assertTrue(all.contains("private final Host host;"));
        assertTrue(all.contains("public DshPickers(Host host) {"));
    }

    @Test
    public void modelPickerKeepsRpcAndEffortBranch() {
        String b = body(pickLines(), "    public void showDshModelPicker() {");
        assertTrue(b.contains("host.dshRpc(\"models.list\", new JSONObject(), (ok, result, error) -> {"));
        assertTrue(b.contains("host.toast(DshPickerText.modelsFailed(error));"));
        assertTrue(b.contains("dshPickerCard(DshPickerText.modelPickerTitle(), DshPickerText.modelPickerHint())"));
        assertTrue(b.contains("NestedLimitScrollView scroll = buildDshScroll(360);"));
        String row = body(pickLines(), "    private void addDshModelRow(LinearLayout list, JSONObject group, JSONObject m,");
        assertTrue(row.contains("JSONArray efforts = reasoning == null ? null : reasoning.optJSONArray(\"efforts\");"));
        assertTrue(row.contains("showDshEffortPicker(provider, modelId, reasoning, onApplied);"));
        assertTrue(row.contains("applyDshModel(provider, modelId, null, onApplied);"));
        String eff = body(pickLines(), "    private void showDshEffortPicker(String provider, String modelId, JSONObject reasoning, Runnable onApplied) {");
        assertTrue(eff.contains("scroll.setMaxHeightPx(host.dp(320));"));
        assertTrue(eff.contains("dshPickRow(list, DshPickerText.defaultEffortLabel(def), \"\", () -> {"));
        assertTrue(eff.contains("applyDshModel(provider, modelId, id, onApplied);"));
    }

    @Test
    public void applyModelKeepsRequestAndFeedback() {
        String b = body(pickLines(), "    private void applyDshModel(String provider, String modelId, String effort, Runnable onApplied) {");
        assertTrue(b.contains("args.put(\"conversationId\", host.conversationId());"));
        assertTrue(b.contains("args.put(\"provider\", provider);"));
        assertTrue(b.contains("args.put(\"model\", modelId);"));
        assertTrue(b.contains("if (effort != null && !effort.isEmpty()) args.put(\"reasoningEffort\", effort);"));
        assertTrue(b.contains("host.toast(DshPickerText.switchingToast());"));
        assertTrue(b.contains("host.dshRpc(\"models.set\", args, (ok, result, error) -> {"));
        assertTrue(b.contains("host.toast(DshPickerText.switchFailed(error));"));
        assertTrue(b.contains("host.toast(DshPickerText.switchedToast(label, eff));"));
        assertTrue(b.contains("host.refreshStatus();"));
    }

    @Test
    public void presetPickerKeepsDefaultRowAndUse() {
        String b = body(pickLines(), "    public void showDshPresetPicker() {");
        assertTrue(b.contains("host.dshRpc(\"presets.list\", new JSONObject(), (ok, result, error) -> {"));
        assertTrue(b.contains("addDshDefaultPresetRow(list, holder);"));
        assertTrue(b.contains("addDshPresetRows(list, result.optJSONArray(\"presets\"), holder);"));
        String def = body(pickLines(), "    private void addDshDefaultPresetRow(LinearLayout list, final android.app.Dialog[] holder) {");
        assertTrue(def.contains("args.put(\"id\", \"\");"));
        assertTrue(def.contains("host.toast(DshPickerText.followDefaultToast());"));
        String single = body(pickLines(), "    private void addDshPresetRow(LinearLayout list, JSONObject p, final android.app.Dialog[] holder) {");
        assertTrue(single.contains("boolean isDefault = p.optBoolean(\"isDefault\", false);"));
        assertTrue(single.contains("if (isDefault) sub.append(DshPickerText.presetDefaultMarker());"));
        assertTrue(single.contains("host.toast(DshPickerText.presetAppliedToast(name, id));"));
    }

    @Test
    public void dialogShellKeepsWidthAndClose() {
        String b = body(pickLines(), "    private void attachDshPickerCard(LinearLayout card, NestedLimitScrollView scroll,");
        assertTrue(b.contains("holder[0] = StyledDialog.show(host.activity(), card, 0.92f);"));
        assertTrue(b.contains("close.setOnClickListener(v -> holder[0].dismiss());"));
        assertTrue(b.contains("Button close = StyledDialog.ghostBtn(host.activity(), CommonLabels.close());"));
    }

    @Test
    public void pickersDoNotTouchActivityDirectly() {
        String all = String.join("\n", pickLines());
        assertFalse(all.contains("MainActivity.this"));
        assertFalse(all.contains("runOnUiThread("));
        assertFalse(all.contains("class R "));
        assertTrue(all.contains("host.activity()"));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{ACT_REL, PICK_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used: " + rel, crlf, lf);
                        else assertEquals("no stray CR when LF is used: " + rel, 0, text.split("\r", -1).length - 1);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    found = true;
                    break;
                }
                dir = dir.getParentFile();
            }
            assertTrue(rel + " not found", found);
        }
    }
}