package com.linyuan.app.tools;

/**
 * web_search / fetch_url 的参数校验与兜底值（r599 收口）。
 *
 * <p>返回给模型的 note（发布时间说明）属于工具协议，留在 {@link WebToolHandler}。
 */
public final class WebToolText {

    private WebToolText() {
    }

    public static String queryRequired() {
        return "query 不能为空";
    }

    public static String urlRequired() {
        return "url 不能为空";
    }

    public static String unknownTool() {
        return "未知工具";
    }

    public static String unknownDate() {
        return "未知";
    }
}