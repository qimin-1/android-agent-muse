package com.linyuan.app.tools;

/**
 * 生图工具的回执、参数校验与两个型号说明（r588 收口）。
 *
 * <p>「生图失败：」与「未知原因」必须成对出现，收成一个 `failed(String)`；
 * 型号说明与并发提示是 listModels 返回给模型的字段值。
 */
public final class ImageToolText {

    private ImageToolText() {
    }

    public static String promptRequired() {
        return "prompt 是必填：写清楚要画什么";
    }

    public static String poolEmpty() {
        return "生图密钥池为空，检查 AppSettings.BUILTIN_IMAGE_KEY_POOL";
    }

    public static String unknownReason() {
        return "未知原因";
    }

    public static String failed(String cause) {
        return "生图失败：" + cause;
    }

    public static String timeout(String message) {
        return "超时或中断：" + message;
    }

    public static String responseNote() {
        return "图片已生成，会显示在这条回复里（在「工具调用」下面新增的「图片生成」一栏），"
                + "同时自动存进「画廊」（主对话输入框 ＋ 面板第二页的「画廊」可看全部历史、保存到相册、看参数）。"
                + "请用一两句话说说你画了什么、为什么这么设计，不要重复列出图片路径。";
    }

    public static String modelProNote() {
        return "高版本，质量更好（约 9 秒）—— **默认首选**";
    }

    public static String modelFastNote() {
        return "低版本，快一点（约 8 秒）—— 只在用户要「快」时用";
    }

    public static String countPerRequestHint() {
        return "每次请求只能出 1 张（上游限制），要 N 张由系统自动并发多次调用，"
                + "你只要在 generate_image 里填 count 即可";
    }
}