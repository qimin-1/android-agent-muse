package com.linyuan.app.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住 r622：灵动岛的胶囊底板、波形与跑马灯文本从 {@code ui/BrowserIslandView} 外提。
 * 关键行为：5 根波形、相位 130ms、思考点每 400ms 一个「·」、截尾先压平换行并保留代理对。
 */
public class IslandPartsStructureTest {

    private static final String VIEW = "src/main/java/com/linyuan/app/ui/BrowserIslandView.java";

    private static String read(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return "";
    }

    @Test
    public void viewNoLongerHostsInnerClasses() {
        String src = read(VIEW);
        // L-010：状态机与逐帧绘制已外提到 IslandViewCore，用法允许落在两个文件里。
        String all = src + "\n" + read("src/main/java/com/linyuan/app/ui/IslandViewCore.java");
        assertFalse(src.contains("private static class CapsuleBg"));
        assertFalse(src.contains("private static class WaveBarsView"));
        assertFalse(src.contains("private static String tail("));
        assertTrue(all.contains("new IslandCapsuleBg("));
        assertTrue(all.contains("new IslandWaveBarsView("));
        assertTrue(all.contains("IslandMarqueeText.tail("));
    }

    @Test
    public void waveBarsKeepFiveBarsAndPhase() {
        String src = read("src/main/java/com/linyuan/app/ui/IslandWaveBarsView.java");
        assertTrue(src.contains("int n = 5;"));
        assertTrue(src.contains("Math.sin(now / 130.0 + (phaseBase + i) * 1.25)"));
        assertTrue(src.contains("p.setColor(0xFFFFFFFF);"));
    }

    @Test
    public void marqueeTextKeepsDotCadenceAndSurrogates() {
        String src = read("src/main/java/com/linyuan/app/ui/IslandMarqueeText.java");
        assertTrue(src.contains("(now / 400) % (max + 1)"));
        assertTrue(src.contains("b.append(\"·\")"));
        assertTrue(src.contains("s = s.replace(\"\\n\", \" \").trim();"));
        assertTrue(src.contains("Character.isLowSurrogate(s.charAt(start))"));
        assertTrue(src.contains("return \"…\" + s.substring(start);"));
    }

    @Test
    public void capsuleKeepsRoundedRectDraw() {
        String src = read("src/main/java/com/linyuan/app/ui/IslandCapsuleBg.java");
        assertTrue(src.contains("outer.addRoundRect(rect, r, r, Path.Direction.CW);"));
        assertTrue(src.contains("if (strokeWidth > 0 && strokeColor != 0) cv.drawPath(outer, stroke);"));
        assertTrue(src.contains("return PixelFormat.TRANSLUCENT;"));
    }
}