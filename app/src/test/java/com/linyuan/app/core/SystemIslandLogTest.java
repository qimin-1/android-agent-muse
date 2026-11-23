package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SystemIslandLogTest {

    private static RuntimeException boom() {
        return new RuntimeException("boom");
    }

    @Test
    public void mountLifecycle() {
        assertEquals("岛被摘掉 → 立即重挂", SystemIslandLog.removedRewarn());
        assertEquals("即时重挂失败: java.lang.RuntimeException: boom",
                SystemIslandLog.immediateRewarnFailed(boom()));
        assertEquals("挂载失败: java.lang.RuntimeException: boom",
                SystemIslandLog.mountFailed(boom()));
        assertEquals("岛窗口已不在屏幕上，清理后重挂", SystemIslandLog.windowGoneCleanup());
        assertEquals("开始挂载：类型=2038", SystemIslandLog.mountStart(2038));
    }

    @Test
    public void capsuleGeometry() {
        assertEquals("系统灵动岛已挂载：胶囊高 42px（孔高 34px + 上下各 4px），窗口 y=10px，类型=纯显示浮窗(不吃触摸)",
                SystemIslandLog.mounted(42, 34, 4, 10));
        assertEquals("摄像头开孔圆心 y=12px、孔高 34px → 胶囊高 42px，窗口 y=0px",
                SystemIslandLog.cameraCenter(12, 34, 42, 0));
        assertEquals("拿不到开孔圆心，胶囊顶格显示（y=0）", SystemIslandLog.noCameraCenter());
        assertEquals("按挖孔开缝：孔宽 90px → 缝宽 94px，瓣宽 桌面18/通话待命34/干活58px",
                SystemIslandLog.cutoutLobes(90, 94, 18, 34, 58));
        assertEquals("没有挖孔几何，灵动岛按整块胶囊显示", SystemIslandLog.noCutoutGeometry());
    }

    @Test
    public void windowTypeAndPersist() {
        assertEquals("窗口类型需切换（可点=true）→ 重挂：当前普通浮窗",
                SystemIslandLog.typeSwitch(true, false));
        assertEquals("窗口类型需切换（可点=false）→ 重挂：当前无障碍浮窗",
                SystemIslandLog.typeSwitch(false, true));
        assertEquals("切换可触摸失败: java.lang.RuntimeException: boom",
                SystemIslandLog.switchTouchFailed(boom()));
        assertEquals("进入通话常驻态失败: java.lang.RuntimeException: boom",
                SystemIslandLog.callStickyFailed(boom()));
        assertEquals("桌面常驻切换失败: java.lang.RuntimeException: boom",
                SystemIslandLog.desktopPersistFailed(boom()));
    }

    @Test
    public void operatorAndWatchdog() {
        assertEquals("已暂停屏幕操作员", SystemIslandLog.operatorPaused(2));
        assertEquals("现在没有屏幕操作员在跑", SystemIslandLog.operatorPaused(0));
        assertEquals("三连点：已暂停屏幕操作员", SystemIslandLog.tripleTap("已暂停屏幕操作员"));
        assertEquals("看门狗：岛不在屏幕上（island=null）→ 重挂",
                SystemIslandLog.watchdogMissing(false));
        assertEquals("看门狗：岛不在屏幕上（island=有）→ 重挂",
                SystemIslandLog.watchdogMissing(true));
        assertEquals("看门狗重挂失败: java.lang.RuntimeException: boom",
                SystemIslandLog.watchdogFailed(boom()));
    }

    @Test
    public void accessibilityAndRewarn() {
        assertEquals("无障碍服务未连接 → 桌面常驻岛只能显示、双击无效。"
                        + "请到 设置→手机感知→无障碍设置 打开本应用的无障碍服务。"
                        + "（ColorOS 会在 App 更新/重装后撤销该授权，需重新打开）",
                SystemIslandLog.accessibilityMissing());
        assertEquals("借无障碍就绪重挂/升级窗口（当前无障碍浮窗，期望可点=true）",
                SystemIslandLog.accessibilityReady(true, true));
        assertEquals("借无障碍就绪重挂/升级窗口（当前普通浮窗，期望可点=false）",
                SystemIslandLog.accessibilityReady(false, false));
        assertEquals("岛重挂失败: java.lang.RuntimeException: boom",
                SystemIslandLog.rewarnFailed(boom()));
        assertEquals("中缝对位失败: java.lang.RuntimeException: boom",
                SystemIslandLog.seamAlignFailed(boom()));
    }
}