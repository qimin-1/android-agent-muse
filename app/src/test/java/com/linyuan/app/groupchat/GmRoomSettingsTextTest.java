package com.linyuan.app.groupchat;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 房间「参数」页固定文案的精确值（r516 收口）。 */
public class GmRoomSettingsTextTest {

    @Test
    public void numberFieldsCopyIsExact() {
        assertEquals("总上下文上限（token）", GmRoomSettingsText.contextLabel());
        assertEquals("整个群聊可容纳的上下文总量，默认 100 万", GmRoomSettingsText.contextNote());
        assertEquals("单次输出上限（token）", GmRoomSettingsText.outputLabel());
        assertEquals("每个角色单次发言的最大长度，默认 11 万", GmRoomSettingsText.outputNote());
        assertEquals("全群消息上限（条）", GmRoomSettingsText.totalMsgsLabel());
        assertEquals("0 = 不限", GmRoomSettingsText.totalMsgsHint());
        assertEquals("0 = 不限；达到后自动结束讨论", GmRoomSettingsText.totalMsgsNote());
    }

    @Test
    public void intervalCopyIsExact() {
        assertEquals("发言间隔 – 最短（秒）", GmRoomSettingsText.intervalLabel());
        assertEquals("两次发言之间的最短等待。所有角色在「最短~最长」之间随机取值，不再整齐地同时请求上游（更能避开并发限流）",
                GmRoomSettingsText.intervalNote());
        assertEquals("发言间隔 – 最长（秒）", GmRoomSettingsText.intervalMaxLabel());
        assertEquals("留 0 或填得比最短小 = 不随机，按最短值固定。例：最短 30、最长 60 → 30~60 秒随机触发",
                GmRoomSettingsText.intervalMaxNote());
        assertEquals("不用间隔", GmRoomSettingsText.noInterval());
        assertEquals("打开后跳过等待，讨论节奏最快；适合不担心上游并发限流时使用",
                GmRoomSettingsText.noIntervalNote());
    }

    @Test
    public void languageModesAreExact() {
        assertArrayEquals(new String[]{"全中文",
                "英文思考 + 英文讨论 + 中文提问（默认）",
                "英文思考 + 中文回复",
                "全英文"}, GmRoomSettingsText.langNames());
        assertEquals("语言模式", GmRoomSettingsText.langLabel());
        assertEquals("当前：全中文", GmRoomSettingsText.langCurrent("全中文"));
        assertEquals("已选「全英文」，点「保存设置」生效", GmRoomSettingsText.langPicked("全英文"));
    }

    @Test
    public void rulesAndSaveCopyIsExact() {
        assertEquals("全群共享规则（讨论纪律，注入每个角色）", GmRoomSettingsText.globalPromptLabel());
        assertEquals("恢复默认规则", GmRoomSettingsText.resetRules());
        assertEquals("保存设置", GmRoomSettingsText.save());
        assertEquals("已保存", GmRoomSettingsText.saved());
        assertEquals("房间设置已保存 room=42 interval=30", GmRoomSettingsText.logSaved(42L, 30));
        assertEquals("群聊 · 房间设置", GmRoomSettingsText.screenName());
    }

    @Test
    public void validatorsCopyIsExact() {
        assertEquals("「总上下文上限」不能小于 2000（当前填的是 100），请改后重试",
                GmRoomSettingsText.minValue("总上下文上限", 2000, 100));
        assertEquals("「发言间隔（最短）」填的不是数字（abc），请改后重试",
                GmRoomSettingsText.notNumber("发言间隔（最短）", "abc"));
        assertEquals("「发言间隔（最短）」填的不是数字（空），请改后重试",
                GmRoomSettingsText.notNumber("发言间隔（最短）", ""));
        assertEquals("「全群消息上限」不能填负数（0 = 不限），请改后重试",
                GmRoomSettingsText.negative("全群消息上限"));
        assertEquals("「发言间隔最长」要大于最短（30 秒）；想固定间隔就把它填 0",
                GmRoomSettingsText.intervalOrder(30));
    }

    @Test
    public void fieldNamesAndRolesAreExact() {
        assertEquals("总上下文上限", GmRoomSettingsText.fieldContext());
        assertEquals("全群消息上限", GmRoomSettingsText.fieldTotalMsgs());
        assertEquals("发言间隔（最短）", GmRoomSettingsText.fieldIntervalMin());
        assertEquals("发言间隔（最长）", GmRoomSettingsText.fieldIntervalMax());
        assertEquals("单次输出上限", GmRoomSettingsText.fieldOutput());
        assertEquals("技术文档师", GmRoomSettingsText.roleDocWriter());
        assertEquals("资质代办参谋", GmRoomSettingsText.roleCompliance());
        assertEquals("合规审计员", GmRoomSettingsText.roleAuditor());
    }
}