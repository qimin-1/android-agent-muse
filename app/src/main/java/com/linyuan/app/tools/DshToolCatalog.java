package com.linyuan.app.tools;

import org.json.JSONArray;
import org.json.JSONObject;

/** dsh_computer 工具 schema（V3-042 从 ToolRegistry 外提，压回 500 行以内）。 */
final class DshToolCatalog {

    private DshToolCatalog() { }

    static void addDshTool(JSONArray tools, boolean assistant) throws Exception {
            if (!assistant) {
                JSONObject dc = new JSONObject();
                dc.put("name", ToolRegistry.DSH_TOOL);
                dc.put("description", "Talk to the laptop's dsh agent paired with this phone. "
                        + "action=send_task: dispatch a task that runs on the computer (files, folders, shell, code, installs, or changing dsh itself). "
                        + "It returns immediately and a live task card is inserted into this conversation; the result arrives later. "
                        + "NEVER pretend you did the computer work yourself. "
                        + "action=status: pairing/connection state. "
                        + "action=task_status: read the latest task in this conversation (or a request_id) — use this when the user asks about progress or the result. "
                        + "action=cancel_task: cancel a running task. "
                        + "action=laptop_status: the laptop agent's current model, thinking effort, expert role, plugin count and bound session. "
                        + "action=laptop_models: list every model and its thinking-effort levels available on the laptop. "
                        + "action=laptop_set_model: switch the laptop session bound to this conversation to another model; pass provider/model and optionally reasoning_effort. "
                        + "action=laptop_presets: list the laptop's expert-role presets (agent presets). "
                        + "action=laptop_set_preset: choose the expert role used by newly created laptop sessions; pass preset. "
                        + "action=laptop_plugins: list laptop plugins (read-only). "
                        + "action=laptop_settings: list laptop settings namespaces (read-only; to change one, send a task to the laptop agent). "
                        + "Use send_task whenever the user asks for something to be done on the computer/server/laptop. "
                        + "Risky operations are approved only on this phone via a popup/notification.");
                JSONObject dcProps = new JSONObject();
                dcProps.put("action", new JSONObject().put("type", "string").put("enum", new JSONArray()
                        .put("send_task").put("status").put("task_status").put("cancel_task")
                        .put("laptop_status").put("laptop_models").put("laptop_set_model")
                        .put("laptop_presets").put("laptop_set_preset")
                        .put("laptop_plugins").put("laptop_settings")));
                dcProps.put("title", new JSONObject().put("type", "string")
                        .put("description", "Short task title (for the card); optional, derived from the task text"));
                dcProps.put("task", new JSONObject().put("type", "string")
                        .put("description", "Full instruction for the computer agent, in the user's own words plus any details it needs"));
                dcProps.put("request_id", new JSONObject().put("type", "string")
                        .put("description", "For task_status/cancel_task: the task request id; omit for the latest task in this conversation"));
                dcProps.put("provider", new JSONObject().put("type", "string")
                        .put("description", "For laptop_set_model: provider id from laptop_models"));
                dcProps.put("model", new JSONObject().put("type", "string")
                        .put("description", "For laptop_set_model: model id from laptop_models"));
                dcProps.put("reasoning_effort", new JSONObject().put("type", "string")
                        .put("description", "For laptop_set_model: optional thinking level id (e.g. off/low/medium/high) from laptop_models"));
                dcProps.put("preset", new JSONObject().put("type", "string")
                        .put("description", "For laptop_set_preset: preset id from laptop_presets"));
                dc.put("parameters", new JSONObject().put("type", "object").put("properties", dcProps)
                        .put("required", new JSONArray().put("action")));
                tools.put(new JSONObject().put("type", "function").put("function", dc));
            }
    }
}