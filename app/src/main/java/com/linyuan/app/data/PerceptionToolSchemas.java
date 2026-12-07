package com.linyuan.app.data;

import org.json.JSONArray;
import org.json.JSONObject;

/** perception 工具的 JSON Schema（V3-016 从 PerceptionStore 外提，字段与文案逐字不变）。 */
final class PerceptionToolSchemas {

    private PerceptionToolSchemas() { }

    /** 主对话侧的只读 schema：只有 tree / read / archive。 */
    static JSONObject readOnly() {
        JSONObject f = new JSONObject();
        try {
            f.put("name", "perception");
            f.put("description",
                    "Read the phone knowledge map (感知树) - a hierarchical archive of what is known about this user's phone and life:"
                            + " apps and what they hold (WeChat contacts and their character/habits/chat events, group chats, payments, moments),"
                            + " system settings, the device itself, files, people, places."
                            + " Use it to answer questions about any of this, or to check what is already recorded."
                            + " Actions: tree = the title map with ids (pass parent=<id> to walk just one branch);"
                            + " read = one node's detail (id); archive = list deleted subtrees (they can be restored by the assistant)."
                            + " **Read-only** - you cannot add, edit, delete or restore anything here; the assistant owns that, and entries are kept in English.");
            JSONObject props = new JSONObject();
            props.put("action", new JSONObject().put("type", "string")
                    .put("enum", new JSONArray().put("tree").put("read").put("archive")));
            props.put("id", new JSONObject().put("type", "integer")
                    .put("description", "Node id (for read)"));
            props.put("parent", new JSONObject().put("type", "integer")
                    .put("description", "For tree: show only this node's branch"));
            props.put("limit", new JSONObject().put("type", "integer")
                    .put("description", "For archive: how many rows to list, default 20, max 100"));
            props.put("offset", new JSONObject().put("type", "integer")
                    .put("description", "For archive: skip this many of the newest rows"));
            f.put("parameters", new JSONObject().put("type", "object").put("properties", props)
                    .put("required", new JSONArray().put("action")));
        } catch (Exception ignored) {
            // schema 构造不会失败；保持既有「失败也返回空壳」语义
        }
        return f;
    }

    /** 助手侧的完整 schema：tree / read / add / update / delete / archive / restore。 */
    static JSONObject full() {
        JSONObject f = new JSONObject();
        try {
            f.put("name", "perception");
            f.put("description",
                    "Your phone knowledge map about this user - a hierarchical record of everything worth knowing about his phone,"
                            + " kept so you can recall it cheaply in later conversations (a skeleton of titles is already injected into your context each round)."
                            + " What goes in: anything - apps and what they hold (WeChat contacts with names/character/habits/chat history/events, group chats, payments, moments),"
                            + " system settings, device model and era, files and their contents, people, places, routines."
                            + " A node = a short title + the detail in content. Titles carry the skeleton; content carries the substance."
                            + " The filing standard (4 data forms, 4 tree levels, one node format, three filing questions) lives in the root node titled _framework:"
                            + " read it before your first add/update in a conversation and file everything by it; it is attached in full whenever you create a top-level node."
                            + " That node is fixed (read-only for everyone, you included): you can read it, but never edit, rename, delete it, or add children under it."
                            + " Actions: tree = the title map with ids (pass parent=<id> to walk just that branch when the map is big);"
                            + " read = one node's detail (id);"
                            + " add = new node under parent (parent 0/omitted = top level; title required); update = rewrite a node's title/content (id);"
                            + " delete = remove a node and its whole subtree (it moves to the archive; restoring brings it back, so correcting the map never loses anything);"
                            + " archive = list deleted subtrees (use offset to page back through older ones);"
                            + " restore = move an archived subtree back into the map (archive_id; it then leaves the archive)."
                            + " Only the user can permanently delete archive entries; you cannot."
                            + " **Write all titles and content in English** - for the same meaning English costs 30-50% fewer tokens, and this map is injected into your context."
                            + " Proper nouns (app names, people, places, document titles) stay exactly as they are.");
            JSONObject props = new JSONObject();
            props.put("action", new JSONObject().put("type", "string")
                    .put("enum", new JSONArray().put("tree").put("read").put("add")
                            .put("update").put("delete").put("archive").put("restore")));
            props.put("id", new JSONObject().put("type", "integer")
                    .put("description", "Node id (read / update / delete)"));
            props.put("parent", new JSONObject().put("type", "integer")
                    .put("description", "For add: parent node id; 0 or omitted = top level. For tree: show only this node's branch"));
            props.put("title", new JSONObject().put("type", "string")
                    .put("description", "For add/update: short label of the node"));
            props.put("content", new JSONObject().put("type", "string")
                    .put("description", "For add/update: the detail (English)"));
            props.put("archive_id", new JSONObject().put("type", "integer")
                    .put("description", "For restore: the archive row id shown by action=archive"));
            props.put("limit", new JSONObject().put("type", "integer")
                    .put("description", "For archive: how many rows to list, default 20, max 100"));
            props.put("offset", new JSONObject().put("type", "integer")
                    .put("description", "For archive: skip this many of the newest rows (page back to older ones)"));
            f.put("parameters", new JSONObject().put("type", "object").put("properties", props)
                    .put("required", new JSONArray().put("action")));
        } catch (Exception ignored) {
            // schema 构造不会失败；保持既有「失败也返回空壳」语义
        }
        return f;
    }
}