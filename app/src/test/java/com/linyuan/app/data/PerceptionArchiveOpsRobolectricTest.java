package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * 感知树的「删除 → 归档 → 恢复」（PerceptionArchiveOps，0% → 实测）。
 *
 * <p>三条铁律：删子树必须先快照再删、固定标准节点在任何路径下都删不掉、恢复是把内容移回树里
 * 且归档行相应移出（数据没丢）。旧父节点已经不在时恢复到根级，而不是造一个悬空 parent。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PerceptionArchiveOpsRobolectricTest {

    private AppDatabase db;

    @Before
    public void setUp() {
        db = new AppDatabase(RuntimeEnvironment.getApplication());
    }

    @Test
    public void deleteSnapshotsTheWholeSubtreeThenRemovesIt() {
        long root = db.insertPerceptionNode(0, "根", "根内容");
        long child = db.insertPerceptionNode(root, "子", "子内容");
        long grand = db.insertPerceptionNode(child, "孙", "孙内容");
        long sibling = db.insertPerceptionNode(0, "旁支", "旁支内容");

        long[] r = PerceptionArchiveOps.deleteSubtree(db, root);

        assertNotNull(r);
        assertTrue("归档行必须写入", r[0] > 0);
        assertEquals("子树三个节点全删", 3, r[1]);
        assertNull(db.getPerceptionNode(root));
        assertNull(db.getPerceptionNode(child));
        assertNull(db.getPerceptionNode(grand));
        assertEquals("旁支不受影响", "旁支", db.getPerceptionNode(sibling).title);

        AppDatabase.PerceptionArchiveItem a = db.getPerceptionArchive(r[0]);
        assertNotNull(a);
        assertEquals("归档标题取根节点", "根", a.title);
        assertEquals(root, a.nodeId);
        assertEquals("快照里带整棵子树", 3, PerceptionArchiveOps.countSnapshotNodes(a.subtreeJson));
        assertTrue("快照是嵌套结构", a.subtreeJson.contains("子"));
        assertTrue(a.subtreeJson.contains("孙"));
    }

    @Test
    public void deletingAMissingNodeReturnsNull() {
        assertNull(PerceptionArchiveOps.deleteSubtree(db, 987654L));
    }

    @Test
    public void frameworkStandardNodeCannotBeDeleted() {
        long fid = db.insertPerceptionNode(0, PerceptionStore.FRAMEWORK_TITLE, "标准");

        long[] r = PerceptionArchiveOps.deleteSubtree(db, fid);

        assertNotNull(r);
        assertEquals("固定标准节点被拒绝", -2, r[0]);
        assertEquals(0, r[1]);
        assertNotNull("节点必须还在", db.getPerceptionNode(fid));
    }

    @Test
    public void restorePutsTheTreeBackAndMovesTheArchiveRowOut() {
        long root = db.insertPerceptionNode(0, "根", "根内容");
        long child = db.insertPerceptionNode(root, "子", "子内容");
        db.insertPerceptionNode(child, "孙", "孙内容");
        long[] r = PerceptionArchiveOps.deleteSubtree(db, root);
        assertNotNull(r);

        String msg = PerceptionArchiveOps.restoreFromArchive(db, r[0]);

        assertNotNull(msg);
        assertTrue("父节点还在就回原位: " + msg, msg.contains("restored under its old parent"));
        assertTrue(msg.contains("3 node(s)"));
        AppDatabase.PerceptionNode backRoot = findTitled("根");
        AppDatabase.PerceptionNode backChild = findTitled("子");
        AppDatabase.PerceptionNode backGrand = findTitled("孙");
        assertNotNull(backRoot);
        assertNotNull(backChild);
        assertNotNull(backGrand);
        assertEquals("子树结构要还原", backRoot.id, backChild.parentId);
        assertEquals("子树结构要还原", backChild.id, backGrand.parentId);
        assertNull("归档行应移出", db.getPerceptionArchive(r[0]));
    }

    @Test
    public void restoreFallsBackToTopLevelWhenTheOldParentIsGone() {
        long parent = db.insertPerceptionNode(0, "父", "父内容");
        long child = db.insertPerceptionNode(parent, "子", "子内容");
        long[] r = PerceptionArchiveOps.deleteSubtree(db, child);
        assertNotNull(r);
        db.deletePerceptionNode(parent);

        String msg = PerceptionArchiveOps.restoreFromArchive(db, r[0]);

        assertNotNull(msg);
        assertTrue("旧父节点没了回根级: " + msg, msg.contains("restored to the top level"));
        AppDatabase.PerceptionNode back = findTitled("子");
        assertNotNull(back);
        assertEquals("不能留悬空 parent", 0, back.parentId);
    }

    @Test
    public void restoreRefusesFrameworkRootCopies() {
        long archiveId = db.insertPerceptionArchive(999, 0, "/x", PerceptionStore.FRAMEWORK_TITLE,
                "标准", "[{\"title\":\"x\",\"content\":\"\"}]");

        assertNull(PerceptionArchiveOps.restoreFromArchive(db, archiveId));
        assertNotNull("拒绝恢复时归档行不许动", db.getPerceptionArchive(archiveId));
    }

    @Test
    public void restoreRejectsMissingCorruptOrEmptyArchives() {
        assertNull(PerceptionArchiveOps.restoreFromArchive(db, 424242L));

        long corrupt = db.insertPerceptionArchive(1, 0, "/x", "坏档", "坏档", "{not json");
        assertNull(PerceptionArchiveOps.restoreFromArchive(db, corrupt));

        long empty = db.insertPerceptionArchive(2, 0, "/x", "空档", "空档", "[]");
        assertNull("空快照恢复不出东西", PerceptionArchiveOps.restoreFromArchive(db, empty));

        long scalar = db.insertPerceptionArchive(3, 0, "/x", "标量", "标量", "[1,2]");
        assertNull("非对象条目跳过，等于没恢复", PerceptionArchiveOps.restoreFromArchive(db, scalar));
    }

    @Test
    public void snapshotNodeCountToleratesBadInput() {
        assertEquals(0, PerceptionArchiveOps.countSnapshotNodes(null));
        assertEquals(0, PerceptionArchiveOps.countSnapshotNodes("[]"));
        assertEquals(0, PerceptionArchiveOps.countSnapshotNodes("{bad"));
        assertEquals(1, PerceptionArchiveOps.countSnapshotNodes(
                "[{\"title\":\"a\",\"children\":[]}]"));
        assertEquals(3, PerceptionArchiveOps.countSnapshotNodes(
                "[{\"title\":\"a\",\"children\":[{\"title\":\"b\",\"children\":[{\"title\":\"c\"}]}]}]"));
        assertEquals("非对象条目不计", 1, PerceptionArchiveOps.countSnapshotNodes("[1,{\"title\":\"a\"}]"));
    }

    private AppDatabase.PerceptionNode findTitled(String title) {
        for (AppDatabase.PerceptionNode p : db.listPerceptionNodes()) {
            if (title.equals(p.title)) {
                return p;
            }
        }
        return null;
    }

}