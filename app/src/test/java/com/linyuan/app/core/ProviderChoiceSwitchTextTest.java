package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 服务商/模型切换反馈文案的行为测试。 */
public class ProviderChoiceSwitchTextTest {

    @Test
    public void switchedModelKeepsName() {
        assertEquals("已切换到：gpt-x", ProviderChoiceText.switchedModel("gpt-x"));
    }

    @Test
    public void switchedModelKeepsNullAsText() {
        assertEquals("已切换到：null", ProviderChoiceText.switchedModel(null));
    }

    @Test
    public void emptyProvidersIsExact() {
        assertEquals("还没有服务商。服务商 = 请求地址 + 一组模型，先在「设置 → 🏢 服务商（全局）」里添加。",
                ProviderChoiceText.emptyProviders());
    }

    @Test
    public void providerRowMarksCurrent() {
        assertEquals("🏢 甲服务商（当前）", ProviderChoiceText.providerRow("甲服务商", true));
    }

    @Test
    public void providerRowLeavesOthersUnmarked() {
        assertEquals("🏢 甲服务商", ProviderChoiceText.providerRow("甲服务商", false));
    }

    @Test
    public void appliedEmptyExplainsMissingModels() {
        assertEquals("已切到服务商：甲（它的模型列表是空的，去「服务商（全局）」里补上）",
                ProviderChoiceText.appliedEmpty("甲"));
    }

    @Test
    public void appliedWithModelUsesMiddleDot() {
        assertEquals("已切到服务商：甲 · m1", ProviderChoiceText.appliedWithModel("甲", "m1"));
    }

    @Test
    public void appliedWithModelKeepsNullAsText() {
        assertEquals("已切到服务商：甲 · null", ProviderChoiceText.appliedWithModel("甲", null));
    }

    @Test
    public void thinkAppliedWrapsLevelName() {
        assertEquals("思考：高（已生效）", ProviderChoiceText.thinkApplied("高"));
    }
}