package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 通知与提示音固定文案的精确值（r520 收口）。 */
public class ChatNotifyTextTest {

    @Test
    public void ringtoneCopyIsExact() {
        assertEquals("跟随系统默认", ChatNotifyText.ringtoneSystem());
        assertEquals("已选铃声", ChatNotifyText.ringtoneChosen());
        assertEquals("已选铃声", ChatNotifyText.ringtoneName(null));
        assertEquals("已选铃声", ChatNotifyText.ringtoneName(""));
        assertEquals("自定义铃声", ChatNotifyText.ringtoneName("自定义铃声"));
    }

    @Test
    public void doneCopyIsExact() {
        assertEquals("群聊", ChatNotifyText.roomFallback());
        assertEquals("讨论已结束", ChatNotifyText.doneSummaryFallback());
        assertEquals("群聊讨论已完成", ChatNotifyText.groupDoneChannel());
        assertEquals("💬 甲群 · 讨论结束", ChatNotifyText.groupDoneTitle("甲群"));
        assertEquals("AI 回复", ChatNotifyText.chatChannel());
        assertEquals("🤖 lin渊", ChatNotifyText.chatTitle());
    }

    @Test
    public void toneTableIsExact() {
        String[][] tones = ChatNotifyText.tones();
        assertEquals(8, tones.length);
        assertEquals("叮（默认·清脆）", tones[0][0]);
        assertEquals("tone_ding", tones[0][1]);
        assertEquals("单音，最简洁", tones[0][2]);
        assertEquals("完成（四音上行）", tones[5][0]);
        assertEquals("tone_done", tones[5][1]);
        assertEquals("明确的\"事情做完了\"", tones[5][2]);
        assertEquals("提醒（两短一长）", tones[6][0]);
        assertEquals("有\"请看这里\"的意味", tones[6][2]);
        assertEquals("极简（最低调）", tones[7][0]);
        assertEquals("tone_minimal", tones[7][1]);
        assertEquals("最轻的一声", tones[7][2]);
    }

    @Test
    public void toneLogsAreExact() {
        assertEquals("自带音效资源缺失，跳过提示音", ChatNotifyText.toneResMissingLog());
        assertEquals("群聊", ChatNotifyText.groupLabel(true));
        assertEquals("单聊", ChatNotifyText.groupLabel(false));
        assertEquals("应用内提示音已播放（群聊，音效=叮（默认·清脆））",
                ChatNotifyText.tonePlayedLog(ChatNotifyText.groupLabel(true), "叮（默认·清脆）"));
        assertEquals("应用内提示音播放失败: boom", ChatNotifyText.tonePlayFailedLog("boom"));
        assertEquals("试听失败: boom", ChatNotifyText.previewFailedLog("boom"));
    }

    @Test
    public void failureCopyIsExact() {
        assertEquals("某个角色", ChatNotifyText.roleFallback());
        assertEquals("请求失败", ChatNotifyText.reasonFallback());
        assertEquals("小明 请求失败，讨论已暂停。\n连接超时"
                        + "\n\n回到群聊，卡片右下角点「🔄 重试」接着跑（会从它断掉的位置继续）。",
                ChatNotifyText.failureText("小明", "连接超时"));
        assertEquals("群聊请求失败", ChatNotifyText.failureChannelName());
        assertEquals("群聊里某个角色的模型请求失败（讨论被暂停）时提醒", ChatNotifyText.failureChannelDesc());
        assertEquals("⚠️ 甲群 · 小明 请求失败", ChatNotifyText.failureTitle("甲群", "小明"));
        assertEquals("讨论已暂停，点底部「▶ 继续」接着跑", ChatNotifyText.failureContent());
        assertEquals("失败通知发送失败: boom", ChatNotifyText.failureLog("boom"));
    }

    @Test
    public void channelAndNotifyCopyIsExact() {
        assertEquals("群聊讨论结束提醒", ChatNotifyText.channelDesc(true));
        assertEquals("单聊回复提醒", ChatNotifyText.channelDesc(false));
        assertEquals("通知失败: boom", ChatNotifyText.notifyLog("boom"));
    }
}