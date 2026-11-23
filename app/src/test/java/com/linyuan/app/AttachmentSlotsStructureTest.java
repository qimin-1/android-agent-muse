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
 * 锁住第 342 轮把输入框上方三格附件（待发清单 + 格子渲染）搬到 {@code ui/AttachmentSlots} 之后的结构。
 *
 * <p>三格是唯一允许「选了还没发」的地方：上限必须是 3、发送时必须一次取空并立刻重画、空格子要回调
 * Activity 打开选择器、✕ 必须按当下标删。任何一处退回本地副本，用户就会看到「第四条附件把界面撑坏」
 * 或「发出去还留着格子」。
 */
public class AttachmentSlotsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/AttachmentSlots.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String[] HOST_SIGS = {
        "        Context context();",
        "        int dp(int value);",
        "        int col(int colorRes);",
        "        ViewGroup row();",
        "        View emptySlot();",
        "        void onChanged();",
        "        void toast(String message);",
    };

    private static List<String> cache;
    private static List<String> mainCache;

    private static synchronized List<String> sourceLines() {
        if (cache == null) cache = read(REL);
        return cache;
    }

    private static synchronized List<String> mainLines() {
        if (mainCache == null) mainCache = read(MAIN_REL);
        return mainCache;
    }

    private static List<String> read(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return linesOf(f);
            File f2 = new File(dir, "app/" + rel);
            if (f2.isFile()) return linesOf(f2);
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
    }

    private static List<String> linesOf(File f) {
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

    private static int at(List<String> lines, String exact) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(exact)) {
                if (hit >= 0) fail("duplicate declaration: " + exact.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + exact.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, String exactSig) {
        int decl = at(lines, exactSig);
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(decl + 1, j);
        }
        throw new AssertionError("unterminated: " + exactSig.trim());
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

    @Test
    public void classShapeIsTheSlotsLayer() {
        List<String> l = sourceLines();
        assertEquals("package com.linyuan.app.ui;", l.get(0));
        assertTrue(l.contains("public final class AttachmentSlots {"));
        assertTrue("cap must stay 3", l.contains("    public static final int MAX = 3;"));
        assertTrue(l.contains("    public AttachmentSlots(Host host) {"));
        assertTrue(l.contains("    private final List<Attach> pending = new ArrayList<Attach>();"));
        String code = codeOnly(l);
        assertFalse("no Activity reference", code.contains("MainActivity"));
        assertFalse("no database", code.contains("AppDatabase"));
        assertFalse("no settings", code.contains("AppSettings"));
    }

    @Test
    public void attachKeepsThreePublicFields() {
        List<String> l = sourceLines();
        assertTrue(l.contains("    public static final class Attach {"));
        assertTrue(l.contains("        public final String kind;   // \"img\" | \"doc\""));
        assertTrue(l.contains("        public final String path;   // img: 图片文件路径；doc: content uri 字符串"));
        assertTrue(l.contains("        public final String name;   // 显示名"));
        assertTrue(l.contains("        public Attach(String kind, String path, String name) {"));
    }

    @Test
    public void hostContractIsExactlySevenMembersInOrder() {
        List<String> host = bodyAt(sourceLines(), "    public interface Host {");
        List<String> members = new ArrayList<String>();
        for (String s : host) {
            if (s.trim().isEmpty() || s.trim().startsWith("//")) continue;
            members.add(s);
        }
        assertEquals("Host member count changed", 7, members.size());
        assertEquals("Host signature order changed", Arrays.asList(HOST_SIGS), members);
    }

    @Test
    public void addCapsAtThreeAndNotifiesAfterRender() {
        String b = String.join("\n", bodyAt(sourceLines(), "    public void add(String kind, String path, String name) {"));
        List<String> lines = Arrays.asList(b.split("\n"));
        String[] order = {
            "if (pending.size() >= MAX) { host.toast(AttachmentSlotsText.maxAttachments(MAX)); return; }",
            "pending.add(new Attach(kind, path, name));",
            "render();",
            "host.onChanged();",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(lines, needle, from);
            assertTrue("add order broken: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void removeChecksBoundsThenRendersThenNotifies() {
        String b = String.join("\n", bodyAt(sourceLines(), "    public void remove(int index) {"));
        List<String> lines = Arrays.asList(b.split("\n"));
        String[] order = {
            "if (index < 0 || index >= pending.size()) return;",
            "pending.remove(index);",
            "render();",
            "host.onChanged();",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(lines, needle, from);
            assertTrue("remove order broken: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void takeAllCopiesThenClearsThenRenders() {
        String b = String.join("\n", bodyAt(sourceLines(), "    public List<Attach> takeAll() {"));
        List<String> lines = Arrays.asList(b.split("\n"));
        String[] order = {
            "List<Attach> batch = new ArrayList<Attach>(pending);",
            "pending.clear();",
            "render();",
            "return batch;",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(lines, needle, from);
            assertTrue("takeAll order broken: " + needle, at >= 0);
            from = at + 1;
        }
        assertTrue("takeAll must not mutate through a view", !b.contains("Collections.unmodifiable"));
    }

    @Test
    public void renderHidesEmptyRowAndLaysOutThreeCells() {
        String b = String.join("\n", bodyAt(sourceLines(), "    public void render() {"));
        List<String> lines = Arrays.asList(b.split("\n"));
        String[] order = {
            "ViewGroup slotsRow = host.row();",
            "if (slotsRow == null) return;",
            "LinearLayout row = (LinearLayout) slotsRow;",
            "row.removeAllViews();",
            "if (pending.isEmpty()) {",
            "row.setVisibility(View.GONE);",
            "return;",
            "row.setVisibility(View.VISIBLE);",
            "rowLp.bottomMargin = host.dp(6);",
            "for (int i = 0; i < MAX; i++) {",
            "View cell = i < pending.size() ? buildFilledSlot(i) : host.emptySlot();",
            "new LinearLayout.LayoutParams(0, host.dp(52), 1f)",
            "if (i > 0) lp.setMarginStart(host.dp(6));",
            "row.addView(cell, lp);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(lines, needle, from);
            assertTrue("render order broken: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void filledSlotKeepsThreePieces() {
        String b = String.join("\n", bodyAt(sourceLines(), "    private View buildFilledSlot(final int index) {"));
        String[] order = {
            "Attach a = pending.get(index);",
            "FrameLayout box = buildSlotBox();",
            "LinearLayout content = buildSlotContent(a);",
            "box.addView(content, clp);",
            "box.addView(buildSlotRemoveBadge(index));",
            "return box;",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(Arrays.asList(b.split("\n")), needle, from);
            assertTrue("filled slot broken: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void slotVisualsKeepTheirNumbers() {
        String box = String.join("\n", bodyAt(sourceLines(), "    private FrameLayout buildSlotBox() {"));
        assertTrue(box.contains("bg.setColor(host.col(R.color.bg));"));
        assertTrue(box.contains("bg.setCornerRadius(host.dp(10));"));
        assertTrue(box.contains("bg.setStroke(host.dp(1), host.col(R.color.border));"));

        String content = String.join("\n", bodyAt(sourceLines(), "    private LinearLayout buildSlotContent(Attach a) {"));
        assertTrue(content.contains("content.setPadding(host.dp(4), host.dp(4), host.dp(4), host.dp(4));"));
        assertTrue(content.contains("if (\"img\".equals(a.kind)) {"));
        assertTrue(content.contains("Bitmap bm = decodeThumb(a.path, host.dp(40));"));
        assertTrue(content.contains("iv.setImageResource(android.R.drawable.ic_menu_gallery);"));
        assertTrue(content.contains("new LinearLayout.LayoutParams(host.dp(42), host.dp(42))"));
        assertTrue(content.contains("nm.setTextSize(9);"));
        assertTrue(content.contains("android.text.TextUtils.TruncateAt.MIDDLE"));

        String badge = String.join("\n", bodyAt(sourceLines(),
                "    private TextView buildSlotRemoveBadge(final int index) {"));
        assertTrue(badge.contains("x.setText(\"✕\");"));
        assertTrue(badge.contains("xbg.setColor(0xCC3A4152);"));
        assertTrue(badge.contains("xbg.setShape(GradientDrawable.OVAL);"));
        assertTrue(badge.contains("host.dp(16), host.dp(16)"));
        assertTrue(badge.contains("xlp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;"));
        assertTrue(badge.contains("x.setOnClickListener(v -> remove(index));"));
    }

    @Test
    public void thumbDecoderDownsamplesByPowersOfTwo() {
        String b = String.join("\n", bodyAt(sourceLines(),
                "    private Bitmap decodeThumb(String path, int reqPx) {"));
        assertTrue(b.contains("o.inJustDecodeBounds = true;"));
        assertTrue(b.contains("while (o.outWidth / (sample * 2) >= reqPx) sample *= 2;"));
        assertTrue(b.contains("o2.inSampleSize = sample;"));
        assertTrue(b.contains("return BitmapFactory.decodeFile(path, o2);"));
        assertTrue("decode failure must degrade to null", b.contains("return null;"));
    }

    @Test
    public void mainActivityKeepsNoLocalListOrSlotsRow() {
        List<String> l = mainLines();
        String all = String.join("\n", l);
        assertFalse("local list is back", all.contains("pendingAttachments"));
        assertFalse("local slots row field is back", all.contains("private View attachSlotsRow"));
        assertFalse("old PendingAttach type is back", all.contains("static class PendingAttach"));
        for (String delegation : new String[]{
            "private void addAttachment(String kind, String path, String name) {",
            "private void removeAttachment(int index) {",
            "void renderAttachmentSlots() {",
        }) {
            boolean found = false;
            for (String q : l) {
                if (q.trim().equals(delegation)) { found = true; break; }
            }
            assertTrue("delegation lost: " + delegation, found);
        }
        assertTrue("lazy accessor missing", all.contains("attachmentSlots = new AttachmentSlots(attachmentSlotsHost());"));
        assertTrue("batch must be taken atomically", all.contains("return slots().takeAll();"));
        assertTrue("hasSendableContent must ask the new list", all.contains("!slots().isEmpty() || sendPipeline().hasPendingImageOrDoc()"));
    }

    @Test
    public void hostAdapterProvidesAllSevenMembers() {
        List<String> adapter = bodyAt(mainLines(), "    private AttachmentSlots.Host attachmentSlotsHost() {");
        int overrides = 0;
        for (String s : adapter) if (s.trim().startsWith("@Override")) overrides++;
        assertEquals("adapter must implement every Host member", 7, overrides);
        String all = String.join("\n", adapter);
        assertTrue(all.contains("return findViewById(R.id.attachSlotsRow);"));
        assertTrue(all.contains("return buildEmptySlot();"));
        assertTrue(all.contains("updateSendButtonMode();"));
    }

    @Test
    public void newFileIsLfOnly() {
        assertTrue("file must stay a real class, not a stub", sourceLines().size() > 190);
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertFalse("AttachmentSlots.java must stay LF", text.contains("\r\n"));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("AttachmentSlots.java not found");
    }

    private static String codeOnly(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String t = line.trim();
            if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") || t.startsWith("*/")) continue;
            sb.append(line).append('\n');
        }
        return sb.toString();
    }
}