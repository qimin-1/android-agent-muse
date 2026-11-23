package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 基础信息、用户信息库与引用三个弹窗固定文案的精确值（r517 收口）。 */
public class GmQaTextTest {

    @Test
    public void basicManagerCopyIsExact() {
        assertEquals("📌 基础信息", GmQaText.title());
        assertEquals("还没有基础信息。", GmQaText.emptyBasic());
        assertEquals("＋ 添加", GmQaText.addButton());
        assertEquals("📚 用户信息库", GmQaText.qaButton(0));
        assertEquals("📚 用户信息库（3）", GmQaText.qaButton(3));
        assertEquals("删除这条基础信息？", GmQaText.deleteBasicTitle());
        assertEquals("预览内容\n\n删除后无法恢复（角色们下一轮起就看不到它了）。",
                GmQaText.deleteBasicMessage("预览内容"));
    }

    @Test
    public void basicEditorCopyIsExact() {
        assertEquals("保存修改", GmQaText.saveEdits());
        assertEquals("添加基础信息", GmQaText.editorTitle(true));
        assertEquals("编辑基础信息", GmQaText.editorTitle(false));
        assertEquals("例如：我有域名也备案了，营业执照也有，服务器也有；"
                + "主要想卖实物和虚拟两种商品，电脑端也想能管理…", GmQaText.inputHint());
        assertEquals("还没写内容", GmQaText.needContent());
        assertEquals("已添加", GmQaText.added());
        assertEquals("已保存", GmQaText.saved());
        assertEquals("…", GmQaText.ellipsis());
    }

    @Test
    public void qaArchiveCopyIsExact() {
        assertEquals("📚 用户信息库", GmQaText.qaTitle());
        assertEquals("还没有记录。", GmQaText.qaEmpty());
        assertEquals("共 2 个群的 5 组问答（已答 3 组）。", GmQaText.qaSummary(2, 5, 3));
        assertEquals("💬 甲群", GmQaText.roomHead("甲群"));
        assertEquals("群聊 #7", GmQaText.roomFallback(7L));
        assertEquals("成员", GmQaText.askerFallback());
        assertEquals("（空）", GmQaText.emptyMark());
    }

    @Test
    public void qaPairCopyIsExact() {
        assertEquals("👤 小明 问：怎么部署？", GmQaText.pairQuestion(" 小明 ", " 怎么部署？ "));
        assertEquals("👤 成员 问：", GmQaText.pairQuestion(null, null));
        assertEquals("👤 成员 问：Q", GmQaText.pairQuestion("   ", "Q"));
        assertEquals("✅ 我的回答：用 Docker", GmQaText.answerMine(" 用 Docker "));
        assertEquals("✅ 我的回答：", GmQaText.answerMine(null));
        assertEquals("⚪ 我当时跳过了这题（没有回答）", GmQaText.answerSkipped());
    }

    @Test
    public void citationHeaderCopyIsExact() {
        assertEquals("📎 引用", GmQaText.citationTitle());
        assertEquals("这个群还没有引用过旧问答。", GmQaText.citationEmpty());
        assertEquals("这个群有 2 组旧问答被角色抓进了上下文（共 3 套需求、累计 4 次引用）。",
                GmQaText.citationSummary(2, 3, 4));
        assertEquals("📌 需求：「甲项目」", GmQaText.demandHead("甲项目"));
        assertEquals("旧需求 #9", GmQaText.demandFallback(9L));
        assertEquals("某角色", GmQaText.roleFallback());
        assertEquals("💡 这些是用户在过去某个时间点的回答，只能作为参考，不是当前事实——"
                + "情况会变，是否仍然成立由角色自己判断。", GmQaText.citationNote());
    }

    @Test
    public void citationPairCopyIsExact() {
        assertEquals("👤 小明 提问　·　战略专家 引用了这组", GmQaText.whoLine(" 小明 ", " 战略专家 "));
        assertEquals("👤 成员 提问　·　某角色 引用了这组", GmQaText.whoLine(null, null));
        assertEquals("❓ 问题：现在用哪个云？", GmQaText.questionLine(" 现在用哪个云？ "));
        assertEquals("❓ 问题：", GmQaText.questionLine(null));
        assertEquals("⚪ 用户当时跳过了这题", GmQaText.questionSkipped());
        assertEquals("✅ 用户当时的回答：阿里云", GmQaText.answerLine(" 阿里云 "));
    }
}