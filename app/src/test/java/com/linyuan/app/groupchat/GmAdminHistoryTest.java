package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class GmAdminHistoryTest {

    private static AppDatabase.GmAdminMessage msg(String role, String content) {
        AppDatabase.GmAdminMessage m = new AppDatabase.GmAdminMessage();
        m.role = role;
        m.content = content;
        return m;
    }

    @Test
    public void mapsRolesAndKeepsOrder() {
        List<AppDatabase.MessageItem> out = GmAdminHistory.build(Arrays.asList(
                msg("user", "第一问"), msg("assistant", "第一答")), "");
        assertEquals(2, out.size());
        assertEquals("user", out.get(0).role);
        assertEquals("第一问", out.get(0).content);
        assertEquals("ai", out.get(1).role);
        assertEquals("第一答", out.get(1).content);
    }

    @Test
    public void skipsBlankContent() {
        List<AppDatabase.MessageItem> out = GmAdminHistory.build(Arrays.asList(
                msg("user", "  "), msg("assistant", null), msg("assistant", "有用")), "");
        assertEquals(1, out.size());
        assertEquals("有用", out.get(0).content);
    }

    @Test
    public void dropsTrailingDuplicateOfCurrentInput() {
        List<AppDatabase.MessageItem> out = GmAdminHistory.build(Arrays.asList(
                msg("user", "早"), msg("assistant", "好"), msg("user", "  新一轮  ")), "新一轮");
        assertEquals(2, out.size());
        assertEquals("好", out.get(1).content);
    }

    @Test
    public void keepsTrailingUserMessageWhenDifferent() {
        List<AppDatabase.MessageItem> out = GmAdminHistory.build(Arrays.asList(
                msg("assistant", "好"), msg("user", "旧问题")), "新问题");
        assertEquals(2, out.size());
        assertEquals("user", out.get(1).role);
    }

    @Test
    public void keepsTrailingAssistantMessage() {
        List<AppDatabase.MessageItem> out = GmAdminHistory.build(Arrays.asList(
                msg("user", "问"), msg("assistant", "答")), "答");
        assertEquals(2, out.size());
    }

    @Test
    public void emptyInputsProduceEmptyList() {
        assertTrue(GmAdminHistory.build(null, "x").isEmpty());
        assertTrue(GmAdminHistory.build(new ArrayList<>(), "x").isEmpty());
    }

    @Test
    public void nullUserTextDoesNotThrow() {
        List<AppDatabase.MessageItem> out = GmAdminHistory.build(Arrays.asList(
                msg("user", "问")), null);
        assertEquals(1, out.size());
    }
}