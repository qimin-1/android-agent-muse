package com.linyuan.app.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住 r620：定时面板的「时:分」滚轮弹窗从 {@code ui/TimerSheet} 外提到
 * {@code ui/TimerTimePicker}。关键行为：两个 pick 重载都委托、滚轮仍是 24 小时 × 60 分钟、
 * 预览随滚轮刷新、按钮样式由发起方工厂提供、窗口宽度仍是 0.86 屏宽。
 */
public class TimerTimePickerStructureTest {

    private static final String PICKER = "src/main/java/com/linyuan/app/ui/TimerTimePicker.java";

    private static final String SHEET = "src/main/java/com/linyuan/app/ui/TimerSheet.java";

    private static String read(String rel) {
        try {
            File dir = new File("").getAbsoluteFile();
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                }
                dir = dir.getParentFile();
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return "";
    }

    @Test
    public void sheetDelegatesBothOverloadsToPicker() {
        String sheet = read(SHEET);
        assertTrue(sheet.contains("new TimerTimePicker(act, ui, this::mkSheetBtn).pick(onPicked);"));
        assertTrue(sheet.contains("new TimerTimePicker(act, ui, this::mkSheetBtn).pick(onPicked, initH, initM);"));
        assertFalse("滚轮实现应已搬走", sheet.contains("buildTimePickerRoot("));
        assertFalse("滚轮实现应已搬走", sheet.contains("addWheelPickers("));
    }

    @Test
    public void pickerKeepsTwentyFourHoursAndSixtyMinutes() {
        String src = read(PICKER);
        assertTrue(src.contains("for (int i = 0; i < 24; i++) {"));
        assertTrue(src.contains("hours[i] = TimerText.hourLabel(i);"));
        assertTrue(src.contains("for (int i = 0; i < 60; i++) {"));
        assertTrue(src.contains("mins[i] = TimerText.minuteLabel(i);"));
        assertTrue(src.contains("Math.max(0, Math.min(23, initH))"));
        assertTrue(src.contains("Math.max(0, Math.min(59, initM))"));
    }

    @Test
    public void pickerRefreshesPreviewWithWheelIndexes() {
        String src = read(PICKER);
        assertTrue(src.contains("hourPick.getIndex(), minPick.getIndex()"));
        assertTrue(src.contains("refreshPreview.run();"));
    }

    @Test
    public void pickerUsesButtonFactoryAndCommonLabels() {
        String src = read(PICKER);
        assertTrue(src.contains("buttons.make(CommonLabels.cancel())"));
        assertTrue(src.contains("buttons.make(CommonLabels.confirm())"));
    }

    @Test
    public void pickerKeepsWindowContract() {
        String src = read(PICKER);
        assertTrue(src.contains("lp.width = ui.dialogWidthPx(0.86F);"));
        assertTrue(src.contains("lp.height = WindowManager.LayoutParams.WRAP_CONTENT;"));
        assertTrue(src.contains("d.getWindow().setBackgroundDrawable(new ColorDrawable(0));"));
    }
}