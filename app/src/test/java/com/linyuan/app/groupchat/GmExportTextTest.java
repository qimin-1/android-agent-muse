package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 「导出实施方案」流程固定文案的精确值（r519 收口）。 */
public class GmExportTextTest {

    @Test
    public void saveCopyIsExact() {
        assertEquals("正在生成「全部对话原文」文档…", GmExportText.generating("全部对话原文"));
        assertEquals("导出", GmExportText.exportFallback());
        assertEquals("保存失败（可到「设置 → 实施方案」里再试一次）", GmExportText.saveFailed());
        assertEquals("已保存到 手机存储/Download/a.txt（1234 字）",
                GmExportText.savedTo("a.txt", 1234));
    }

    @Test
    public void modelPickerCopyIsExact() {
        assertEquals("没有可用的 API Key：请到「服务商」添加，或在角色上填一个", GmExportText.noApiKey());
        assertEquals("默认模型", GmExportText.defaultModel());
        assertEquals("服务商里还没有模型，请先到「服务商」添加", GmExportText.noModelsInProviders());
        assertEquals("🤖 中转 / gpt-5", GmExportText.modelOptionName("中转 / gpt-5"));
        assertEquals("用这个模型对全部讨论做高质量提炼", GmExportText.modelOptionSub());
        assertEquals("选择提炼用的模型", GmExportText.pickerTitle());
        assertEquals("这个服务商没有可用的 API Key：请到「服务商」补上，或在任意角色上填一个同地址的 Key",
                GmExportText.providerKeyMissing());
    }

    @Test
    public void confirmDialogCopyIsExact() {
        assertEquals("导出实施方案", GmExportText.dialogTitle(false));
        assertEquals("重新导出实施方案", GmExportText.dialogTitle(true));
        assertEquals("\n\n⚠️ 本次讨论约 30 万 token，只选上下文足够大的模型。"
                        + "若失败提示「prompt is too long / 输入超长」，就是这个模型装不下，换上下文更大的模型。",
                GmExportText.sizeWarn(30));
        assertEquals("\n\n⚠️ 这是**重新导出**：提炼成功后会**替换掉原来那份方案**（旧的会被删除，无法恢复）。"
                + "想保留旧的请先取消，用「导出」另存一份新的。", GmExportText.replaceWarn());
        assertEquals("用「gpt-5」把本群全部讨论提炼成一份实施方案"
                        + "（保留需求、技术方案、界面与交互明细、风险、验收标准等核心内容，去掉寒暄与重复）。\n\n"
                        + "方案会保存到本群设置里，可随时查看、删除或重新导出。",
                GmExportText.tip("gpt-5", "", ""));
        assertEquals("文档末尾附上完整讨论原文（默认不附，只留提炼结果）", GmExportText.keepRawLabel());
        assertEquals("提炼思考档位", GmExportText.thinkLabel());
        assertEquals("开始提炼", GmExportText.startButton());
    }

    @Test
    public void runCopyIsExact() {
        assertEquals("群里还没有讨论内容", GmExportText.noDiscussion());
        assertEquals("群聊", GmExportText.roomFallback());
        assertEquals("「其他群」正在提炼，等它完成后再导出", GmExportText.busyMessage(null));
        assertEquals("「甲群」正在提炼，等它完成后再导出", GmExportText.busyMessage("甲群"));
        assertEquals("正在提炼（模型：gpt-5）…可在本群底部看到进度", GmExportText.running("gpt-5"));
        assertEquals("导出失败：boom", GmExportText.exportFailed("boom"));
        assertEquals("提炼失败：boom", GmExportText.refineFailed("boom"));
        assertEquals("提炼失败: boom", GmExportText.refineLog("boom"));
        assertEquals("技术文档师", GmExportText.docRoleName());
        assertEquals("成员", GmExportText.memberFallback());
        assertEquals("\n🔧 调用 web_search\n", GmExportText.toolCall("web_search"));
        assertEquals("✅ web_search 返回\n", GmExportText.toolReturn("web_search"));
    }

    @Test
    public void resultCopyIsExact() {
        assertEquals("甲群 实施方案", GmExportText.planTitle("甲群"));
        assertEquals("_实施方案_", GmExportText.planFileSuffix());
        assertEquals("已生成实施方案（gpt-5，约 9000 字），在「设置 → 实施方案」里查看/导出。",
                GmExportText.docCreated("gpt-5", 9000, null));
        assertEquals("已生成实施方案（gpt-5，约 9000 字），已保存到 手机存储/Download/a.txt",
                GmExportText.docCreated("gpt-5", 9000, "a.txt"));
    }

    @Test
    public void transcriptCopyIsExact() {
        assertEquals("还没有对话内容", GmExportText.noTranscript());
        assertEquals("甲群 全部对话", GmExportText.transcriptTitle("甲群"));
        assertEquals("全量对话原文", GmExportText.transcriptModel());
        assertEquals("甲群_全部对话", GmExportText.transcriptFileBase("甲群"));
        assertEquals("全部对话原文", GmExportText.transcriptFileName());
        assertEquals("# 甲群 · 全部对话记录\n\n", GmExportText.transcriptHeader("甲群"));
        assertEquals("**#7 小明** 〔11-23 10:00〕\n\n",
                GmExportText.transcriptLine(7, "小明", "11-23 10:00"));
    }

    @Test
    public void entryCopyIsExact() {
        assertEquals("导出哪种？", GmExportText.actionTitle());
        String[] opts = GmExportText.options();
        assertEquals(2, opts.length);
        assertEquals("🤖 大模型提炼实施方案（选模型把全部讨论提炼成一份方案）", opts[0]);
        assertEquals("💬 全部对话原文（所有发言存成文档文件，不调模型）", opts[1]);
    }
}