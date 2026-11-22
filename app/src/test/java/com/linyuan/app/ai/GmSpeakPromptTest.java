package com.linyuan.app.ai;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import static org.junit.Assert.assertEquals;

/**
 * 锁住群聊发言提示词的整段输出（按参数组合取 SHA-256）：
 * 拆 build() 时任何一句、任何一个空格的变化都会让哈希对不上。
 */
public class GmSpeakPromptTest {

    private static String sha256(String s) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static GmSpeakPrompt.Params base() {
        GmSpeakPrompt.Params p = new GmSpeakPrompt.Params();
        p.timeLine = "【时间】10-24 12:00\n";
        p.memberName = "需求分析师";
        p.memberRoleDesc = "负责把需求拆成可执行的条目";
        p.memberPrompt = "你是需求分析师，先问清楚再下结论。";
        return p;
    }

    private static String digest(GmSpeakPrompt.Params p) throws Exception {
        return sha256(GmSpeakPrompt.build(p));
    }

    @Test
    public void plainChatKeepsItsExactPrompt() throws Exception {
        assertEquals("13abb1f39c8f3eae345adfd2a3e72d8794a684974d5305edb7ee1971ee72fcd1", digest(base()));
    }

    @Test
    public void fullFeaturedRoundKeepsItsExactPrompt() throws Exception {
        GmSpeakPrompt.Params p = base();
        p.langMode = 1;
        p.canSearch = true;
        p.hasSearchTools = true;
        p.minorityPhase = true;
        p.pullableNames = "法务顾问、创意专家";
        p.toolMaxIter = 4;
        p.goalBudgetTokens = 350000;
        p.goalUsedTokens = 21000;
        p.ownContextTokens = 120000;
        p.toolMemUsedTok = 9000;
        p.memStoreUsedTok = 3000;
        assertEquals("0a41d5c17a925d6de5b68fceb0da3f422f46d893378931f7c9f2e2a685f0bca8", digest(p));
    }

    @Test
    public void chineseSpeechModeKeepsItsExactPrompt() throws Exception {
        GmSpeakPrompt.Params p = base();
        p.langMode = 2;
        p.canSearch = true;
        p.hasSearchTools = true;
        p.goalBudgetTokens = 200000;
        p.goalUsedTokens = 50000;
        assertEquals("b1881d39fe3d8c8e2fbb39b67dcd09306f91f7da6b62d3d39fc8e50c69304342", digest(p));
    }

    @Test
    public void englishModeWithoutSearchKeepsItsExactPrompt() throws Exception {
        GmSpeakPrompt.Params p = base();
        p.langMode = 3;
        p.toolMaxIter = 2;
        assertEquals("0de04c0b32995f65603f7ea33049a0fe72e95f4c0b19839c068e8cc0ddd12115", digest(p));
    }

    @Test
    public void minorityWithoutPullableKeepsItsExactPrompt() throws Exception {
        GmSpeakPrompt.Params p = base();
        p.minorityPhase = true;
        p.pullableNames = "   ";
        p.goalBudgetTokens = 100000;
        p.goalUsedTokens = 10000;
        p.ownContextTokens = 95000;   // 95% 线：触发「这轮必须收尾」那段
        assertEquals("240e0e4864126f7da5f96f6160d8914d450b94d94516d027ad08babf0f110f02", digest(p));
    }

    @Test
    public void blankRoleFieldsAreOmittedExactly() throws Exception {
        GmSpeakPrompt.Params p = base();
        p.memberRoleDesc = " ";
        p.memberPrompt = null;
        p.toolMemUsedTok = -5;
        p.memStoreUsedTok = -1;
        assertEquals("0b47f0778893f3ba017ec2bea4966a2ac6e4ae67ee269923e5b0e774e26dc7f1", digest(p));
    }
}
