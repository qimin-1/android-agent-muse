package com.linyuan.app.ai;

/** 上游能力兼容与自我纠正的诊断文案：stream_options/tools 降级、撤工具重问、只说不做与退化重复。 */
public final class UpstreamCompatText {

    private UpstreamCompatText() { }

    public static String forgedLinesCleared() {
        return "最终答复里仍有伪造工具记录行 → 已清除";
    }

    public static String noContentFallback() {
        return "轮数用光仍无正文 → 撤掉工具带资料再要一次结论";
    }

    public static String retryWithoutToolsFailed(String msg) {
        return "撤工具重问失败: " + msg;
    }

    public static String streamOptionsRejected(String err) {
        return "上游拒绝 stream_options，摘掉后重发: " + err;
    }

    public static String relayStreamOptionsRejected(int code) {
        return "中转不接受 stream_options，摘掉重试（用量回退为估算）: HTTP " + code;
    }

    public static String toolsRejected(int code) {
        return "端点拒绝 tools 参数，本轮降级为纯对话: HTTP " + code;
    }

    public static String lazyNudge(int round, String snippet) {
        return "检测到『只说不做』(非流式，第 " + round + " 次)，追加执行提醒: " + snippet;
    }

    public static String groupRepeat(int count, String sample) {
        return "检测到退化重复：" + count + " 次 × " + sample;
    }
}
