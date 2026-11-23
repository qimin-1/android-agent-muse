package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r591：锁住高德 SDK 的初始化日志与签名提示。 */
public class AmapTextTest {

    @Test
    public void privacyLogsNameEachComponent() {
        assertEquals("地图隐私合规失败: ", AmapText.privacyMapFailed());
        assertEquals("导航隐私合规失败: ", AmapText.privacyNaviFailed());
        assertEquals("定位隐私合规失败: ", AmapText.privacyLocationFailed());
        assertEquals("搜索隐私合规失败: ", AmapText.privacySearchFailed());
    }

    @Test
    public void keyLogsNameEachComponent() {
        assertEquals("地图 Key 设置失败: ", AmapText.keyMapFailed());
        assertEquals("导航 Key 设置失败: ", AmapText.keyNaviFailed());
        assertEquals("定位 Key 设置失败: ", AmapText.keyLocationFailed());
        assertEquals("搜索 Key 设置失败: ", AmapText.keySearchFailed());
    }

    @Test
    public void initDoneReportsKeyPresence() {
        assertEquals("高德 SDK 初始化完成（Key 已设置）", AmapText.initDone(true));
        assertEquals("高德 SDK 初始化完成（Key 空）", AmapText.initDone(false));
    }

    @Test
    public void signingHintsCarrySha1OnlyWhenPresent() {
        assertEquals("本机签名 SHA1 见设置页「内置地图」一栏（可点一下复制）",
                AmapText.signingHintNoKey());
        assertEquals("本机签名 SHA1 是 AA:BB:CC（设置页可点一下复制）",
                AmapText.signingHint("AA:BB:CC"));
        assertEquals("读签名失败: boom", AmapText.signatureReadFailed() + "boom");
        assertTrue(AmapText.signingHint("X").contains("X"));
    }
}