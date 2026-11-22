package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 群聊里的纯文本/展示辅助：拼名字、渲染提案、判断退化、思考档位名。 */
final class GmText {

    private GmText() { }

    static String joinNames(List<String> names, int max) {
        if (names == null || names.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (String s : names) {
            if (n >= max) break;
            if (sb.length() > 0) sb.append("、");
            sb.append(s);
            n++;
        }
        if (names.size() > max) sb.append("…等 ").append(names.size()).append(" 人");
        return sb.toString();
    }

    /** 工具调用行：参数摘要为空时不带括号。 */
    static String toolCallLine(String name, String argSummary) {
        return "调用 " + name
                + (argSummary != null && !argSummary.isEmpty() ? "（" + argSummary + "）" : "");
    }

    /** 工具返回行：结果摘要为空时不带冒号。 */
    static String toolResultLine(String name, String resultSummary) {
        return "✅ " + name + " 返回"
                + (resultSummary != null && !resultSummary.isEmpty() ? "：" + resultSummary : "");
    }

    static String describeProposal(AppDatabase.GmAdminProposal p) {
        try {
            if ("add_member".equals(p.kind)) {
                org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
                if (arr.length() == 0) return "（空）";

                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    if (i > 0) sb.append("\n");
                    sb.append("添加角色：").append(o.optString("name"))
                            .append(o.optBoolean("fromLibrary") ? "（来自角色库）" : "（自定义）")
                            .append("\n  定位：").append(o.optString("roleDesc"));
                }
                return sb.length() == 0 ? "（空）" : sb.toString();
            }
            if ("remove_member".equals(p.kind)) {
                org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    if (i > 0) sb.append("\n");
                    sb.append("移除角色：").append(o.optString("name"))
                            .append("（历史发言保留，角色库不受影响）");
                }
                return sb.length() == 0 ? "（空）" : sb.toString();
            }
            if ("order".equals(p.kind)) {
                org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < arr.length(); i++) {
                    if (i > 0) sb.append(" → ");
                    sb.append(arr.getString(i));
                }
                return sb.length() == 0 ? "（空）" : sb.toString();
            } else {

                org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < arr.length(); i++) {
                    if (i > 0) sb.append("\n  ");
                    org.json.JSONObject o = arr.getJSONObject(i);
                    sb.append(o.optString("name")).append("：")
                            .append(o.optString("label")).append(" → ")
                            .append(proposalValueForDisplay(o.optString("field"), o.optString("value")));
                }
                return sb.length() == 0 ? "（空）" : sb.toString();
            }
        } catch (Exception e) {
            return "（解析失败：" + e.getMessage() + "）";
        }
    }

    static String proposalValueForDisplay(String field, String value) {
        if (value == null) return "";
        if (!"provider".equals(field)) return value;
        String[] parts = value.split("\\|");
        StringBuilder sb = new StringBuilder(parts.length == 0 ? "" : parts[0]);
        if (parts.length >= 2) {
            sb.append("｜密钥 ").append(AiClient.maskKey(parts[1]));
        }
        if (parts.length >= 3 && !parts[2].trim().isEmpty()) {
            sb.append("｜模型 ").append(parts[2].trim());
        }
        return sb.toString();
    }

    static boolean isLikelyDegenerate(String body) {
        if (body == null || body.length() < 3000) return false;

        int mid = body.length() / 2;
        String sample = body.substring(Math.max(0, mid - 100), Math.min(body.length(), mid + 100));
        int c = 0, from = 0;
        while (true) {
            int i = body.indexOf(sample, from);
            if (i < 0) break;
            ++c;
            from = i + sample.length();
            if (c >= 5) return true;
        }
        return false;
    }

    static String fmtTokens(long n) {
        if (n < 1000) return String.valueOf(n);
        if (n < 1_000_000L) return String.format(java.util.Locale.CHINA, "%.1fk", n / 1000.0);
        return String.format(java.util.Locale.CHINA, "%.2fM", n / 1_000_000.0);
    }

    /** 落库的单条发言：正文（空则标注不发言）+ 思考 + 工具日志 + 确认标记。 */
    static String storedContent(String speech, String thought, String toolLog, boolean finalConfirmed) {
        boolean spoke = speech != null && !speech.trim().isEmpty();
        StringBuilder sb = new StringBuilder();
        sb.append(spoke ? speech.trim() : "（本轮不发言）");
        if (thought != null && !thought.trim().isEmpty()) {
            sb.append("\n@@THINKING:").append(thought.trim());
        }
        if (toolLog != null && !toolLog.trim().isEmpty()) {
            sb.append("\n@@TOOLS:").append(toolLog.trim());
        }
        if (finalConfirmed) {
            sb.append("\n@@CONFIRM:1");
        }
        return sb.toString();
    }

    static String exportKindTagText(String modelName) {
        String mn = modelName == null ? "" : modelName.trim();
        if ("全量对话原文".equals(mn)) return "\ud83d\udde8 全部对话原文";
        return "\ud83e\udd16 大模型提炼的实施方案";
    }

    /** 返回 {背景色, 前景色}；背景用固定灰，前景取主题 accent 需外部传入。 */
    static int[] exportKindTagStyle(String modelName, int accentColor, int onAccentColor) {
        String mn = modelName == null ? "" : modelName.trim();
        if ("全量对话原文".equals(mn)) return new int[]{0xFF5A6472, 0xFFFFFFFF};
        return new int[]{accentColor, onAccentColor};
    }

    static String thinkNameOf(int level, AppSettings st) {
        int v;
        if (level >= 0) {
            v = ReasoningNegotiator.clampLevel(level);
        } else if (st != null && !st.enableThinking) {
            v = ReasoningNegotiator.LEVEL_OFF;
        } else {
            v = (st != null && st.enableDeepThinking)
                    ? ReasoningNegotiator.LEVEL_HIGH : ReasoningNegotiator.LEVEL_MEDIUM;
        }
        String[] names = ReasoningNegotiator.levelNames();
        return names[Math.max(0, Math.min(names.length - 1, v))];
    }
}
