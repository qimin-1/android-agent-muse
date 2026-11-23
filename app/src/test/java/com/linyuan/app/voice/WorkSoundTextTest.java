package com.linyuan.app.voice;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class WorkSoundTextTest {

    @Test
    public void toneLabels() {
        assertEquals("叮（清脆）", WorkSoundText.toneDingLabel());
        assertEquals("叮咚（愉快）", WorkSoundText.toneDingDongLabel());
        assertEquals("三音上行（正式）", WorkSoundText.toneChime3Label());
        assertEquals("啵（极轻）", WorkSoundText.tonePopLabel());
        assertEquals("柔和（安静）", WorkSoundText.toneSoftLabel());
        assertEquals("完成（四音）", WorkSoundText.toneDoneLabel());
        assertEquals("提醒（两短一长）", WorkSoundText.toneAlertLabel());
        assertEquals("极简（最短）", WorkSoundText.toneMinimalLabel());
        assertEquals("★ 噔噔噔（参考 Reasonix）", WorkSoundText.toneRxSuccessLabel());
        assertEquals("★ 询问（参考 Reasonix）", WorkSoundText.toneRxAttentionLabel());
        assertEquals("★ 干活（轻点）", WorkSoundText.toneRxToolLabel());
        assertEquals("★ 思考（最轻）", WorkSoundText.toneRxThinkLabel());
    }

    @Test
    public void toneDescriptions() {
        assertEquals("单音 A5，最简洁", WorkSoundText.toneDingDesc());
        assertEquals("E5→C6 双音上行", WorkSoundText.toneDingDongDesc());
        assertEquals("C5-E5-G5，像系统提示", WorkSoundText.toneChime3Desc());
        assertEquals("0.28 秒，几乎不打扰", WorkSoundText.tonePopDesc());
        assertEquals("低沉温柔，适合夜间", WorkSoundText.toneSoftDesc());
        assertEquals("C-E-G-C 上行，明确做完", WorkSoundText.toneDoneDesc());
        assertEquals("有「请看这里」意味", WorkSoundText.toneAlertDesc());
        assertEquals("0.22 秒最轻一声", WorkSoundText.toneMinimalDesc());
        assertEquals("E6→G6→C7 三音上行，就是那种连续感", WorkSoundText.toneRxSuccessDesc());
        assertEquals("A6→E6 两音下行，需要你回应", WorkSoundText.toneRxAttentionDesc());
        assertEquals("C7 单音极短，工具调用用", WorkSoundText.toneRxToolDesc());
        assertEquals("E6 极短，思考用（频繁触发）", WorkSoundText.toneRxThinkDesc());
    }

    @Test
    public void eventNames() {
        assertEquals("工具调用", WorkSoundText.evTool());
        assertEquals("深度思考", WorkSoundText.evThink());
        assertEquals("生成回复", WorkSoundText.evReply());
        assertEquals("本轮完成", WorkSoundText.evDone());
        assertEquals("需要你回答", WorkSoundText.evAsk());
        assertEquals("异常告警", WorkSoundText.evAlert());
        assertEquals("事件", WorkSoundText.evUnknown());
    }

    @Test
    public void logs() {
        assertEquals("音效加载失败 sampleId=7 status=3", WorkSoundText.loadFailed(7, 3));
        assertEquals("音效资源缺失: tone_ding", WorkSoundText.resourceMissing("tone_ding"));
        assertEquals("预加载失败: boom", WorkSoundText.preloadFailed("boom"));
        assertEquals("跳过「深度思考」：该事件开关未开启", WorkSoundText.skipDisabled("深度思考"));
        assertEquals("跳过「生成回复」：本轮已响过（流式事件每轮一次）",
                WorkSoundText.skipAlreadyPlayed("生成回复"));
        assertEquals("跳过「工具调用」：距上次仅 120ms（<300ms 防重叠）",
                WorkSoundText.skipTooSoon("工具调用", 120L, 300));
        assertEquals("播放「本轮完成」音效=完成（四音）", WorkSoundText.playing("本轮完成", "完成（四音）"));
        assertEquals("播放失败(需要你回答): no stream", WorkSoundText.playFailed("需要你回答", "no stream"));
    }
}