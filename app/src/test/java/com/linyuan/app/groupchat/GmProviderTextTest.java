package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/** 服务商管理页、选择弹窗与编辑弹窗固定文案的精确值（r513 收口）。 */
public class GmProviderTextTest {

    @Test
    public void managerCopyIsExact() {
        assertEquals("＋ 添加服务商", GmProviderText.addProvider());
        assertEquals("服务商 = 一个请求地址 + 一组模型名。保存后，创建/编辑角色时可直接「选服务商 → 选模型」，"
                + "不用手填地址和密钥。模型支持一键获取或单个添加。", GmProviderText.managerHint());
        assertEquals("还没有服务商。", GmProviderText.emptyList());
    }

    @Test
    public void providerCardCopyIsExact() {
        assertEquals("🏢 中转一号", GmProviderText.providerName("中转一号"));
        assertEquals("https://x/v1\n模型：a、b", GmProviderText.providerModels("https://x/v1", names("a", "b")));
        assertEquals("https://x/v1\n模型：", GmProviderText.providerModels("https://x/v1", names()));
        assertEquals("删除服务商？", GmProviderText.deleteTitle());
        assertEquals("🏢 中转一号\nhttps://x/v1\n\n用该服务商的角色会失去可选的模型来源，删除后需重新添加。",
                GmProviderText.deleteMessage("中转一号", "https://x/v1", true));
        assertEquals("🏢 中转一号\nhttps://x/v1\n\n删除后需重新添加。",
                GmProviderText.deleteMessage("中转一号", "https://x/v1", false));
    }

    @Test
    public void dialogCopyIsExact() {
        assertEquals("🏢 服务商（全局）", GmProviderText.dialogTitle());
        assertEquals("＋ 添加", GmProviderText.addShort());
        assertEquals("服务商 = 一个请求地址 + 一组模型。在这里添加好之后，角色、群聊、方案提炼等所有地方都能直接"
                + "「选服务商 → 选模型」。", GmProviderText.dialogHint());
        assertEquals("https://x/v1\n模型（0）：（暂无，点编辑一键获取）",
                GmProviderText.dialogModels("https://x/v1", names()));
        assertEquals("https://x/v1\n模型（2）：a、b",
                GmProviderText.dialogModels("https://x/v1", names("a", "b")));
        assertEquals("https://x/v1\n模型（8）：a、b、c、d、e、f…",
                GmProviderText.dialogModels("https://x/v1", names("a", "b", "c", "d", "e", "f", "g", "h")));
        assertEquals("https://x/v1\n模型（6）：a、b、c、d、e、f",
                GmProviderText.dialogModels("https://x/v1", names("a", "b", "c", "d", "e", "f")));
    }

    @Test
    public void editorFieldsAreExact() {
        assertEquals("添加服务商", GmProviderText.editorTitle(true));
        assertEquals("编辑服务商", GmProviderText.editorTitle(false));
        assertEquals("服务商名称", GmProviderText.nameLabel());
        assertEquals("如：websearch 中转 / 阿里百炼", GmProviderText.nameHint());
        assertEquals("请求地址", GmProviderText.baseLabel());
        assertEquals("OpenAI 兼容地址，如 https://xxx/v1", GmProviderText.baseHint());
        assertEquals("API Key", GmProviderText.keyLabel());
        assertEquals("该服务商的密钥", GmProviderText.keyHint());
        assertEquals("模型列表（可单个测试 / 一键测试全部）", GmProviderText.modelListLabel());
        assertEquals("（还没有模型）", GmProviderText.emptyModels());
        assertEquals("• deepseek-v4", GmProviderText.modelName("deepseek-v4"));
    }

    @Test
    public void modelRowCopyIsExact() {
        assertEquals("测试", GmProviderText.testButton());
        assertEquals("…", GmProviderText.testingPlaceholder());
        assertEquals("✕", GmProviderText.deleteModelIcon());
        assertEquals("删除模型？", GmProviderText.deleteModelTitle());
        assertEquals("• deepseek-v4\n\n只是从编辑列表里移除；点「保存」后才真正生效，点「取消」不影响原数据。",
                GmProviderText.deleteModelMessage("deepseek-v4"));
    }

    @Test
    public void batchCopyIsExact() {
        assertEquals("全选", GmProviderText.selectAll());
        assertEquals("取消全选", GmProviderText.selectNone());
        assertEquals("删除勾选", GmProviderText.deleteChecked());
        assertEquals("先勾选要删除的模型", GmProviderText.needChecked());
        assertEquals("删除勾选的 3 个模型？", GmProviderText.deleteCheckedTitle(3));
        assertEquals("共 3 个：a、b、c\n\n只是从编辑列表里移除；点「保存」后才真正生效，点「取消」不影响原数据。",
                GmProviderText.deleteCheckedMessage(3, names("a", "b", "c")));
    }

    @Test
    public void fetchAndTestCopyIsExact() {
        assertEquals("输入模型名，如 deepseek-v4-flash-0731", GmProviderText.modelInputHint());
        assertEquals("请输入模型名", GmProviderText.needModelName());
        assertEquals("已存在该模型", GmProviderText.modelExists());
        assertEquals("⬇ 一键获取模型（可勾选保存）", GmProviderText.fetchModels());
        assertEquals("请先填请求地址", GmProviderText.needBaseUrl());
        assertEquals("正在获取模型列表…", GmProviderText.fetchingModels());
        assertEquals("获取模型列表失败", GmProviderText.fetchFailedTitle());
        assertEquals("知道了", GmProviderText.gotIt());
        assertEquals("获取失败：连接超时", GmProviderText.fetchFailedToast("连接超时"));
        assertEquals("🧪 一键测试全部模型", GmProviderText.testAll());
        assertEquals("还没有模型", GmProviderText.noModels());
        assertEquals("开始测试 4 个模型…", GmProviderText.testingCount(4));
        assertEquals("测试完成", GmProviderText.testDone());
    }

    @Test
    public void saveCopyIsExact() {
        assertEquals("服务商已保存，3 位角色的地址/密钥已同步更新", GmProviderText.savedSynced(3));
        assertEquals("名称和请求地址必填", GmProviderText.needNameAndBase());
    }

    private static List<String> names(String... values) {
        return new ArrayList<String>(Arrays.asList(values));
    }
}