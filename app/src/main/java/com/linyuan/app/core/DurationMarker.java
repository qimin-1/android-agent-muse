package com.linyuan.app.core;

/**
 * 语音消息的时长标记 `@@DUR:<毫秒>`：发送前要从正文里剔掉，渲染时又要读回来。
 *
 * 之前「剔掉」用正则、「读回」用手写 substring，两处各写一遍，标记格式一改就得改两个地方。
 */
public final class DurationMarker {

    private static final String MARKER = "@@DUR:";

    private DurationMarker() {
    }

    /** 去掉 `@@DUR:` 这一行（含前面的换行），其余内容原样保留。 */
    public static String strip(String content) {
        if (content == null || !content.contains(MARKER)) return content;
        StringBuilder out = new StringBuilder();
        String[] lines = content.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().startsWith(MARKER)) continue;
            if (out.length() > 0) out.append("\n");
            out.append(lines[i]);
        }
        return out.toString();
    }

    /** 读时长（毫秒）；没有标记或解析不出来返回 0。 */
    public static long durationMs(String content) {
        if (content == null) return 0L;
        int idx = content.indexOf(MARKER);
        if (idx < 0) return 0L;
        String after = content.substring(idx + MARKER.length()).trim();
        int nl = after.indexOf('\n');
        String value = (nl >= 0 ? after.substring(0, nl) : after).trim();
        try {
            return Long.parseLong(value);
        } catch (Exception e) {
            return 0L;
        }
    }
}
