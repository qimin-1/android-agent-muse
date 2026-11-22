package com.linyuan.app.ai;

import com.linyuan.app.perception.MemoryDim;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** 把记忆整理模型返回的 JSON 解析成可执行的操作与实体。 */
public final class MemoryOpsParser {

    /** 记忆整理要执行的一个操作。*/
    public static final class MemoryOp {
        public String op = "";       // add / update / merge
        public long id = 0;
        public String store = "memory";
        public String category = "笔记";
        public String content = "";
    }

    /** 整理时顺便抽出的实体（人物/地点/项目/技术/失败经验）。*/
    public static final class EntityOp {
        public String name = "";
        public String type = "其他";
        public String attributes = "";
    }

    private MemoryOpsParser() { }

    public static void parse(JSONObject obj, List<MemoryOp> ops, List<EntityOp> entities) {
        JSONArray arr = obj.optJSONArray("ops");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String op = o.optString("op", "").trim().toLowerCase();
                String content = o.optString("content", "").trim();
                if (content.isEmpty()) continue;
                // 只接受 add / update / merge —— 删除能力在代码层面就不存在
                if (!"add".equals(op) && !"update".equals(op) && !"merge".equals(op)) continue;
                MemoryOp mo = new MemoryOp();
                mo.op = op;
                mo.id = o.optLong("id", 0);
                // store 归属：模型明确写了就用它；没写就按主语兜底判断 ——
                // 第一人称（I/me/my）是它自己的（self），其余算用户的（memory）。
                // 依据：13 个用户维度与 10 个自我维度里有重名（如"情感"），
                // 光看 category 分不清，主语才是可靠判据。
                String storeRaw = o.optString("store", "").trim();
                if ("self".equals(storeRaw)) {
                    mo.store = "self";
                } else if ("memory".equals(storeRaw)) {
                    mo.store = "memory";
                } else {
                    mo.store = looksFirstPerson(content) ? "self" : "memory";
                }
                String cat = o.optString("category", "").trim();
                mo.category = "self".equals(mo.store)
                        ? MemoryDim.normalizeSelf(cat)
                        : MemoryDim.normalizeUser(cat);
                mo.content = content;
                if (("update".equals(op) || "merge".equals(op)) && mo.id <= 0) continue;
                ops.add(mo);
            }
        }
        // 实体：按名字 upsert（同名覆盖），跟记忆分开存
        JSONArray ents = obj.optJSONArray("entities");
        if (ents != null) {
            for (int i = 0; i < ents.length(); i++) {
                JSONObject e = ents.optJSONObject(i);
                if (e == null) continue;
                String nm = e.optString("name", "").trim();
                if (nm.isEmpty()) continue;
                EntityOp eo = new EntityOp();
                eo.name = nm;
                String ty = e.optString("type", "").trim();
                eo.type = ty.isEmpty() ? "其他" : ty;
                Object at = e.opt("attributes");
                eo.attributes = at == null ? "" : at.toString();
                entities.add(eo);
            }
        }
    }

    /**
     * 判断一条记忆是不是"它说自己"：看开头的主语。
     * 用于模型漏填 store 时兜底 —— 第一人称（I/me/my）归 self，其余归 memory。
     */
    static boolean looksFirstPerson(String content) {
        if (content == null) return false;
        String s = content.trim().toLowerCase(java.util.Locale.ROOT);
        // 去掉常见的开场符（列表点、引号）
        while (s.length() > 0) {
            char c = s.charAt(0);
            if (c == '-' || c == '*' || c == '"' || c == '\'' || c == ' ') s = s.substring(1).trim();
            else break;
        }
        return s.startsWith("i ") || s.startsWith("i'") || s.startsWith("my ")
                || s.startsWith("me ") || s.startsWith("i,") || s.startsWith("i.")
                || s.startsWith("i'm ") || s.startsWith("i've ");
    }
}
