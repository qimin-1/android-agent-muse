package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 「批量勾选」面板固定文案的精确值（r511 收口）。 */
public class GmBatchTextTest {

    @Test
    public void providerPickCopyIsExact() {
        assertEquals("还没有服务商，先到「设置 → 🏢 服务商（全局）」添加", GmBatchText.noProvidersGlobal());
        assertEquals("选择服务商（可多选）", GmBatchText.pickTitle());
        assertEquals("🏢 OpenAI", GmBatchText.providerName("OpenAI"));
        assertEquals("3 个模型  ·  https://x", GmBatchText.providerCardMeta(3, "https://x"));
        assertEquals("下一步：选模型", GmBatchText.nextButton());
        assertEquals("请至少勾选一个服务商", GmBatchText.pickAtLeastOne());
        assertEquals("、", GmBatchText.joinSep());
        assertEquals("选中的服务商（A、B）没有共同的模型，无法分摊。请换一组，或分批设置",
                GmBatchText.noCommonModel("A、B"));
        assertEquals("该服务商还没有模型，请到「服务商（全局）」一键获取", GmBatchText.providerNoModels());
    }

    @Test
    public void modelAssignCopyIsExact() {
        assertEquals("选一个共同模型（2 个服务商都有）", GmBatchText.commonModelTitle(2));
        assertEquals("统一使用哪个模型？（OpenAI）", GmBatchText.singleModelTitle("OpenAI"));
        assertEquals("已为 2 位角色选择「gpt-5」，将在 2 个服务商之间分摊，点「💾 保存模型改动」生效",
                GmBatchText.assignedToast(2, "gpt-5", 2));
        assertEquals("已为 2 位角色选择「gpt-5」，点「💾 保存模型改动」生效",
                GmBatchText.assignedToast(2, "gpt-5", 1));
        assertEquals("还没有成员", GmBatchText.noMembers());
    }

    @Test
    public void panelHeaderAndToolsAreExact() {
        assertEquals("☑ 批量参与讨论 / 选模型", GmBatchText.header());
        assertEquals("全部", GmBatchText.selectAll());
        assertEquals("选已参与", GmBatchText.selectActive());
        assertEquals("选未参与", GmBatchText.selectInactive());
        assertEquals("💾 保存模型改动", GmBatchText.saveModelsButton());
        assertEquals("✅ 勾选的设为参与讨论", GmBatchText.setActiveButton());
        assertEquals("⏸ 勾选的设为暂停讨论", GmBatchText.setInactiveButton());
        assertEquals("🔁 给勾选的角色统一设置模型（可选多个服务商分摊）", GmBatchText.batchModelButton());
        assertEquals("🧠 给勾选的角色统一设置思考档位", GmBatchText.batchThinkButton());
    }

    @Test
    public void memberCardCopyIsExact() {
        assertEquals("🧑 小明　✅参与讨论中", GmBatchText.memberName("🧑", "小明", true));
        assertEquals("🧑 小明　⏸待命", GmBatchText.memberName("🧑", "小明", false));
        assertEquals("当前：未设置", GmBatchText.currentModel(null, false));
        assertEquals("当前：未设置", GmBatchText.currentModel("", false));
        assertEquals("当前：gpt-5　（已改，未保存）", GmBatchText.currentModel("gpt-5", true));
        assertEquals("🏢 服务商 ▾", GmBatchText.providerButton());
        assertEquals("🤖 模型 ▾", GmBatchText.modelButton());
    }

    @Test
    public void perMemberPickCopyIsExact() {
        assertEquals("还没有服务商，先去「🏢 服务商」添加", GmBatchText.noProvidersLocal());
        assertEquals("https://x · 2 个模型", GmBatchText.providerPickerSub("https://x", 2));
        assertEquals("给「小明」选服务商", GmBatchText.pickProviderFor("小明"));
        assertEquals("已选服务商「OpenAI」，接着点「🤖 模型」选具体模型", GmBatchText.providerChosenToast("OpenAI"));
        assertEquals("请先选服务商", GmBatchText.pickProviderFirst());
        assertEquals("该服务商没保存模型，先去服务商页添加", GmBatchText.providerNoSavedModels());
        assertEquals("给「小明」选模型（OpenAI）", GmBatchText.pickModelFor("小明", "OpenAI"));
    }

    @Test
    public void batchActionsCopyIsExact() {
        assertEquals("请先勾选角色", GmBatchText.selectFirst());
        assertEquals("已把 2 位角色设为「思考：高」", GmBatchText.thinkSetToast(2, "高"));
        assertEquals("已把 2 位角色设为参与讨论", GmBatchText.activeSetToast(2));
        assertEquals("已把 2 位角色设为暂停讨论", GmBatchText.inactiveSetToast(2));
        assertEquals("还没有改过任何模型", GmBatchText.nothingChanged());
        assertEquals("已保存 3 个角色的模型设置", GmBatchText.modelsSavedToast(3));
        assertEquals("已勾选 3 位", GmBatchText.hint(3, 0));
        assertEquals("已勾选 3 位　·　模型改动待保存 2 位", GmBatchText.hint(3, 2));
    }
}