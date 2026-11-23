package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r554：锁定管理员模型/思考档位弹窗的逐字文案。 */
public class GmAdminModelTextTest {

    @Test
    public void modelSectionAndFollowMain() {
        assertEquals("🤖 模型", GmAdminModelText.modelSection());
        assertEquals("跟随主对话：-", GmAdminModelText.followMainModel(null));
        assertEquals("跟随主对话：deepseek-v4", GmAdminModelText.followMainModel("deepseek-v4"));
        assertEquals("跟随主对话", GmAdminModelText.followMainModelShort());
        assertEquals("服务商：跟随主对话配置", GmAdminModelText.providerFollowMain());
        assertEquals("服务商：某某云\nhttps://api.example.com/v1",
                GmAdminModelText.providerDetail("某某云", "https://api.example.com/v1"));
        assertEquals("🏢 选择服务商 + 模型", GmAdminModelText.pickProviderButton());
    }

    @Test
    public void thinkLevels() {
        assertEquals("🧠 思考档位", GmAdminModelText.thinkSection());
        assertEquals("🧠 标准  ▾", GmAdminModelText.thinkExpanded("标准"));
        assertEquals("跟随主对话（当前 标准）", GmAdminModelText.thinkFollowMainDetail("标准"));
        assertEquals("管理员的思考档位", GmAdminModelText.thinkPickerTitle());
        String[] descs = GmAdminModelText.thinkDescriptions();
        assertEquals(6, descs.length);
        assertEquals("直接回答，最快", descs[0]);
        assertEquals("思考更深入（深度思考）", descs[3]);
        assertEquals("思考最深入，最慢", descs[5]);
    }

    @Test
    public void providerPicker() {
        assertEquals("还没有服务商，先到「设置 → 🏢 服务商（全局）」添加",
                GmAdminModelText.noProvidersToast());
        assertEquals("🏢 某某云", GmAdminModelText.providerItem("某某云"));
        assertEquals("https://api.example.com/v1 · 5 个模型",
                GmAdminModelText.providerSub("https://api.example.com/v1", 5));
        assertEquals("选择服务商", GmAdminModelText.providerPickerTitle());
        assertEquals("该服务商还没有模型，可到「服务商（全局）」一键获取，或先只定服务商",
                GmAdminModelText.noModelsToast());
        assertEquals("选择模型（某某云）", GmAdminModelText.modelPickerTitle("某某云"));
    }

    @Test
    public void savedToast() {
        assertEquals("已保存", GmAdminModelText.savedToast());
    }
}