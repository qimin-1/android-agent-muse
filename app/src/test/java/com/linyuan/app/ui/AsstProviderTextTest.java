package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 「子智能体服务商」面板固定文案的精确值（r502 收口）。 */
public class AsstProviderTextTest {

    @Test
    public void titleAndFieldLabelsAreExact() {
        assertEquals("🏢 子智能体服务商", AsstProviderText.title());
        assertEquals("＋ 新建", AsstProviderText.add());
        assertEquals("模型", AsstProviderText.modelLabel());
        assertEquals("名字", AsstProviderText.nameLabel());
        assertEquals("接口地址", AsstProviderText.urlLabel());
        assertEquals("密钥", AsstProviderText.keyLabel());
        assertEquals("新建子智能体服务商", AsstProviderText.newTitle());
        assertEquals("编辑：本地中转", AsstProviderText.editTitle("本地中转"));
    }

    @Test
    public void cardCopyIsExact() {
        assertTrue(AsstProviderText.empty().startsWith("还没有。这里加的服务商只给子智能体用"));
        assertEquals("https://x.example　·　3 个模型", AsstProviderText.meta("https://x.example", 3));
        assertEquals("删除服务商", AsstProviderText.deleteTitle());
        assertEquals("「A」会从助手这里移除，不可恢复。", AsstProviderText.deleteMessage("A"));
        assertEquals("已删除", AsstProviderText.deleted());
    }

    @Test
    public void modelPoolCopyIsExact() {
        assertEquals("🔍 搜索模型名", AsstProviderText.searchHint());
        assertEquals("清空", AsstProviderText.clear());
        assertEquals("全选", AsstProviderText.selectAll());
        assertEquals("已选 2 / 共 5 个", AsstProviderText.selected(2, 5));
        assertTrue(AsstProviderText.noModels().startsWith("还没有模型 —— 点下面"));
        assertEquals("没有匹配的模型", AsstProviderText.noMatch());
        assertEquals("手动加一个模型名", AsstProviderText.manualHint());
        assertEquals("＋ 添加", AsstProviderText.addModel());
        assertEquals("先填模型名", AsstProviderText.modelNameFirst());
        assertEquals("列表里已经有了", AsstProviderText.modelListed());
        assertEquals("⬇ 一键获取模型", AsstProviderText.fetchModels());
        assertEquals("请先填接口地址", AsstProviderText.urlFirst());
        assertEquals("正在获取模型列表…", AsstProviderText.fetching());
        assertEquals("拿到 6 个模型，新来 2 个，勾上要用的", AsstProviderText.fetched(6, 2));
        assertEquals("拿到 6 个模型", AsstProviderText.fetched(6, 0));
        assertEquals("获取失败：超时", AsstProviderText.fetchFailed("超时"));
    }

    @Test
    public void testCopyIsExact() {
        assertEquals("🧪 测试全部模型", AsstProviderText.testAll());
        assertEquals("还没有模型可测", AsstProviderText.nothingToTest());
        assertEquals("开始测试 4 个模型…", AsstProviderText.testing(4));
        assertEquals("🧪 3 通 / 1 不通", AsstProviderText.testResultLabel(3, 1));
        assertEquals("测试完成：3 个可用，1 个不可用", AsstProviderText.testFinished(3, 1));
    }

    @Test
    public void editorToastsAreExact() {
        assertEquals("先给它起个名字", AsstProviderText.nameFirst());
        assertEquals("接口地址不能空", AsstProviderText.urlRequired());
        assertEquals("已经有一个叫「A」的了", AsstProviderText.duplicateName("A"));
        assertEquals("已保存：A", AsstProviderText.saved("A"));
    }
}