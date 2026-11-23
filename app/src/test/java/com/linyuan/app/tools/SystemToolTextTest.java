package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SystemToolTextTest {

    @Test
    public void dispatchErrors() {
        assertEquals("未知系统工具", SystemToolText.unknownTool());
        assertEquals("系统工具失败", SystemToolText.toolFailed(null));
        assertEquals("boom", SystemToolText.toolFailed("boom"));
    }

    @Test
    public void clockAndBattery() {
        assertEquals("yyyy年M月d日 HH:mm:ss EEEE", SystemToolText.clockPattern());
        assertEquals("未知", SystemToolText.batteryUnknown());
    }

    @Test
    public void torchCopy() {
        assertEquals("手电筒需要相机权限，请先在设置里授予（设置→应用→lin渊→权限→相机）",
                SystemToolText.torchPermission());
        assertEquals("设备不支持手电筒", SystemToolText.torchUnsupported());
        assertEquals("手电筒已打开", SystemToolText.torchOn());
        assertEquals("手电筒已关闭", SystemToolText.torchOff());
        assertEquals("手电筒操作失败：no camera", SystemToolText.torchFailed("no camera"));
    }

    @Test
    public void appAndCallCopy() {
        assertEquals("app 不能为空", SystemToolText.appEmpty());
        assertEquals("查通讯录需要通讯录权限，请先在设置里授予", SystemToolText.contactsPermission());
        assertEquals("通讯录里没找到「小明」，可以直接给号码再试", SystemToolText.contactNotFound("小明"));
        assertEquals("需要 phone（号码）或 name（通讯录联系人）", SystemToolText.callTargetRequired());
        assertEquals("号码格式不对", SystemToolText.badNumber());
        assertEquals("已打开拨号，正在呼叫 13800138000", SystemToolText.dialing("13800138000"));
    }

    @Test
    public void networkLabels() {
        assertEquals("无网络", SystemToolText.networkNone());
        assertEquals("WiFi", SystemToolText.networkWifi());
        assertEquals("移动数据", SystemToolText.networkCellular());
        assertEquals("其他网络", SystemToolText.networkOther());
        assertEquals("（已连接，系统尚未完成连通性校验；可正常发起请求）",
                SystemToolText.networkUnvalidatedSuffix());
    }
}