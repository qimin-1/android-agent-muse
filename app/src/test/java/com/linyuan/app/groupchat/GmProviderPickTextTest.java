package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 服务商/模型选择器文案的行为测试。 */
public class GmProviderPickTextTest {

    @Test
    public void noProvidersIsExact() {
        assertEquals("还没有服务商，先去「\ud83c\udfe2 服务商」添加",
                GmProviderPickText.noProviders());
    }

    @Test
    public void pickerTitleIsExact() {
        assertEquals("切换服务商", GmProviderPickText.pickerTitle());
    }

    @Test
    public void providerSubtitleKeepsAsciiSeparator() {
        assertEquals("https://a.example · 3 个模型",
                GmProviderPickText.providerSubtitle("https://a.example", 3));
    }

    @Test
    public void providerSubtitleKeepsNullAsText() {
        assertEquals("null · 0 个模型",
                GmProviderPickText.providerSubtitle(null, 0));
    }

    @Test
    public void providerSubtitleKeepsEmptyPrefix() {
        assertEquals(" · 2 个模型",
                GmProviderPickText.providerSubtitle("", 2));
    }

    @Test
    public void noModelsIsExact() {
        assertEquals("该服务商还没保存模型，可手动填写",
                GmProviderPickText.noModels());
    }

    @Test
    public void modelPickerTitleKeepsProviderName() {
        assertEquals("选择模型（甲）",
                GmProviderPickText.modelPickerTitle("甲"));
    }

    @Test
    public void modelPickerTitleKeepsNullAsText() {
        assertEquals("选择模型（null）",
                GmProviderPickText.modelPickerTitle(null));
    }
}