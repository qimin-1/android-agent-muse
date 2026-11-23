package com.linyuan.app.data;

import com.linyuan.app.ui.SubAgentLog;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.ai.ScreenAgentPrompt;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class SubAgentStore {

    public static final String PREFS = "assistant_panel";
    public static final String DEFAULT_TOOLS = "web_search,fetch_url";

    private static final String KEY_PREFIX = "subagents_";

    public static class Sub {
        public String id = "";
        public String name = "";
        public String purpose = "";
        public String baseUrl = "";
        public String apiKey = "";
        public String model = "";
        public int thinkLevel = -1;
        public int ctxTokens = 0;
        public String prompt = "";
        public String tools = "";
        public boolean fixed = false;
        public int promptVersion = 0;
        public boolean promptCustom = false;
        public String promptAppend = "";

        public boolean usable() {
            return notBlank(name) && notBlank(model) && notBlank(baseUrl);
        }

        public List<String> toolList() {
            List<String> out = new ArrayList<>();
            if (tools == null) return out;
            for (String s : tools.split(",")) {
                String t = s.trim();
                if (!t.isEmpty() && !out.contains(t)) out.add(t);
            }
            return out;
        }

        public void setTools(List<String> list) {
            StringBuilder sb = new StringBuilder();
            if (list != null) for (String t : list) {
                if (t == null || t.trim().isEmpty()) continue;
                if (sb.length() > 0) sb.append(",");
                sb.append(t.trim());
            }
            tools = sb.toString();
        }

        /** 实际生效的工作要求 = 正文 + 用户追加段。
         *  分开存是为了让"代码那份"和"用户那份"各有归属：
         *  代码升级只动正文，用户追加的内容永远不被覆盖。*/
        public String effectivePrompt() {
            String base = prompt == null ? "" : prompt.trim();
            String add = promptAppend == null ? "" : promptAppend.trim();
            if (add.isEmpty()) return base;
            if (base.isEmpty()) return add;
            return base + "\n\n[Additional requirements from the user (same force as the text above; on conflict, these win)]\n" + add;
        }

        String summary() {
            StringBuilder sb = new StringBuilder();
            if (notBlank(model)) sb.append(model.trim());
            if (thinkLevel >= 0) {
                if (sb.length() > 0) sb.append("　·　");
                int lv = ReasoningNegotiator.clampLevel(thinkLevel);
                String[] names = ReasoningNegotiator.levelNames();
                sb.append(lv < names.length ? names[lv] : SubAgentStoreText.levelFallback(lv));
            }
            return sb.toString();
        }

        private static boolean notBlank(String s) {
            return s != null && !s.trim().isEmpty();
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static List<String> subList(String csv) {
        List<String> out = new ArrayList<>();
        if (csv == null) return out;
        for (String s : csv.split(",")) {
            String t = s.trim();
            if (!t.isEmpty() && !out.contains(t)) out.add(t);
        }
        return out;
    }

    private static String key(String agentId) {
        return KEY_PREFIX + (agentId == null || agentId.isEmpty() ? "main" : agentId);
    }

    public static List<Sub> list(Context c, String agentId) {
        List<Sub> out = new ArrayList<>();
        String raw = prefs(c).getString(key(agentId), "");
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Sub s = new Sub();
                s.id = o.optString("id", "");
                s.name = o.optString("name", "");
                s.purpose = o.optString("purpose", "");
                s.baseUrl = o.optString("baseUrl", "");
                s.apiKey = o.optString("apiKey", "");
                s.model = o.optString("model", "");
                s.thinkLevel = o.optInt("thinkLevel", -1);
                s.ctxTokens = o.optInt("ctxTokens", 0);
                s.prompt = o.optString("prompt", "");
                s.tools = o.optString("tools", "");
                s.fixed = o.optBoolean("fixed", false);
                s.promptVersion = o.optInt("promptVersion", 0);
                s.promptCustom = o.optBoolean("promptCustom", false);
                s.promptAppend = o.optString("promptAppend", "");
                if (!s.id.isEmpty()) out.add(s);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_SUBAGENT", SubAgentStoreText.configReadFailed(e.getMessage()));
        }
        return out;
    }

    public static Sub byId(Context c, String agentId, String id) {
        if (id == null) return null;
        for (Sub s : list(c, agentId)) if (id.equals(s.id)) return s;
        return null;
    }

    public static Sub byName(Context c, String agentId, String name) {
        if (name == null) return null;
        String want = name.trim();
        for (Sub s : list(c, agentId)) {
            if (want.equalsIgnoreCase(s.name == null ? "" : s.name.trim())) return s;
        }
        return null;
    }

    public static void save(Context c, String agentId, Sub s) {
        if (s == null) return;
        if (s.id == null || s.id.trim().isEmpty()) {
            s.id = UUID.randomUUID().toString().replace("-", "");
        }
        List<Sub> all = list(c, agentId);
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(s.id)) { all.set(i, s); replaced = true; break; }
        }
        if (!replaced) all.add(s);
        write(c, agentId, all);
    }

    public static final String SCREEN_AGENT_ID = "builtin_screen_operator";

    static final String SCREEN_AGENT_TOOLS =
            "accessibility,tap_script,take_screenshot,open_app,app_control,"
                    + "browser_open,browser_search,browser_read,browser_click,browser_links,"
                    + "browser_type,browser_back,browser_close,get_device_status";

    static final String SCREEN_AGENT_PURPOSE =
            "Operates the phone screen via accessibility: tapping buttons, filling input fields, paging, shopping and price comparison, getting things done inside other apps";

    static final int SCREEN_AGENT_THINK = -1;

    static final int SCREEN_AGENT_CTX = 1000000;

    static final int SCREEN_PROMPT_VERSION = 4;

    public static String builtinScreenPrompt() {
        return ScreenAgentPrompt.text();
    }

    public static void ensureBuiltins(Context c, String agentId) {
        try {
            android.content.SharedPreferences pp =
                    c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String pm = pp.getString("model", "");
            String pb = pp.getString("baseUrl", "");
            String pk = pp.getString("apiKey", "");
            Sub exist = byId(c, agentId, SCREEN_AGENT_ID);
            if (exist != null) {
                syncBuiltin(c, agentId, exist, pm, pb, pk);
                return;
            }
            createBuiltin(c, agentId, pm, pb, pk);
        } catch (Throwable t) {
            android.util.Log.w("VC_SUBAGENT", SubAgentStoreText.builtinFailed(t.getMessage()));
        }
    }

    /** 已存在的内置体：模型空白时回填全局设置，提示词无条件对齐，用户字段仅在非法时兜底。 */
    private static void syncBuiltin(Context c, String agentId, Sub exist,
                                    String pm, String pb, String pk) {
        boolean changed = false;
        boolean blank = exist.model == null || exist.model.trim().isEmpty()
                || exist.baseUrl == null || exist.baseUrl.trim().isEmpty();
        if (blank && pm != null && !pm.trim().isEmpty()) {
            exist.model = pm.trim();
            exist.baseUrl = pb == null ? "" : pb.trim();
            exist.apiKey = pk == null ? "" : pk.trim();
            changed = true;
        }

        // 提示词是代码唯一拥有的那一份：每次启动跟内置原文对齐，不一致就换回来。
        // 用户改不了它也删不了它（UI 只读 + 主助手侧拦截），只能往 promptAppend 里追加，
        // 所以这里无条件对齐是安全的。不用版本号判断 —— 版本号对上了但正文漂了
        //（比如保存时被 trim 吃掉一个字符）那种情况靠版本号看不出来。
        String latest = ScreenAgentPrompt.text();
        if (!latest.equals(exist.prompt)) {
            exist.prompt = latest;
            changed = true;
            android.util.Log.i("VC_SUBAGENT",
                    SubAgentStoreText.promptSynced(SCREEN_PROMPT_VERSION));
        }
        if (exist.promptCustom) { exist.promptCustom = false; changed = true; }
        if (exist.promptVersion != SCREEN_PROMPT_VERSION) {
            exist.promptVersion = SCREEN_PROMPT_VERSION;
            changed = true;
        }

        // 其余是用户的东西（用途/工具/上下文）：一律不覆盖 ——
        // 覆盖就等于每次开机把用户自己调好的设置抹掉。只在字段不合法时才兜底。
        if (exist.purpose == null || exist.purpose.trim().isEmpty()) {
            exist.purpose = SCREEN_AGENT_PURPOSE;
            changed = true;
        }
        // 工具不补：空 = 用户故意清空，塞回去等于不尊重他的选择。
        if (exist.ctxTokens <= 0) {
            exist.ctxTokens = SCREEN_AGENT_CTX;
            changed = true;
        }
        if (exist.promptAppend == null) {
            exist.promptAppend = "";
            changed = true;
        }
        if (changed) save(c, agentId, exist);
    }

    /** 首次运行：按内置常量造出「屏幕操作员」，模型三项取全局设置。 */
    private static void createBuiltin(Context c, String agentId, String pm, String pb, String pk) {
        Sub s = new Sub();
        s.id = SCREEN_AGENT_ID;
        s.name = "屏幕操作员";
        s.purpose = SCREEN_AGENT_PURPOSE;
        s.prompt = ScreenAgentPrompt.text();
        s.tools = SCREEN_AGENT_TOOLS;
        s.fixed = true;
        s.promptVersion = SCREEN_PROMPT_VERSION;
        s.ctxTokens = SCREEN_AGENT_CTX;
        s.thinkLevel = SCREEN_AGENT_THINK;
        s.model = pm == null ? "" : pm.trim();
        s.baseUrl = pb == null ? "" : pb.trim();
        s.apiKey = pk == null ? "" : pk.trim();
        save(c, agentId, s);
        android.util.Log.i("VC_SUBAGENT", SubAgentStoreText.builtinCreated(s.name));
    }

    public static void delete(Context c, String agentId, String id) {
        List<Sub> all = list(c, agentId);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(id)) { all.remove(i); break; }
        }
        write(c, agentId, all);
        SubAgentLog.clear(c, id);
    }

    private static void write(Context c, String agentId, List<Sub> all) {
        JSONArray arr = new JSONArray();
        try {
            for (Sub s : all) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("name", s.name);
                o.put("purpose", s.purpose);
                o.put("baseUrl", s.baseUrl);
                o.put("apiKey", s.apiKey);
                o.put("model", s.model);
                o.put("thinkLevel", s.thinkLevel);
                o.put("ctxTokens", s.ctxTokens);
                o.put("prompt", s.prompt);
                o.put("tools", s.tools == null ? "" : s.tools);
                o.put("fixed", s.fixed);
                o.put("promptVersion", s.promptVersion);
                o.put("promptCustom", s.promptCustom);
                o.put("promptAppend", s.promptAppend == null ? "" : s.promptAppend);
                arr.put(o);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_SUBAGENT", SubAgentStoreText.configWriteFailed(e.getMessage()));
        }
        prefs(c).edit().putString(key(agentId), arr.toString()).apply();
    }
}
