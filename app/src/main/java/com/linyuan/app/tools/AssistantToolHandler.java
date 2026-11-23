package com.linyuan.app.tools;

import com.linyuan.app.ai.AiClient;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 助手对话用的工具执行器。
 *
 * <p>工具集跟主对话完全一样（{@code MainActivity.buildAllTools()}），执行也走同一个
 * {@code handleAllTool}，只是把记忆库映射到助手自己的三本（{@code asst:} 前缀）。
 * 这里只多做一件事：把记忆类调用记下来，给消息气泡里的「🧠记忆」折叠栏用。
 */
public class AssistantToolHandler implements AiClient.ToolHandler {

    private final ToolHost act;
    private final String agentId;
    private final List<String> memoryActions = new ArrayList<>();

    public AssistantToolHandler(ToolHost act, String agentId) {
        this.act = act;
        this.agentId = agentId;
    }

    public String memoryLog() {
        if (memoryActions.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (String s : memoryActions) sb.append("· ").append(s).append("\n");
        return sb.toString().trim();
    }

    @Override
    public String handle(String name, JSONObject args) throws Exception {
        if (ToolHost.isSubAgentTool(name)) {
            String result = "manage_subagent".equals(name)
                    ? act.handleManageSubAgent(agentId, args)
                    : act.handleSubAgentTool(agentId, args);
            recordSub(name, args, result);
            return result;
        }
        String result = act.handleAllToolForAssistant(name, args);
        if ("manage_memory".equals(name) || "self_note".equals(name) || "perception".equals(name)) {
            record(name, args, result);
        }
        return result;
    }

    private void recordSub(String name, JSONObject args, String result) {
        if (name == null) return;
        boolean ok = result != null && result.contains("\"success\":true");
        if ("manage_subagent".equals(name)) {
            String action = args == null ? "" : args.optString("action", "").trim();
            String nm = args == null ? "" : args.optString("name", "").trim();
            String who = args == null ? "" : args.optString("agent", "").trim();
            String subject = nm.isEmpty() ? who : nm;
            if ("create".equals(action)) {
                memoryActions.add(ok ? AssistantToolText.subCreated(subject) : AssistantToolText.subCreateFailed(subject));
            } else if ("delete".equals(action)) {
                memoryActions.add(ok ? AssistantToolText.subDeleted(subject) : AssistantToolText.subDeleteFailed(subject));
            } else {
                memoryActions.add(ok ? AssistantToolText.subUpdated(subject) : AssistantToolText.subUpdateFailed(subject));
            }
            return;
        }
        String who = args == null ? "" : args.optString("agent", "").trim();
        memoryActions.add(ok ? AssistantToolText.subDispatched(who) : AssistantToolText.subDispatchFailed(who));
    }

    private void record(String name, JSONObject args, String result) {
        if (result == null || !result.contains("\"success\":true")) return;
        String action = args.optString("action", "").trim();
        if ("perception".equals(name)) {
            if ("add".equals(action)) {
                memoryActions.add(AssistantToolText.archiveAdded(brief(args.optString("title", ""))));
            } else if ("update".equals(action)) {
                memoryActions.add(AssistantToolText.archiveUpdated(brief(args.optString("title", ""))));
            } else if ("delete".equals(action)) {
                memoryActions.add(AssistantToolText.archiveArchived(args.optLong("id", 0)));
            } else if ("restore".equals(action)) {
                memoryActions.add(AssistantToolText.archiveRestored(args.optLong("archive_id", 0)));
            } else if ("read".equals(action)) {
                memoryActions.add(AssistantToolText.archiveRead(args.optLong("id", 0)));
            } else if ("tree".equals(action)) {
                memoryActions.add(AssistantToolText.archiveTree());
            } else if ("archive".equals(action)) {
                memoryActions.add(AssistantToolText.archiveList());
            }
            return;
        }
        boolean self = "self_note".equals(name);
        if ("add".equals(action)) {
            memoryActions.add(AssistantToolText.noteAdded(self, brief(args.optString("content", ""))));
        } else if ("replace".equals(action)) {
            memoryActions.add(AssistantToolText.noteReplaced(self, brief(args.optString("old_text", "")), brief(args.optString("content", ""))));
        } else if ("remove".equals(action)) {
            memoryActions.add(AssistantToolText.noteRemoved(self, brief(args.optString("old_text", ""))));
        } else if ("list".equals(action)) {
            memoryActions.add(AssistantToolText.memoryListed());
        }
    }

    private static String brief(String s) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').trim();
        return t.length() <= 24 ? t : t.substring(0, 24) + "…";
    }
}
