package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.tools.SubAgentToolCatalog;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 工具目录与授权边界：这两处一改就影响"谁能用哪些工具"，必须有回归。 */
public class SubAgentToolCatalogTest {

    @Test
    public void catalogRowsAreWellFormed() {
        for (String[] row : SubAgentToolCatalog.TOOL_CATALOG) {
            assertEquals("每行应为 名称/说明/分组", 3, row.length);
            assertFalse(row[0].trim().isEmpty());
            assertFalse(row[1].trim().isEmpty());
            assertFalse(row[2].trim().isEmpty());
        }
    }

    @Test
    public void catalogNamesAreUnique() {
        Set<String> seen = new HashSet<>();
        for (String[] row : SubAgentToolCatalog.TOOL_CATALOG) {
            assertTrue("重复的工具名：" + row[0], seen.add(row[0]));
        }
    }

    @Test
    public void screenToolsAreCataloguedAndExclusive() {
        for (String tool : SubAgentToolCatalog.SCREEN_TOOLS) {
            assertTrue("屏幕工具必须在目录里：" + tool, SubAgentToolCatalog.knownTool(tool));
            assertTrue(SubAgentToolCatalog.usesScreenTools(Arrays.asList(tool)));
        }
        assertFalse(SubAgentToolCatalog.usesScreenTools(Arrays.asList("web_search")));
        assertFalse(SubAgentToolCatalog.usesScreenTools(new ArrayList<>()));
        assertFalse(SubAgentToolCatalog.usesScreenTools(null));
    }

    @Test
    public void nullsDoNotThrow() {
        assertFalse(SubAgentToolCatalog.isMainChatOnly(null));
        assertFalse(SubAgentToolCatalog.isScreenTool(null));
        assertFalse(SubAgentToolCatalog.knownTool(null));
        assertEquals("", SubAgentToolCatalog.toolLabel(null));
        assertTrue(SubAgentToolCatalog.grantableNames(true).size() > 0);
    }

    @Test
    public void subAgentGrantsExcludeAssistantOnlyGroups() {
        List<String> names = SubAgentToolCatalog.grantableNames(true);
        String[] assistantOnly = {
                "manage_memory", "self_note", "read_memory_library", "perception",
                "search_sessions", "list_group_rooms", "read_group_chat", "schedule_self"};
        for (String tool : assistantOnly) {
            assertFalse("子智能体不该拿到助手专属工具：" + tool, names.contains(tool));
        }
        assertTrue(names.contains("web_search"));
        assertTrue(names.contains("create_task"));
    }

    @Test
    public void mainAssistantGrantsExcludeMainChatOnlyTools() {
        List<String> names = SubAgentToolCatalog.grantableNames(false);
        for (String tool : SubAgentToolCatalog.MAIN_CHAT_ONLY_TOOLS) {
            assertFalse("主助手不该拿到主对话专属工具：" + tool, names.contains(tool));
        }
        assertTrue(names.contains("web_search"));
        assertTrue("记忆类仍应授权给主助手", names.contains("manage_memory"));
    }

    @Test
    public void grantableToolsAreAllKnownAndLabelled() {
        for (boolean forSubAgent : new boolean[]{true, false}) {
            for (String name : SubAgentToolCatalog.grantableNames(forSubAgent)) {
                assertTrue(name, SubAgentToolCatalog.knownTool(name));
                assertFalse(name, SubAgentToolCatalog.toolLabel(name).trim().isEmpty());
            }
        }
    }
}
