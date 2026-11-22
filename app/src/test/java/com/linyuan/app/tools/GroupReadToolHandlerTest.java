package com.linyuan.app.tools;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class GroupReadToolHandlerTest {

    private static AppDatabase.GmRoom room(long id, String title) {
        AppDatabase.GmRoom r = new AppDatabase.GmRoom();
        r.id = id;
        r.title = title;
        return r;
    }

    @Test
    public void resolvesExactNameFirst() {
        AppDatabase.GmRoom exact = room(2, "产品讨论");
        AppDatabase.GmRoom fuzzy = room(1, "产品讨论-旧");
        List<AppDatabase.GmRoom> rooms = Arrays.asList(fuzzy, exact);
        assertSame(exact, GroupReadToolHandler.resolveRoom(rooms, "产品讨论"));
    }

    @Test
    public void resolvesByContainsWhenNoExact() {
        AppDatabase.GmRoom r = room(3, "周会纪要");
        assertSame(r, GroupReadToolHandler.resolveRoom(Collections.singletonList(r), "周会"));
    }

    @Test
    public void resolvesByIdAsLastResort() {
        AppDatabase.GmRoom r = room(7, "无关名字");
        assertSame(r, GroupReadToolHandler.resolveRoom(Collections.singletonList(r), "7"));
    }

    @Test
    public void returnsNullWhenMissing() {
        assertNull(GroupReadToolHandler.resolveRoom(Collections.singletonList(room(1, "甲")), "乙"));
        assertNull(GroupReadToolHandler.resolveRoom(null, "甲"));
        assertNull(GroupReadToolHandler.resolveRoom(Collections.singletonList(room(1, "甲")), null));
    }

    @Test
    public void roomNameFallsBackToId() {
        assertEquals("群聊5", GroupReadToolHandler.roomName(room(5, null)));
        assertEquals("标题", GroupReadToolHandler.roomName(room(5, "标题")));
    }
}