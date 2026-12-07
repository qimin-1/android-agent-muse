package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.Compactor;
import com.linyuan.app.data.DbModelTypes.MessageItem;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * 长期记忆压缩的守卫面（Compactor，0% → 实测）：不满足条件时必须原样返回 false 且不写库。
 *
 * <p>压缩要花一次大模型调用，所以守卫顺序本身就是钱：开关关掉、消息太少、待压正文不足 800 字、
 * 估算 token 没到阈值——每一条都得在调用模型之前拦住。阈值取「独立配置 → 短期预算 85% → 255000」
 * 三级回退，这里把前两级都钉住。调用模型之后的分支（真摘要写回）不在 JVM 里跑，见文件末尾说明。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CompactorGuardRobolectricTest {

    private static final long CONV = 42L;

    private AppSettings settings;
    private AppDatabase db;

    @Before
    public void setUp() {
        settings = new AppSettings();
        db = new AppDatabase(RuntimeEnvironment.getApplication());
    }

    @Test
    public void disabledSwitchShortCircuitsEverything() {
        settings.compactEnabled = false;
        assertFalse(Compactor.compactIfNeeded(ctx(), settings, db, messages(50, "内容"), 1, CONV));
    }

    @Test
    public void nullListIsTolerated() {
        assertFalse(Compactor.compactIfNeeded(ctx(), settings, db, null, 1, CONV));
    }

    @Test
    public void shortConversationIsLeftAlone() {
        // keep + 4 = 14，5 条消息不该触发
        assertFalse(Compactor.compactIfNeeded(ctx(), settings, db, messages(5, "内容"), 10, CONV));
    }

    @Test
    public void shortTranscriptIsNotWorthASummaryCall() {
        // 6 条 × 2 字，切出 5 条也只有十几字，远低于 800
        assertFalse(Compactor.compactIfNeeded(ctx(), settings, db, messages(6, "短"), 1, CONV));
    }

    @Test
    public void explicitTriggerTokensGateTheModelCall() {
        settings.compactTriggerTokens = 999999;
        assertFalse(Compactor.compactIfNeeded(ctx(), settings, db, longMessages(6, 1000), 1, CONV));
    }

    @Test
    public void triggerFallsBackToEightyFivePercentOfTheBudget() {
        settings.compactTriggerTokens = 0;
        settings.shortTermBudgetTokens = 10000;   // 阈值 8500
        // 正文 ~1000 个汉字 ≈ 1500 tokens，仍低于 8500 → 不该调模型
        assertFalse(Compactor.compactIfNeeded(ctx(), settings, db, longMessages(6, 1000), 1, CONV));
    }

    @Test
    public void previousSummaryWithBreakpointIsNotRewrittenOnTheGuardPath() {
        long summaryId = db.insertMessage(Compactor.ROLE_SUMMARY, "旧摘要\n@@UPTO:0", null, null, 0, CONV);
        String before = db.listMessagesInConversation(CONV).get(0).content;

        List<MessageItem> all = new ArrayList<>(db.listMessagesInConversation(CONV));
        all.addAll(longMessages(6, 1000));

        assertFalse(Compactor.compactIfNeeded(ctx(), settings, db, all, 1, CONV));
        assertEquals("守卫路径不许改写旧摘要", before, db.listMessagesInConversation(CONV).get(0).content);
        assertEquals("守卫路径不许新增摘要行",
                summaryId, db.listMessagesInConversation(CONV).get(0).id);
    }

    @Test
    public void tokenEstimateDelegatesToTheSharedBudget() {
        assertEquals(AiClient.estimateTokensText("预算"), Compactor.estimateTokensCJK("预算"));
        assertEquals(0, Compactor.estimateTokensCJK(""));
        assertTrue("汉字比 ASCII 贵",
                Compactor.estimateTokensCJK("预算表") > Compactor.estimateTokensCJK("abc"));
    }

    // 真摘要写回（summarize 成功 → writeSummary）要真调一次模型，JVM 用例不联网，故不在此覆盖。

    private android.content.Context ctx() {
        return RuntimeEnvironment.getApplication();
    }

    private static List<MessageItem> messages(int n, String text) {
        List<MessageItem> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(item(i + 1, text));
        }
        return out;
    }

    private static List<MessageItem> longMessages(int n, int chars) {
        String body = "测".repeat(chars);
        return messages(n, body);
    }

    private static MessageItem item(long id, String content) {
        return new MessageItem(id, "user", content, null, 1_700_000_000_000L + id);
    }
}