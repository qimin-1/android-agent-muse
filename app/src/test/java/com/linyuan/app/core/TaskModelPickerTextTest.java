package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r424：任务模型/服务商选择文案的行为用例。 */
public class TaskModelPickerTextTest {

    @Test
    public void notConfiguredTitleIsExact() {
        assertEquals("还没有配置服务商", TaskModelPickerText.notConfiguredTitle());
    }

    @Test
    public void notConfiguredBodyKeepsTwoParagraphs() {
        assertEquals("去「设置 → 群聊 → 服务商管理」里加一个服务商（地址 + 密钥 + 模型列表），"
                + "回来就能给每个任务单独选模型了。\n\n"
                + "现在这个任务会继续使用全局的模型设置。",
                TaskModelPickerText.notConfiguredBody());
    }

    @Test
    public void acknowledgeButtonIsExact() {
        assertEquals("知道了", TaskModelPickerText.acknowledgeButton());
    }

    @Test
    public void providerPickerTitleIsExact() {
        assertEquals("选择服务商", TaskModelPickerText.providerPickerTitle());
    }

    @Test
    public void followGlobalIsExact() {
        assertEquals("跟随全局设置", TaskModelPickerText.followGlobal());
    }

    @Test
    public void followGlobalSubtitleIsExact() {
        assertEquals("用设置页里那个全局模型（默认）",
                TaskModelPickerText.followGlobalSubtitle());
    }

    @Test
    public void modelPickerTitleWrapsProviderName() {
        assertEquals("选择模型（Alice）", TaskModelPickerText.modelPickerTitle("Alice"));
    }

    @Test
    public void modelPickerTitleKeepsNullAsLiteral() {
        assertEquals("选择模型（null）", TaskModelPickerText.modelPickerTitle(null));
    }

    @Test
    public void filledCarriesModelName() {
        assertEquals("已填入：gpt-x", TaskModelPickerText.filled("gpt-x"));
    }

    @Test
    public void noProviderTitleIsExact() {
        assertEquals("还没有服务商", TaskModelPickerText.noProviderTitle());
    }

    @Test
    public void noProviderBodyKeepsLineBreaks() {
        assertEquals("服务商 = 请求地址 + 一组模型。\n先到「设置 → 🏢 服务商（全局）」里添加，"
                + "之后所有需要填模型的地方都能直接选。\n\n现在去添加吗？",
                TaskModelPickerText.noProviderBody());
    }

    @Test
    public void addProviderButtonIsExact() {
        assertEquals("去添加", TaskModelPickerText.addProviderButton());
    }

    @Test
    public void missingModelsHintIsExact() {
        assertEquals("该服务商还没有模型，请到「服务商（全局）」里一键获取",
                TaskModelPickerText.missingModelsHint());
    }

    @Test
    public void providerModelPickerBodyIsExact() {
        assertEquals("去「设置 → 🏢 服务商」里加一个服务商（地址 + 密钥 + 模型列表），"
                + "回来就能给这个助手选模型了。", TaskModelPickerText.providerModelPickerBody());
    }

    @Test
    public void providerMissingModelsIsExact() {
        assertEquals("这个服务商还没填模型列表，先去「设置 → 🏢 服务商」补上",
                TaskModelPickerText.providerMissingModels());
    }

    @Test
    public void subagentNotConfiguredTitleIsExact() {
        assertEquals("还没有子智能体服务商", TaskModelPickerText.subagentNotConfiguredTitle());
    }

    @Test
    public void subagentNotConfiguredBodyIsExact() {
        assertEquals("子智能体只能用「主动式助手 → 设置 → 🏢 子智能体服务商」里的服务商，"
                + "跟设置里的全局那套是分开的。先去那里加一个（地址 + 密钥 + 模型列表）。",
                TaskModelPickerText.subagentNotConfiguredBody());
    }

    @Test
    public void subagentProviderPickerTitleIsExact() {
        assertEquals("选择服务商（子智能体专用）",
                TaskModelPickerText.subagentProviderPickerTitle());
    }

    @Test
    public void subagentMissingModelsIsExact() {
        assertEquals("这个服务商还没填模型列表，先去「子智能体服务商」补上",
                TaskModelPickerText.subagentMissingModels());
    }

    @Test
    public void goAddProviderButtonIsExact() {
        assertEquals("去添加服务商", TaskModelPickerText.goAddProviderButton());
    }
}