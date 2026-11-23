package com.linyuan.app.ui;

import android.app.Activity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.data.AppDatabase;

/** 气泡上方的折叠区：思考过程、工具调用、存入记忆、记忆回执。 */
public final class MessageSectionsView {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        void addFoldedSection(LinearLayout parent, String tag, String title, String bodyText,
                              int accentColor, int bgColor, boolean startCollapsed, boolean mono,
                              View titleRowTail);

        default void addFoldedSection(LinearLayout parent, String tag, String title, String bodyText,
                                      int accentColor, int bgColor, boolean startCollapsed, boolean mono) {
            addFoldedSection(parent, tag, title, bodyText, accentColor, bgColor, startCollapsed, mono, null);
        }

        CharSequence buildColoredToolLog(String toolLog);

        AppDatabase.MemoryItem memoryById(long id);
    }

    private MessageSectionsView() {
    }

    public static void addThinking(Host host, LinearLayout bubble, long msgId, String thinkingContent,
                                   View headerInfoCard) {
        host.addFoldedSection(bubble, "msgThink_" + msgId, com.linyuan.app.AssistantText.thinkingSection(), thinkingContent,
                host.col(R.color.accentBright), 0x0F2F6BE6, true, false, headerInfoCard);
    }

    public static void addToolLog(Host host, LinearLayout bubble, long msgId, String toolLog) {
        host.addFoldedSection(bubble, "msgTools_" + msgId,
                com.linyuan.app.core.ToolCallSummary.title(toolLog), null,
                host.col(R.color.searchAccent), 0x14E8791A, true, true);

        TextView toolsBody = bubble.findViewWithTag("sectionBody_msgTools_" + msgId);
        if (toolsBody != null) {
            toolsBody.setText(host.buildColoredToolLog(toolLog));
            toolsBody.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
            toolsBody.setClickable(true);
            toolsBody.setFocusable(true);
        }
    }

    public static void addMemoryStore(Host host, LinearLayout bubble, long msgId, String body) {
        host.addFoldedSection(bubble, "msgMemStore_" + msgId,
                com.linyuan.app.AssistantText.memoryStoreSection(body.length()), body,
                0xFF2F6BE6, 0x1A2F6BE6, true, false);
    }

    /** 解析 @@MEMUSE: 回执并渲染；返回是否真的渲染出了回执区。 */
    public static boolean addMemoryReceipt(Host host, LinearLayout bubble, long msgId, String content) {
        int muIdx = content.indexOf("@@MEMUSE:");
        if (muIdx < 0) return false;

        String muTail = content.substring(muIdx + "@@MEMUSE:".length());
        int nl = muTail.indexOf('\n');
        String countStr = (nl >= 0 ? muTail.substring(0, nl) : muTail).trim();
        String idList = (nl >= 0 ? muTail.substring(nl + 1).trim() : "");

        StringBuilder memBody = new StringBuilder();
        for (String idStr : idList.split(",")) {
            try {
                long mid = Long.parseLong(idStr.trim());
                AppDatabase.MemoryItem mi = host.memoryById(mid);
                if (mi != null) memBody.append("• ").append(mi.content).append("\n");
            } catch (Exception ignored) {
            }
        }
        if (memBody.length() == 0) return false;

        host.addFoldedSection(bubble, "msgMem_" + msgId,
                com.linyuan.app.AssistantText.memUsed(countStr), memBody.toString().trim(),
                host.col(R.color.muted), 0x0F8A8A8A, true, false);
        return true;
    }
}
