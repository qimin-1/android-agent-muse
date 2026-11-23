package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r551：锁定「需要你确认的问题」草稿窗、反问区与提交回执的逐字文案。 */
public class GmInquiryTextTest {

    @Test
    public void draftQuestionsAndAskerFallback() {
        assertEquals("请在每条问题下方填写你的回答，填完点右下角「✓ 保存并继续」。", GmInquiryText.draftHint());
        assertEquals("Q1", GmInquiryText.questionTag(0));
        assertEquals("Q12", GmInquiryText.questionTag(11));
        assertEquals("Q3 · 成员", GmInquiryText.questionTagWithAsker(2, null));
        assertEquals("Q3 · 小明", GmInquiryText.questionTagWithAsker(2, "小明"));
        assertEquals("成员", GmInquiryText.askerLabel(null));
        assertEquals("小红", GmInquiryText.askerLabel("小红"));
    }

    @Test
    public void optionChipsJoinAndAnswerHints() {
        assertEquals("可多选", GmInquiryText.optionHint(true));
        assertEquals("单选", GmInquiryText.optionHint(false));
        assertEquals("A、先做接口", GmInquiryText.optionChip(0, "先做接口"));
        assertEquals("C、都不做", GmInquiryText.optionChip(2, "都不做"));
        assertEquals("；", GmInquiryText.joinDelimiter());
        String[] segs = "甲；乙;丙".split(GmInquiryText.answerSplitRegex());
        assertEquals(3, segs.length);
        assertEquals("甲", segs[0]);
        assertEquals("丙", segs[2]);
        assertEquals("不选上面的也行，直接在这里写你的答案…", GmInquiryText.answerHint(true, 0));
        assertEquals("在这里回答 Q2 的问题…", GmInquiryText.answerHint(false, 1));
    }

    @Test
    public void clarifyPanelLabelsAndCallbacks() {
        assertEquals("❓ 看不懂 / 反问", GmInquiryText.clarifyButton());
        assertEquals("写下你看不懂的地方 / 你的反问…", GmInquiryText.clarifyHint());
        assertEquals("➤ 发送反问", GmInquiryText.clarifySend());
        assertEquals("先写点什么再发", GmInquiryText.emptyAskToast());
        assertEquals("⏳ 正在请 成员 解释…", GmInquiryText.clarifyPending(null));
        assertEquals("⏳ 正在请 小明 解释…", GmInquiryText.clarifyPending("小明"));
        assertEquals("❌ 反问失败：超时", GmInquiryText.clarifyFailed("超时"));
    }

    @Test
    public void clarifyLogRoundTrip() {
        assertEquals("[反问]为什么\n[回应]因为\n\n",
                GmInquiryText.appendClarifyExchange(null, "为什么", "因为"));
        assertEquals("旧记录\n\n[反问]再问\n[回应]再答\n\n",
                GmInquiryText.appendClarifyExchange("旧记录\n\n", "再问", "再答"));
        assertEquals("", GmInquiryText.formatClarifyLog(null, "小明"));
        assertEquals("", GmInquiryText.formatClarifyLog("   ", "小明"));
        assertEquals("🙋 你的反问：为什么\n\n💬 小明 的回应：因为",
                GmInquiryText.formatClarifyLog("[反问]为什么\n[回应]因为", "小明"));
        assertEquals("🙋 你的反问：为什么\n\n💬 成员 的回应：因为",
                GmInquiryText.formatClarifyLog("[反问]为什么\n[回应]因为", null));
    }

    @Test
    public void submitButtonsAndTranscript() {
        assertEquals("稍后再说", GmInquiryText.laterButton());
        assertEquals("✓ 保存并继续", GmInquiryText.saveButton());
        assertEquals("还没有填写任何回答", GmInquiryText.noAnswerToast());
        assertEquals("我", GmInquiryText.selfLabel());
        assertEquals("🙋", GmInquiryText.selfAvatar());
        assertEquals("已提交 2 条回答，讨论继续", GmInquiryText.submitToast(2, 0));
        assertEquals("已提交 3 条回答，1 条跳过，讨论继续", GmInquiryText.submitToast(3, 1));
        assertEquals("归档用户信息库失败: boom", GmInquiryText.archiveFailed("boom"));
        assertEquals("【我对提问的回复】", GmInquiryText.replyTitle());
        assertEquals("\n\nQ1（小明提问：做不做）\n（这题我暂时跳过，没有回答。如果它很关键，可以在后面的讨论里再提一次。）",
                GmInquiryText.skippedReply(0, "小明", "做不做"));
        assertEquals("\n\nQ2（小红提问：预算）\n我的回答：三万",
                GmInquiryText.answeredReply(1, "小红", "预算", "三万"));
        assertTrue(GmInquiryText.submitToast(1, 0).contains("讨论继续"));
        assertFalse(GmInquiryText.submitToast(1, 0).contains("跳过"));
    }
}