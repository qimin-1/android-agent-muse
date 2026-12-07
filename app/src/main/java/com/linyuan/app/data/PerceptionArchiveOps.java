package com.linyuan.app.data;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 感知树的删除→归档、恢复与快照统计（V3-016 从 PerceptionStore 外提，语义逐字不变）。 */
final class PerceptionArchiveOps {

    private PerceptionArchiveOps() { }

/**
     * 删除一棵子树：先快照进归档，再删节点。
     * @return {archiveRowId, 删除的节点数}；节点不存在返回 null；归档写入失败返回 {-1, 0}。
     */
    public static long[] deleteSubtree(AppDatabase db, long id) {
        List<AppDatabase.PerceptionNode> all = db.listPerceptionNodes();
        Map<Long, AppDatabase.PerceptionNode> ids = PerceptionStore.byId(all);
        AppDatabase.PerceptionNode root = ids.get(id);
        if (root == null) {
            return null;
        }
        // 数据层保险：固定标准节点在任何调用路径下都删不掉（-2 = 被拒绝）
        if (PerceptionStore.isFrameworkRow(root)) {
            return new long[]{-2, 0};
        }
        Map<Long, List<AppDatabase.PerceptionNode>> byParent = PerceptionStore.byParent(all);

        JSONObject snap;
        int[] cnt = {0};
        try {
            snap = nodeJson(root, byParent, cnt);
        } catch (Exception e) {
            return new long[]{-1, 0};
        }
        JSONArray roots = new JSONArray();
        roots.put(snap);

        String path = PerceptionStore.pathOf(ids, id);
        long archiveId = db.insertPerceptionArchive(id, root.parentId, path, root.title, root.content,
                roots.toString());
        if (archiveId < 0) {
            return new long[]{-1, 0};
        }

        // 收集子树全部 id 后删除（DFS，先收集再删，避免边遍历边删）
        List<Long> toDelete = new ArrayList<>();
        PerceptionStore.collectIds(byParent, id, toDelete);
        for (Long nid : toDelete) {
            db.deletePerceptionNode(nid);
        }
        return new long[]{archiveId, toDelete.size()};
    }

    private static JSONObject nodeJson(AppDatabase.PerceptionNode n,
                                       Map<Long, List<AppDatabase.PerceptionNode>> byParent,
                                       int[] cnt) throws Exception {
        JSONObject o = new JSONObject();
        o.put("title", n.title == null ? "" : n.title);
        o.put("content", n.content == null ? "" : n.content);
        JSONArray ch = new JSONArray();
        List<AppDatabase.PerceptionNode> kids = byParent.get(n.id);
        if (kids != null) {
            for (AppDatabase.PerceptionNode k : kids) {
                ch.put(nodeJson(k, byParent, cnt));
            }
        }
        o.put("children", ch);
        cnt[0]++;
        return o;
    }

    /**
     * 把一条归档恢复到树里。
     *
     * <p>语义（用户 2026-10-13 第二次澄清）：**恢复 = 移回档案树**——内容回到树里，
     * 归档里这一条相应移出（归档变少是正常的、不是丢失：数据只是从归档回到了档案树）。
     * 归档"不能删掉"指的是没有自动清理、没有截断、没有上限；能减少归档的只有两种：
     * 用户手动彻底删除、或把内容恢复回树里。助手侧没有彻底删除这条路径。
     *
     * @return 描述恢复结果的文本；归档行不存在/快照坏了返回 null。
     */
    public static String restoreFromArchive(AppDatabase db, long archiveId) {
        AppDatabase.PerceptionArchiveItem a = db.getPerceptionArchive(archiveId);
        if (a == null) {
            return null;
        }
        // 最深处保险：固定标准节点的根级旧拷贝永不恢复（树里永远有一份，种回就是重名根）。
        if (a.parentId == 0 && PerceptionStore.FRAMEWORK_TITLE.equals(a.title == null ? "" : a.title.trim())) {
            return null;
        }
        long anchor = a.parentId;
        boolean moved = false;
        if (anchor != 0 && db.getPerceptionNode(anchor) == null) {
            anchor = 0;
            moved = true;
        }
        JSONArray roots;
        try {
            roots = new JSONArray(a.subtreeJson == null ? "[]" : a.subtreeJson);
        } catch (Exception e) {
            return null;
        }
        int restored = 0;
        for (int i = 0; i < roots.length(); i++) {
            JSONObject o = roots.optJSONObject(i);
            if (o == null) {
                continue;
            }
            restored += insertSnapshot(db, anchor, o);
        }
        if (restored == 0) {
            return null;
        }
        // 移回：归档行相应移出（数据没丢，只是回到了档案树里）。
        db.deletePerceptionArchiveRow(archiveId);
        return (moved ? "restored to the top level (its old parent no longer exists)" : "restored under its old parent")
                + ", " + restored + " node(s) back in the map";
    }

    private static int insertSnapshot(AppDatabase db, long parentId, JSONObject o) {
        if (o == null) {
            return 0;
        }
        long nid = db.insertPerceptionNode(parentId, o.optString("title", ""), o.optString("content", ""));
        int n = 1;
        JSONArray ch = o.optJSONArray("children");
        if (ch != null) {
            for (int i = 0; i < ch.length(); i++) {
                n += insertSnapshot(db, nid, ch.optJSONObject(i));
            }
        }
        return n;
    }

    /** 快照里的节点数（归档列表展示用）。 */
    public static int countSnapshotNodes(String subtreeJson) {
        try {
            JSONArray arr = new JSONArray(subtreeJson == null ? "[]" : subtreeJson);
            int n = 0;
            for (int i = 0; i < arr.length(); i++) {
                n += countObj(arr.optJSONObject(i));
            }
            return n;
        } catch (Exception e) {
            return 0;
        }
    }

    private static int countObj(JSONObject o) {
        if (o == null) {
            return 0;
        }
        int n = 1;
        JSONArray ch = o.optJSONArray("children");
        if (ch != null) {
            for (int i = 0; i < ch.length(); i++) {
                n += countObj(ch.optJSONObject(i));
            }
        }
        return n;
    }
}
