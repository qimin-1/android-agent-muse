package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 群聊消息卡片固定文案的精确值（r518 收口）。 */
public class GmMessageTextTest {

    @Test
    public void headAndSectionsCopyIsExact() {
        assertEquals("🤖 小明", GmMessageText.speakerName(null, "小明"));
        assertEquals("🦊 小明", GmMessageText.speakerName("🦊", "小明"));
        assertEquals("🤖 成员", GmMessageText.speakerName(null, null));
        assertEquals("  💭 思考", GmMessageText.thoughtTag());
        assertEquals("💭 思考过程", GmMessageText.thoughtSection());
        assertEquals("💬 回复", GmMessageText.replySection());
        assertEquals("（本轮没有发言）", GmMessageText.replyEmpty());
        assertEquals("📌 基础信息（3 条）", GmMessageText.injectedTitle(3));
        assertEquals("\n（这些是本群管理员从「基础信息」库里挑出来注入的，"
                        + "已作为系统公告常驻在每位专家的上下文里，他们不会再为这些提问。）",
                GmMessageText.injectedNote());
    }

    @Test
    public void footerCopyIsExact() {
        assertEquals("未知模型", GmMessageText.unknownModel());
        assertEquals("🌐 联网查证", GmMessageText.webTag());
        assertEquals("🔧 调用工具", GmMessageText.toolTag());
        assertEquals("（未发言）", GmMessageText.silentTag());
    }

    @Test
    public void toolTitlePartsAreExact() {
        assertEquals("🔧 工具调用", GmMessageText.toolTitleBase());
        assertEquals(" · 🔍 搜索 4 次", GmMessageText.searchPart(4));
        assertEquals(" · 📄 抓取 2 次", GmMessageText.fetchPart(2));
        assertEquals("（3/9 条降级）", GmMessageText.fallbackPart(3, 9));
        assertEquals("⚠ 降级 · ", GmMessageText.fallbackPrefix());
    }

    @Test
    public void inquiryCardCopyIsExact() {
        assertEquals("📝 等你回复 · 项目需求确认", GmMessageText.inquiryTitle("项目需求确认"));
        assertEquals("📝 等你回复 · " + GmDiscussionText.inquiryFallbackTitle(),
                GmMessageText.inquiryTitle(null));
        assertEquals("共 5 个问题", GmMessageText.inquiryBody(5, 0, ""));
        assertEquals("共 5 个问题（已填 2 个）", GmMessageText.inquiryBody(5, 2, ""));
        assertEquals("共 5 个问题（已填 2 个）\n提问者：小明、小红",
                GmMessageText.inquiryBody(5, 2, "小明、小红"));
        assertEquals("📝 问答", GmMessageText.inquiryButton());
        assertEquals("问答卡片渲染失败: boom", GmMessageText.inquiryLog("boom"));
    }

    @Test
    public void visionCardCopyIsExact() {
        assertEquals("📷 有 3 张图片没识别成功", GmMessageText.visionTitle(3));
        assertEquals("图片内容还没能交给群里的专家（识别模型这次请求失败了）。", GmMessageText.visionBody());
        assertEquals("🔄 重新识别", GmMessageText.visionRetry());
    }

    @Test
    public void failureCardCopyIsExact() {
        assertEquals("失败卡片渲染失败: boom", GmMessageText.failureLog("boom"));
        assertEquals("请求失败", GmMessageText.failureMarker());
        assertEquals("小明 请求失败：", GmMessageText.failurePrefixColon("小明"));
        assertEquals("小明 请求失败:", GmMessageText.failurePrefixAscii("小明"));
        assertEquals("⚠️ 小明 请求失败", GmMessageText.failureTitle("小明"));
        assertEquals("模型请求没有成功，讨论停在这里。", GmMessageText.failureBodyEmpty());
        assertEquals("点右下角「重试」从 小明 接着继续；成功前这张卡片会一直留着。",
                GmMessageText.retryHint("小明"));
        assertEquals("上游限流，约 30 秒 后可再试。点右下角「重试」从 小明 接着继续；成功前这张卡片会一直留着。",
                GmMessageText.retryHintCooldown("30 秒", "小明"));
        assertEquals("🔄 重试", GmMessageText.retryButton());
        assertEquals("…", GmMessageText.ellipsis());
    }
}