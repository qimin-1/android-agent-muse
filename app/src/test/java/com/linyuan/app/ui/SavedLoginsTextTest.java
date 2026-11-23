package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r592：锁定「已记住的登录账号」弹窗的标题、空态、次数与删除流程文案。 */
public class SavedLoginsTextTest {

    @Test
    public void headerTexts() {
        assertEquals("🔑 已记住的登录账号", SavedLoginsText.title());
        assertEquals("密码用本机密钥加密保存，不上传、不进备份文件。", SavedLoginsText.subtitle());
        assertEquals("还没有。在网页里登录一次就会自动记住。", SavedLoginsText.empty());
    }

    @Test
    public void unknownUserAndUsedCount() {
        assertEquals("(没记用户名)", SavedLoginsText.unknownUser());
        assertEquals(" · 用过 3 次", SavedLoginsText.usedCount(3));
        assertEquals(" · 用过 12 次", SavedLoginsText.usedCount(12));
    }

    @Test
    public void deleteFlowCarriesHost() {
        assertEquals("忘掉这个网站的登录账号？", SavedLoginsText.deleteTitle());
        assertEquals("a.com\n\n删掉之后，这个网站下次就要重新输一次密码。",
                SavedLoginsText.deleteBody("a.com"));
        assertEquals("已删除 a.com 的登录账号", SavedLoginsText.deleted("a.com"));
    }

    @Test
    public void usedCountKeepsLeadingSeparator() {
        assertTrue(SavedLoginsText.usedCount(1).startsWith(" · "));
        assertTrue(SavedLoginsText.usedCount(1).endsWith(" 次"));
    }
}