package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r555：锁定电脑端三个选择器的逐字文案与两套失败兜底。 */
public class DshPickerTextTest {

    @Test
    public void modelFailuresKeepFallback() {
        assertEquals("读取模型失败：电脑端没有响应", DshPickerText.modelsFailed(null));
        assertEquals("读取模型失败：连接断开", DshPickerText.modelsFailed("连接断开"));
        assertEquals("读取专家角色失败：电脑端没有响应", DshPickerText.presetsFailed(null));
        assertEquals("读取专家角色失败：超时", DshPickerText.presetsFailed("超时"));
    }

    @Test
    public void switchFailuresTreatEmptyAsNoResponse() {
        assertEquals("切换失败：电脑端没有响应", DshPickerText.switchFailed(null));
        assertEquals("切换失败：电脑端没有响应", DshPickerText.switchFailed(""));
        assertEquals("切换失败：拒绝", DshPickerText.switchFailed("拒绝"));
        assertEquals("设置失败：电脑端没有响应", DshPickerText.presetSetFailed(null));
        assertEquals("设置失败：电脑端没有响应", DshPickerText.presetSetFailed(""));
        assertEquals("设置失败：拒绝", DshPickerText.presetSetFailed("拒绝"));
    }

    @Test
    public void modelPickerLabels() {
        assertEquals("选择电脑模型", DshPickerText.modelPickerTitle());
        assertEquals("点击模型即可切换；带思考档位的会再选强度。", DshPickerText.modelPickerHint());
        assertEquals("claude（anthropic）", DshPickerText.groupHeader("claude", "anthropic"));
        assertEquals(" · 思考 ", DshPickerText.thinkingMarker());
    }

    @Test
    public void effortLabels() {
        assertEquals("思考强度", DshPickerText.effortPickerTitle());
        assertEquals("claude-opus 支持这些档位；不选则用模型默认。",
                DshPickerText.effortPickerHint("claude-opus"));
        assertEquals("用模型默认", DshPickerText.defaultEffortLabel(""));
        assertEquals("用模型默认（high）", DshPickerText.defaultEffortLabel("high"));
        assertEquals("正在切换电脑模型…", DshPickerText.switchingToast());
        assertEquals("已切到 deepseek / deepseek-v4", DshPickerText.switchedToast("deepseek / deepseek-v4", ""));
        assertEquals("已切到 deepseek / deepseek-v4 · high",
                DshPickerText.switchedToast("deepseek / deepseek-v4", "high"));
    }

    @Test
    public void presetLabels() {
        assertEquals("专家角色", DshPickerText.presetPickerTitle());
        assertEquals("选中的角色只对之后新建的电脑会话生效；已经绑定的会话保持原角色。",
                DshPickerText.presetPickerHint());
        assertEquals("跟随默认", DshPickerText.followDefault());
        assertEquals("不指定，使用电脑端的默认专家角色", DshPickerText.followDefaultSub());
        assertEquals("已改为跟随电脑默认角色", DshPickerText.followDefaultToast());
        assertEquals(" · 默认", DshPickerText.presetDefaultMarker());
        assertEquals("新电脑会话将使用角色：reviewer", DshPickerText.presetAppliedToast("", "reviewer"));
        assertEquals("新电脑会话将使用角色：评审员", DshPickerText.presetAppliedToast("评审员", "reviewer"));
    }
}