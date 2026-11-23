package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** tap_script 工具固定文案的精确值（r505 收口）。 */
public class TapScriptTextTest {

    @Test
    public void describeAndRecordCopyIsExact() {
        assertEquals("未知 action：run", TapScriptText.unknownAction("run"));
        assertEquals("还没有录过任何点位", TapScriptText.noPointsYet());
        assertEquals("找不到 id=7 的点位", TapScriptText.pointNotFound(7));
        assertEquals("已更新点位 7：名字=登录 ",
                TapScriptText.updated(7, "登录", ""));
        assertEquals("已更新点位 7：说明=点一下登录按钮",
                TapScriptText.updated(7, "", "点一下登录按钮"));
        assertEquals("x/y 要在 0-100 之间", TapScriptText.coordsOutOfRange());
        assertEquals("点位", TapScriptText.defaultPointLabel());
        assertEquals("保存点位失败", TapScriptText.savePointFailed());
        assertEquals("已记下点位 7（12%,34%，com.demo）",
                TapScriptText.pointRecorded(7, 12.4, 34.0, "com.demo"));
    }

    @Test
    public void listAndRunCopyIsExact() {
        assertTrue(TapScriptText.noPointsGlobal().startsWith("还没有录过任何点击点位"));
        assertTrue(TapScriptText.noPointsInApp("com.demo").startsWith("这个应用（com.demo）下还没有录过点位。"));
        assertTrue(TapScriptText.listNote().contains("x/y 是屏幕百分比坐标。"));
        assertTrue(TapScriptText.accessibilityOff().startsWith("无障碍服务当前没开启"));
        assertEquals("没有叫「登录」的流程", TapScriptText.flowNotFound("登录"));
        assertEquals("第 2 步（提交）点击失败，已停住。当前界面可能不是录制时那个页面，先用 read_screen 看一下再决定。",
                TapScriptText.stepFailed(2, "提交"));
        assertEquals("已按顺序点完 3 步。每步之间停了约 0.9 秒等页面响应；"
                + "点完用 read_screen 或 take_screenshot 确认结果。", TapScriptText.flowNote(3));
        assertEquals("要给 id 或 flow", TapScriptText.needIdOrFlow());
        assertEquals("点击失败（无障碍服务可能没开）", TapScriptText.tapFailed());
        assertEquals("已点击「登录」（12%,34%）。要我确认结果的话，用 read_screen 看当前屏幕。",
                TapScriptText.clickedPoint("登录", 12.4, 34.0));
    }

    @Test
    public void deleteConfirmCopyIsExact() {
        assertTrue(TapScriptText.recordingDeleteBlocked().startsWith("现在正在录制中"));
        assertEquals("删除已保存的点击点位？", TapScriptText.deleteConfirmTitle());
        assertTrue(TapScriptText.deleteNotConfirmed().contains("**一个点位都没删**"));
        assertEquals("用户点了确认，已删除 3 个点位。", TapScriptText.deletedByUser(3));
        assertEquals("要给 id、ids 或 flow", TapScriptText.needIdIdsOrFlow());
        assertEquals("这些点位都不存在了（可能之前已经删过）", TapScriptText.pointsGone());
    }

    @Test
    public void previewCopyIsExact() {
        assertEquals("将删除3 个点位：\n", TapScriptText.previewHead("", 3));
        assertEquals("将删除整条流程的 2 个点位：\n", TapScriptText.previewHead("登录", 2));
        assertEquals("· 提交", TapScriptText.previewItemLine("提交", 9));
        assertEquals("· 点位 9", TapScriptText.previewItemLine("", 9));
        assertEquals("（米聊）", TapScriptText.previewAppSuffix("米聊"));
        assertEquals("… 等共 12 个\n", TapScriptText.previewMore(12));
        assertEquals("\n删除后无法恢复。", TapScriptText.deleteIrreversible());
        assertEquals("用户确认后删除 3 个点位", TapScriptText.deleteLog(3, ""));
        assertEquals("用户确认后删除 3 个点位（流程 登录）", TapScriptText.deleteLog(3, "登录"));
    }
}