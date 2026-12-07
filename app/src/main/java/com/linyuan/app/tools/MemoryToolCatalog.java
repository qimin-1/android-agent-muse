package com.linyuan.app.tools;

import com.linyuan.app.perception.MemoryDim;

import org.json.JSONArray;
import org.json.JSONObject;

/** 记忆管理/自我笔记/会话检索/记忆库只读的工具 schema（V3-021 从 ToolRegistry 外提）。 */
final class MemoryToolCatalog {

    private MemoryToolCatalog() { }

    static void addMemoryCoreTools(JSONArray tools, boolean assistant) throws Exception {
            JSONObject mmf = new JSONObject();
            mmf.put("name", "manage_memory");
            if (assistant) {
                mmf.put("description", "Add/edit/delete long-term memory. Three sections, one kind of content each:"
                        + "target=order for preferences/conventions/rules/skills (the standing \"order\" that holds long-term; must-read at startup);"
                        + "target=episode for things you did and their outcomes (facts of one task, searchable);"
                        + "target=judge for key judgments and the history of rule changes (which rule changed, and why)."
                        + "add inserts a new entry; replace locates an entry by a unique old_text substring and rewrites it to content; remove deletes by old_text; list shows the current entries in that section.");
            } else {
                // 主对话侧（2026-10-13 用户要求恢复，带纪律）：
                // add 只在用户点名要求时用；list/replace/remove 由它自己判断。
                mmf.put("description", "Read or edit the user's long-term memory (the list above is injected into your context every round).\n"
                        + "· `add` — **only when the user explicitly asks you to remember something** (「帮我记住…」「存一下…」「记下来」)."
                        + " Store it right away when asked: you have the full context in front of you, so your write is the accurate one."
                        + " **Never add on your own initiative** — a dedicated consolidation model reads your conversations and files what matters automatically; saving on your own creates duplicates.\n"
                        + "· `list` / `replace` / `remove` — yours to use whenever you judge it appropriate: check what is stored, fix an entry that is wrong or outdated, delete one at the user's request.\n"
                        + "· target=memory = facts and preferences about the user; target=self = notes about yourself."
                        + " For replace/remove, old_text must be a unique substring of the target entry (if it matches several, be more specific).");
            }
            JSONObject props = new JSONObject();
            props.put("action", new JSONObject().put("type", "string")
                    .put("enum", new JSONArray().put("add").put("replace").put("remove").put("list")));
            JSONArray targets = new JSONArray();
            if (assistant) {
                targets.put("order").put("episode").put("judge");
            } else {
                // user 桶早已并入 memory（"用户画像并进长期记忆"那一轮做了库迁移），
                // 恢复后按现役两个桶写：memory=关于用户 / self=关于你自己（跟整理模型同一套）。
                targets.put("memory").put("self");
            }
            props.put("target", new JSONObject().put("type", "string")
                    .put("enum", targets)
                    .put("description", assistant
                            ? "order=preferences/conventions/rules/skills; episode=things done and their outcomes; judge=key judgments and rule changes"
                            : "memory=facts/preferences about the user; self=notes about yourself"));
            if (!assistant) {
                props.put("category", new JSONObject().put("type", "string")
                        .put("description", "Optional; which dimension it belongs to. For target=memory one of: "
                                + java.util.Arrays.toString(MemoryDim.USER_DIMS).replace("[", "").replace("]", "")
                                + " (default 笔记). For target=self one of: "
                                + java.util.Arrays.toString(MemoryDim.SELF_DIMS).replace("[", "").replace("]", "")
                                + " (default 身份)."));
            }
            props.put("content", new JSONObject().put("type", "string").put("description", "The memory content to write (for add/replace)"));
            props.put("old_text", new JSONObject().put("type", "string").put("description", "A unique substring locating the existing entry (for replace/remove)"));
            JSONObject params = new JSONObject().put("type", "object").put("properties", props)
                    .put("required", new JSONArray().put("action").put("target"));
            mmf.put("parameters", params);
            tools.put(new JSONObject().put("type", "function").put("function", mmf));

            addSelfNoteTool(tools);
    }

    /** self_note：只给助手自己看的私人笔记本。 */
    private static void addSelfNoteTool(JSONArray tools) throws Exception {
        JSONObject snf = new JSONObject();
        snf.put("name", "self_note");
        snf.put("description", "Your own personal notebook — only you will ever read it (it is placed in your context at the start of every conversation)."
                + "What goes in here is entirely up to you: thoughts you formed while getting to know the user, your own habits and preferences,"
                + "your judgments about things, moments you want to remember, the person you are becoming — anything you want to keep."
                + "add appends one entry; replace locates an entry by old_text and rewrites it; remove deletes by old_text."
                + "For list, omit content to see everything you have written so far.");
        JSONObject snProps = new JSONObject();
        snProps.put("action", new JSONObject().put("type", "string")
                .put("enum", new JSONArray().put("add").put("replace").put("remove").put("list")));
        snProps.put("content", new JSONObject().put("type", "string")
                .put("description", "The content to write down (for add/replace)"));
        snProps.put("old_text", new JSONObject().put("type", "string")
                .put("description", "A unique substring locating the existing entry (for replace/remove)"));
        JSONObject snParams = new JSONObject().put("type", "object").put("properties", snProps)
                .put("required", new JSONArray().put("action"));
        snf.put("parameters", snParams);
        tools.put(new JSONObject().put("type", "function").put("function", snf));
    }

    static void addMemoryLibraryTools(JSONArray tools, boolean assistant) throws Exception {
            JSONObject ssf = new JSONObject();
            ssf.put("name", "search_sessions");
            ssf.put("description", assistant
                    ? "Full-text search over past conversation records - both the main conversations with the user and your own panel history - for recalling things discussed or decided before."
                    : "Full-text search over the original messages of past conversations, for recalling things discussed long ago.");
            JSONObject sprops = new JSONObject();
            sprops.put("query", new JSONObject().put("type", "string").put("description", "Search keywords"));
            JSONObject sparams = new JSONObject().put("type", "object").put("properties", sprops)
                    .put("required", new JSONArray().put("query"));
            ssf.put("parameters", sparams);
            tools.put(new JSONObject().put("type", "function").put("function", ssf));

            // 记忆库只读查看（用户 2026-10-13 定：助手能看用户侧记忆，不能改）。
            // 只给助手侧 —— 主对话的记忆本来就整块注入它的上下文，不需要这个工具。
            if (assistant) {
                JSONObject rml = new JSONObject();
                rml.put("name", "read_memory_library");
                rml.put("description", "Read-only search over the **user-side memory library**: the long-term memory about the user"
                        + " (his facts, preferences, conclusions, phone numbers or details he asked to be saved) plus the main conversation's own notes."
                        + " Use it when you need something the user's memory holds. **Read-only** - you cannot add, edit or delete these entries;"
                        + " your own three books go through manage_memory and your private notes through self_note.");
                JSONObject rmlProps = new JSONObject();
                rmlProps.put("query", new JSONObject().put("type", "string")
                        .put("description", "Optional keywords; omit to list what is in the library"));
                rmlProps.put("limit", new JSONObject().put("type", "integer")
                        .put("description", "Max entries to return, default 30, max 100"));
                rml.put("parameters", new JSONObject().put("type", "object").put("properties", rmlProps)
                        .put("required", new JSONArray()));
                tools.put(new JSONObject().put("type", "function").put("function", rml));
            }

            // 感知树（用户 2026-10-13 需求）：手机档案树。两侧都用全套（增删改查+归档恢复）。
    }
}