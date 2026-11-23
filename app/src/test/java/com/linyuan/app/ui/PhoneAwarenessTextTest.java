package com.linyuan.app.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 「手机感知」设置段固定文案的精确值（r500 收口）。 */
public class PhoneAwarenessTextTest {

    @Test
    public void labelsAndGlyphsAreExact() {
        assertEquals("\ud83d\udcf1 手机感知", PhoneAwarenessText.sectionTitle());
        assertEquals("▸", PhoneAwarenessText.expandGlyph());
        assertEquals("▾", PhoneAwarenessText.collapseGlyph());
        assertEquals("开启手机感知", PhoneAwarenessText.masterLabel());
        assertEquals("后台静默记录", PhoneAwarenessText.idleLabel());
        assertEquals("位置感知", PhoneAwarenessText.locationLabel());
        assertEquals("通话记录", PhoneAwarenessText.callLabel());
        assertEquals("通知读取", PhoneAwarenessText.notificationLabel());
    }

    @Test
    public void descriptionKeepsRetentionAndPrivacy() {
        String d = PhoneAwarenessText.description();
        assertTrue(d.startsWith("让主对话的 AI 每一轮都知道手机在发生什么："));
        assertTrue(d.contains("5 分钟粒度留 7 天"));
        assertTrue(d.contains("归档保留 1 年"));
        assertTrue(d.contains("read_phone_history"));
        assertTrue(d.contains("系统密钥加密存储"));
        assertTrue(d.endsWith("你输入的内容永远不记。"));
        assertEquals(2, d.split("\n", -1).length - 1);
    }

    @Test
    public void permissionButtonsKeepOrder() {
        assertArrayEquals(new String[]{
                "使用情况访问", "无障碍设置", "位置权限",
                "通话权限", "通知使用权", "日历权限",
                "联系人权限", "短信权限", "运动权限",
                "应用权限总览", "清空全部记录"}, PhoneAwarenessText.permissionButtons());
    }

    @Test
    public void clearConfirmCarriesRowCount() {
        assertEquals("清空全部记录？", PhoneAwarenessText.clearConfirmTitle());
        assertEquals("全部清空", PhoneAwarenessText.clearPositive());
        assertEquals("已清空手机感知的全部记录", PhoneAwarenessText.clearedToast());
        String m = PhoneAwarenessText.clearConfirmMessage(42);
        assertTrue(m.startsWith("将删除手机感知库里的**全部**记录："));
        assertTrue(m.contains("· 按天归档的统计（保留 1 年的那份也会删）\n\n共 42 行。"));
        assertTrue(m.endsWith("删除后无法恢复（设置开关与权限不受影响）。"));
    }

    @Test
    public void statusSegmentsKeepStates() {
        assertEquals("状态：已开启", PhoneAwarenessText.statusHead(true));
        assertEquals("状态：已关闭", PhoneAwarenessText.statusHead(false));
        assertEquals(" · 电量 82%", PhoneAwarenessText.batterySegment("82%"));
        assertEquals(" · 电量 读不到", PhoneAwarenessText.batterySegment(null));
        assertEquals("\n权限：使用情况访问 已授权", PhoneAwarenessText.permissionHead(true));
        assertEquals(" · 无障碍服务 未开启", PhoneAwarenessText.accessibilitySegment(false));
        assertEquals(" · 位置 缺权限", PhoneAwarenessText.locationSegment(true, false));
        assertEquals(" · 位置 已关闭", PhoneAwarenessText.locationSegment(false, true));
        assertEquals(" · 通话 已授权", PhoneAwarenessText.callsSegment(true, true));
        assertEquals(" · 通知 缺授权", PhoneAwarenessText.notificationSegment(false, true));
        assertEquals(" · 日历 未授权", PhoneAwarenessText.calendarSegment(false));
        assertEquals(" · 联系人 已授权", PhoneAwarenessText.contactsSegment(true));
        assertEquals(" · 短信 未授权", PhoneAwarenessText.smsSegment(false));
        assertEquals("\n占用：库里 9 行（5 分钟粒度 7 天 + 每天合计归档 1 年）；"
                + "每轮随提示词注入约 200 token（上限 400） · 加密 已开启（系统密钥）",
                PhoneAwarenessText.occupancyLine(9, 200, 400, true));
        assertTrue(PhoneAwarenessText.occupancyLine(0, 0, 1, false)
                .endsWith("· 加密 不可用，明文存储"));
    }

    @Test
    public void collectLayerLabelsAndLogs() {
        assertEquals("未知应用", PhoneAwarenessText.unknownApp());
        assertEquals("本应用", PhoneAwarenessText.selfApp());
        assertEquals("正在充电", PhoneAwarenessText.charging());
        assertEquals("（正在充电）", PhoneAwarenessText.chargingSuffix());
        assertEquals("通话导入：12 条（自 0）", PhoneAwarenessText.callImport(12, 0L));
        assertEquals("通话导入失败: boom", PhoneAwarenessText.callImportFailed() + "boom");
        assertEquals("读到步数总数 = 1234.0", PhoneAwarenessText.stepsTotal(1234f));
        assertEquals("读步数失败: boom", PhoneAwarenessText.stepsReadFailed() + "boom");
        assertEquals("missing the activity permission (运动权限) - this device's step sensor requires it (设置 → 手机感知 → 运动权限)",
                PhoneAwarenessText.stepPermissionMissing());
    }
}