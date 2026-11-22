package com.linyuan.app.groupchat;

import java.util.List;

/** 群聊消息里 @@IMG: 图片行的替换与失败计数（纯字符串，识别动作由外部注入）。 */
public final class GmImageVision {

    private GmImageVision() {
    }

    /** 识别一张图，返回描述；失败或没内容时返回 null。 */
    public interface Describer {
        String describe(String path);
    }

    public static final class Result {
        public String text;
        public int failed;
    }

    public static Result describe(String text, Describer describer) {
        Result r = new Result();
        r.text = text;
        if (text == null || !text.contains("@@IMG:")) return r;

        StringBuilder out = new StringBuilder();
        String[] lines = text.split("\n");
        int idx = 0;
        for (String line : lines) {
            String t = line.trim();
            if (!t.startsWith("@@IMG:")) {
                out.append(line).append("\n");
                continue;
            }
            String path = t.substring("@@IMG:".length()).trim();
            idx++;
            String desc = null;
            try {
                desc = describer == null ? null : describer.describe(path);
            } catch (Exception ignored) {
            }
            if (desc != null && !desc.trim().isEmpty()) {
                out.append("\n【用户发来的图片 ").append(idx).append("，图片识别模型识别出的内容：】\n")
                        .append(desc.trim()).append("\n");
            } else {
                r.failed++;
                out.append(line).append("\n");
                out.append("【这张图片这次没识别成功（识别模型请求失败），可以点下面的「重新识别」再试。】\n");
            }
        }
        r.text = out.toString().trim();
        return r;
    }

    /** 找最后一条「我」发的、带 @@IMG: 但还没有识别结果的消息下标；没有则 -1。 */
    public static int pendingVisionIndex(List<String> speakers, List<String> contents) {
        if (speakers == null || contents == null) return -1;
        int n = Math.min(speakers.size(), contents.size());
        for (int i = n - 1; i >= 0; i--) {
            if (!GmShellText.selfRole().equals(speakers.get(i))) continue;
            String c = contents.get(i) == null ? "" : contents.get(i);
            if (c.contains("@@IMG:") && !c.contains("图片识别模型识别出的内容")) return i;
        }
        return -1;
    }
}
