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
 * 锁住第 253 轮对 TapRecorderOverlay 的拆分：构造函数 59 行（自身透明设置 + 点层 + 四支画笔 + 顶部提示 +
 * 底部控制条）与 onTouchEvent 66 行（DOWN/MOVE/UP/CANCEL 四段手感逻辑）。
 *
 * <p>点记录器的手感全在这些分支里：按下命中点要挂 600ms 删除计时器、移动超过容差才判拖动并撤计时器、
 * 松手按「拖过 → 删过 → 新记」的优先级、系统取消也要把拖过的点回报。任何一处顺序改动都会让用户
 * 误删或记错点位。
 */
public class TapRecorderOverlayStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/TapRecorderOverlay.java";

    private static final String SIG_CTOR = "    public TapRecorderOverlay(Context context, String appLabel, Listener listener) {";

    private static final String SIG_DOT = "    private DotLayer setupDotLayer(Context context) {";

    private static final String SIG_PAINT = "    private void setupPaints() {";

    private static final String SIG_HINT = "    private void addRecordingHint(Context context) {";

    private static final String SIG_BAR = "    private void addControlBar(Context context) {";

    private static final String SIG_TOUCH = "    public boolean onTouchEvent(MotionEvent ev) {";

    private static final String SIG_DOWN = "    private void handleTouchDown(MotionEvent ev) {";

    private static final String SIG_MOVE = "    private void handleTouchMove(MotionEvent ev) {";

    private static final String SIG_UP = "    private boolean handleTouchUp(MotionEvent ev) {";

    private static final String SIG_CANCEL = "    private void handleTouchCancel() {";

    private static final String[] CTOR = {
            "super(context);",
            "this.listener = listener;",
            "setBackgroundColor(0x11000000);",
            "setClickable(true);",
            "setFocusable(true);",
            "dotLayer = setupDotLayer(context);",
            "setupPaints();",
            "addRecordingHint(context);",
            "addControlBar(context);",
    };

    private static final String[] TOUCH = {
            "switch (ev.getActionMasked()) {",
            "case MotionEvent.ACTION_DOWN: {",
            "handleTouchDown(ev);",
            "return true;",
            "}",
            "case MotionEvent.ACTION_MOVE: {",
            "handleTouchMove(ev);",
            "return true;",
            "}",
            "case MotionEvent.ACTION_UP: {",
            "return handleTouchUp(ev);",
            "}",
            "case MotionEvent.ACTION_CANCEL: {",
            "handleTouchCancel();",
            "return true;",
            "}",
            "}",
            "return true;",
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
        fail("TapRecorderOverlay.java not found from " + new File("").getAbsolutePath());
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
    public void constructorOnlySetsUpParts() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_CTOR));
        assertTrue("constructor must stay small (was 59 lines): " + b.size(), b.size() <= 12);
        assertEquals("constructor statement list changed", Arrays.asList(CTOR), statements(b));
    }

    @Test
    public void constructorHelpersFollowInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG_CTOR);
        for (String sig : new String[]{SIG_DOT, SIG_PAINT, SIG_HINT, SIG_BAR}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void dotLayerAndPaintsKeepValues() {
        String dot = bodyText(SIG_DOT);
        assertTrue(dot.contains("DotLayer layer = new DotLayer(context);"));
        assertTrue(dot.contains("layer.setClickable(false);"));
        assertTrue(dot.contains("addView(layer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));"));
        assertTrue(dot.contains("return layer;"));

        String paint = bodyText(SIG_PAINT);
        assertTrue(paint.contains("dotPaint.setColor(0x99FF5252);"));
        assertTrue(paint.contains("ringPaint.setStyle(Paint.Style.STROKE);"));
        assertTrue(paint.contains("ringPaint.setStrokeWidth(dp(2));"));
        assertTrue(paint.contains("ringPaint.setColor(0xFFFFEB3B);"));
        assertTrue(paint.contains("textPaint.setTextSize(dp(13));"));
        assertTrue(paint.contains("textPaint.setFakeBoldText(true);"));
        assertTrue(paint.contains("pillPaint.setColor(0xF0B71C1C);"));
    }

    @Test
    public void hintAndBarKeepCopyAndButtons() {
        String hint = bodyText(SIG_HINT);
        assertTrue(hint.contains("hint.setText(com.linyuan.app.core.TapRecordingText.overlayHintHead()"));
        assertTrue(hint.contains("+ com.linyuan.app.core.TapRecordingText.overlayHintBody()"));
        assertTrue(hint.contains("hp.gravity = Gravity.TOP;"));
        assertTrue(hint.contains("hp.setMargins(dp(10), dp(6), dp(10), 0);"));

        String bar = bodyText(SIG_BAR);
        assertTrue(bar.contains("android.widget.Button undo = mkBtn(context, com.linyuan.app.core.TapRecordingText.undoButton(), 0xFF616161);"));
        assertTrue(bar.contains("if (!dots.isEmpty()) deleteDot(dots.size() - 1);"));
        assertTrue(bar.contains("android.widget.Button clear = mkBtn(context, com.linyuan.app.core.TapRecordingText.clearButton(), 0xFFC62828);"));
        assertTrue(bar.contains("if (listener != null) listener.onClearRequested();"));
        assertTrue(bar.contains("android.widget.Button done = mkBtn(context, com.linyuan.app.core.TapRecordingText.finishButton(), 0xFF2E7D32);"));
        assertTrue(bar.contains("if (listener != null) listener.onFinish();"));
        assertTrue(bar.contains("bp.bottomMargin = dp(90);"));
    }

    @Test
    public void touchOnlyDispatchesToHandlers() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_TOUCH));
        assertTrue("onTouchEvent must stay small (was 66 lines): " + b.size(), b.size() <= 22);
        assertEquals("touch statement list changed", Arrays.asList(TOUCH), statements(b));
    }

    @Test
    public void handlersFollowTouchInActionOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG_TOUCH);
        for (String sig : new String[]{SIG_DOWN, SIG_MOVE, SIG_UP, SIG_CANCEL}) {
            int at = signatureAt(lines, sig);
            assertTrue("handler must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void downKeepsArmingTimer() {
        String b = bodyText(SIG_DOWN);
        assertTrue(b.contains("downX = ev.getX();"));
        assertTrue(b.contains("dragMoved = false;"));
        assertTrue(b.contains("deleteArmed = false;"));
        assertTrue(b.contains("dragIndex = findDotNear(downX, downY);"));
        assertTrue(b.contains("postDelayed(armDelete, ARM_DELETE_MS);"));
    }

    @Test
    public void moveKeepsToleranceAndDisarm() {
        String b = bodyText(SIG_MOVE);
        assertTrue(b.contains("float tol = dp(MOVE_TOLERANCE_DP);"));
        assertTrue(b.contains("if (!dragMoved && (dx > tol || dy > tol)) {"));
        assertTrue(b.contains("removeCallbacks(armDelete);"));
        assertTrue(b.contains("dots.set(dragIndex, new float[]{ev.getX(), ev.getY()});"));
    }

    @Test
    public void upKeepsPriorityOrder() {
        String b = bodyText(SIG_UP);
        int removed = b.indexOf("removeCallbacks(armDelete);");
        int moved = b.indexOf("if (moved) {");
        int armed = b.indexOf("if (armed) {");
        assertTrue("timer must be cleared first", removed >= 0 && moved > removed);
        assertTrue("moved must be checked before armed", armed > moved);
        assertTrue(b.contains("recordTap(ev.getX(), ev.getY());"));
        assertTrue(b.contains("return true;"));
    }

    @Test
    public void cancelKeepsReportingDraggedDot() {
        String b = bodyText(SIG_CANCEL);
        assertTrue(b.contains("if (dragIndex >= 0 && dragMoved && dragIndex < dots.size()) notifyMoved(dragIndex);"));
        assertTrue(b.contains("dragIndex = -1;"));
        assertTrue(b.contains("deleteArmed = false;"));
        assertTrue(b.contains("dotLayer.invalidate();"));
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
        fail("TapRecorderOverlay.java not found");
    }
}