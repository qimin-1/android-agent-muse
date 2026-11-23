package com.linyuan.app.data;

/**
 * 对话压缩的四条日志（r597 收口）：开始、空结果、完成、异常。
 *
 * <p>转写行里的「用户/AI」是角色标签数据，不在此处。
 */
public final class CompactorText {

    private CompactorText() {
    }

    public static String started(int tokens, long uptoId) {
        return "开始压缩：新增老消息约 " + tokens + " token（断点 upto=" + uptoId + "）";
    }

    public static String emptyResult() {
        return "压缩失败（空结果），保留原样";
    }

    public static String finished(int chars, long cutId) {
        return "压缩完成，摘要 " + chars + " 字，断点推进到 " + cutId;
    }

    public static String failed() {
        return "压缩异常：";
    }
}