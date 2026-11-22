package com.linyuan.app.ai;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ScreenAgentPromptTest {

    /** 拆成 9 段后全文必须逐字节不变；改动提示词就要同步改这里。 */
    @Test public void promptTextIsStable() throws Exception {
        String s = ScreenAgentPrompt.text();
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest(s.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", b));
        assertEquals("5ff801e095f00f2ac3c81d84d1f1572e893812fbeecfd9059fbabcbcdf4dbdaa", sb.toString());
        assertEquals(8793, s.length());
    }

    /** 关键约束还在：只读可逆自己做、不可逆先审批、购物必须出对比表。 */
    @Test public void coreRulesSurvive() {
        String s = ScreenAgentPrompt.text();
        assertTrue(s.contains("[Four gates of deep execution]"));
        assertTrue(s.contains("**Do not pay, do not deliver.**"));
        assertTrue(s.contains("[Permissions and forbidden zone]"));
        assertTrue(s.contains("wait for confirmation"));
        assertTrue(s.contains("[Three-part delivery]"));
        assertTrue(s.startsWith("You are an executor"));
    }

    /** 子智能体存储拿到的必须是同一份文本。 */
    @Test public void storeUsesSameText() {
        assertEquals(ScreenAgentPrompt.text(), com.linyuan.app.data.SubAgentStore.builtinScreenPrompt());
    }
}
