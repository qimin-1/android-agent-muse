package com.linyuan.app.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 助手面板消息的存取格式：把 thinking / 工具日志 / 记忆日志 / 图片 / 文档等
 * 旁路内容编码进一条 stored 字符串，再解析回来。
 *
 * 以前这两个方向各写在面板里，图片只解析第一条，导致存两条图片时第二条会漏进正文。
 * 这里双向都按「同一标记可以出现多次」处理，并用单元测试锁住往返一致。
 */
public final class AssistantStoredText {

    private static final String THINKING = "@@THINKING:";
    private static final String TOOLS = "@@TOOLS:";
    private static final String MEMORY = "@@MEMORY:";
    private static final String MEMUSE = "@@MEMUSE:";
    private static final String DOC = "@@DOC:";
    private static final String IMG = "@@IMG:";
    private static final String ERR = "@@ERR:";

    private AssistantStoredText() {
    }

    public static final class Parts {
        public String text = "";
        public String thinking = null;
        public String toolLog = null;
        public String memoryLog = null;
        public String memUse = null;
        public String docBody = null;
        public final List<String> imgPaths = new ArrayList<>();
    }

    /** 编码：正文在前，其余按固定顺序追加，每项占一段。 */
    public static String encode(String text, String docBody, List<String> imgPaths,
                                String thinking, String toolLog, String memoryLog, String memUse) {
        StringBuilder sb = new StringBuilder(text == null ? "" : text);
        if (docBody != null) sb.append("\n").append(DOC).append(docBody);
        if (imgPaths != null) {
            for (String p : imgPaths) {
                if (p == null || p.trim().isEmpty()) continue;
                sb.append("\n").append(IMG).append(p);
            }
        }
        if (notBlank(thinking)) sb.append("\n").append(THINKING).append(thinking);
        if (notBlank(toolLog)) sb.append("\n").append(TOOLS).append(toolLog);
        if (notBlank(memoryLog)) sb.append("\n").append(MEMORY).append(memoryLog);
        if (notBlank(memUse)) sb.append("\n").append(MEMUSE).append(memUse);
        return sb.toString();
    }

    /** 解码：把各段摘出来，剩下的就是给用户看的正文。 */
    public static Parts decode(String stored) {
        Parts p = new Parts();
        String s = stored == null ? "" : stored;

        s = takeBlock(s, THINKING, v -> p.thinking = v);
        s = takeBlock(s, TOOLS, v -> p.toolLog = v);
        s = takeBlock(s, MEMORY, v -> p.memoryLog = v);
        s = takeLine(s, MEMUSE, v -> p.memUse = v);
        s = takeBlock(s, DOC, v -> p.docBody = v);

        // 图片可以有多条：反复摘到没有为止
        while (true) {
            final String[] captured = new String[1];
            String next = takeLine(s, IMG, v -> captured[0] = v);
            if (captured[0] == null) break;
            p.imgPaths.add(captured[0]);
            s = next;
        }

        int ei = s.indexOf(ERR);
        if (ei >= 0) {
            int nl = s.indexOf('\n', ei);
            s = s.substring(0, ei) + (nl < 0 ? "" : s.substring(nl));
        }
        p.text = s.trim();
        return p;
    }

    /** 段落到下一个 "@@" 或结尾为止（thinking / tools / memory / doc 用）。 */
    private static String takeBlock(String s, String marker, java.util.function.Consumer<String> sink) {
        int i = s.indexOf(marker);
        if (i < 0) return s;
        int next = s.indexOf("@@", i + marker.length());
        String value = (next < 0 ? s.substring(i + marker.length())
                : s.substring(i + marker.length(), next)).trim();
        sink.accept(value);
        return s.substring(0, i) + (next < 0 ? "" : s.substring(next));
    }

    /** 单行值：到换行、下一个 "@@" 或结尾为止（memuse / img 用）。 */
    private static String takeLine(String s, String marker, java.util.function.Consumer<String> sink) {
        int i = s.indexOf(marker);
        if (i < 0) return s;
        int next = s.indexOf("@@", i + marker.length());
        if (next < 0) next = s.length();
        int nl = s.indexOf('\n', i);
        if (nl >= 0 && nl < next) next = nl;
        sink.accept(s.substring(i + marker.length(), next).trim());
        return s.substring(0, i) + (next < s.length() ? s.substring(next) : "");
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }
}
