package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SystemToolHandlerTest {

    @Test
    public void batteryPercentScales() {
        assertEquals(50, SystemToolHandler.batteryPercent(50, 100));
        assertEquals(66, SystemToolHandler.batteryPercent(2, 3));
    }

    @Test
    public void batteryPercentUnknownOnBadInput() {
        assertEquals(-1, SystemToolHandler.batteryPercent(-1, 100));
        assertEquals(-1, SystemToolHandler.batteryPercent(50, 0));
    }

    @Test
    public void networkLabelPrefersWifi() {
        assertEquals("WiFi", SystemToolHandler.networkLabel(true, true, false, true));
        assertEquals("移动数据", SystemToolHandler.networkLabel(false, true, false, true));
        assertEquals("其他网络", SystemToolHandler.networkLabel(false, false, true, true));
        assertEquals("无网络", SystemToolHandler.networkLabel(false, false, false, false));
    }

    @Test
    public void networkLabelNotesUnvalidated() {
        assertEquals("WiFi（已连接，系统尚未完成连通性校验；可正常发起请求）",
                SystemToolHandler.networkLabel(true, false, false, false));
        assertEquals("无网络", SystemToolHandler.networkLabel(false, false, false, false));
    }

    @Test
    public void sanitizePhoneKeepsDigitsAndPlus() {
        assertEquals("+8613800138000", SystemToolHandler.sanitizePhone("+86 138-0013-8000"));
        assertEquals("", SystemToolHandler.sanitizePhone("abc"));
        assertEquals("", SystemToolHandler.sanitizePhone(null));
    }
}