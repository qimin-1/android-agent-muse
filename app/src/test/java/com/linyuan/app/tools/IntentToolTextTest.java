package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r590：锁定地图与短信工具的回执。 */
public class IntentToolTextTest {

    @Test
    public void mapTexts() {
        assertEquals("target 不能为空", IntentToolText.targetRequired());
        assertEquals("已打开系统地图 App，目的地：公司（路线和开始导航请在那边确认）",
                IntentToolText.mapOpened("公司"));
        assertEquals("没有可用的地图应用：no activity", IntentToolText.noMapApp("no activity"));
    }

    @Test
    public void smsTexts() {
        assertEquals("to 和 text 都要给", IntentToolText.toAndTextRequired());
        assertEquals("联系人里没找到「小明」，请直接给号码", IntentToolText.contactMissing("小明"));
        assertEquals("短信已发出：13800 ← 到家了", IntentToolText.smsSent("13800", "到家了"));
        assertEquals("发送失败：no service", IntentToolText.sendFailed("no service"));
    }

    @Test
    public void permissionFallback() {
        assertEquals("没有直接发短信的权限，已打开短信界面并填好收件人和内容，请点发送。",
                IntentToolText.noSmsPermission());
        assertEquals("打不开短信界面：no activity", IntentToolText.smsOpenFailed("no activity"));
    }
}