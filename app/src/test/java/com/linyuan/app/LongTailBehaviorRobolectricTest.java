package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.AssistantMemory;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * V3-054：长尾包（perception / assistant 记忆标签 / voice 摘要）的行为测试。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LongTailBehaviorRobolectricTest {

    private static AppDatabase db() {
        return new AppDatabase(RuntimeEnvironment.getApplication());
    }

    @Test
    public void perceptionTreeCrudAndArchive() {
        AppDatabase db = db();
        long root = db.insertPerceptionNode(0L, "根节点", "根内容");
        long child = db.insertPerceptionNode(root, "子节点", "子内容");
        assertTrue(root > 0 && child > 0);

        assertEquals(2, db.listPerceptionNodes().size());
        AppDatabase.PerceptionNode node = db.getPerceptionNode(child);
        assertNotNull(node);
        assertEquals("子节点", node.title);
        assertEquals(root, node.parentId);

        db.updatePerceptionNode(child, "改名子节点", "改后内容");
        assertEquals("改名子节点", db.getPerceptionNode(child).title);
        assertEquals("改后内容", db.getPerceptionNode(child).content);

        long archiveId = db.insertPerceptionArchive(child, root, "/根/子",
                "归档标题", "归档内容", "[]");
        assertTrue(archiveId > 0);
        assertEquals(1, db.countPerceptionArchive());
        List<AppDatabase.PerceptionArchiveItem> archive = db.listPerceptionArchive(10);
        assertEquals(1, archive.size());
        assertEquals("归档标题", archive.get(0).title);
        assertEquals("归档标题", db.getPerceptionArchive(archiveId).title);
        assertEquals(1, db.listPerceptionArchive(10, 0).size());

        db.deletePerceptionArchiveRow(archiveId);
        assertEquals(0, db.countPerceptionArchive());
        db.deletePerceptionNode(child);
        assertNull(db.getPerceptionNode(child));
    }

    @Test
    public void assistantMemoryStoresHaveDistinctLabelsAndTags() {
        String[] stores = {
                AssistantMemory.STORE_ORDER, AssistantMemory.STORE_EPISODE,
                AssistantMemory.STORE_JUDGE, AssistantMemory.STORE_SELF,
                AssistantMemory.STORE_PROFILE, AssistantMemory.STORE_NOTES,
        };
        java.util.Set<String> labels = new java.util.HashSet<>();
        java.util.Set<String> tags = new java.util.HashSet<>();
        for (String s : stores) {
            assertTrue(s.startsWith(AssistantMemory.PREFIX));
            assertTrue(AssistantMemory.isAssistantStore(s));
            assertFalse("助手 store 不该被当成用户 store", AssistantMemory.isUserStore(s));
            String label = AssistantMemory.label(s);
            assertNotNull(label);
            assertFalse(label.isEmpty());
            labels.add(label);
            String tag = AssistantMemory.tag(s);
            assertNotNull(tag);
            assertFalse(tag.isEmpty());
            tags.add(tag);
        }
        assertEquals("六个 store 的标签应互不相同", 6, labels.size());
        assertEquals("六个 store 的标签缩写应互不相同", 6, tags.size());

        assertFalse(AssistantMemory.isAssistantStore("memory"));
        assertFalse(AssistantMemory.isAssistantStore(null));
        assertTrue(AssistantMemory.isUserStore("memory"));
        assertEquals("未知 store 落到兜底标签", AssistantMemory.label("unknown"),
                com.linyuan.app.data.AssistantMemoryText.labelFallback());
        assertEquals("", AssistantMemory.tag("unknown"));
    }
}