package com.linyuan.app.data;

/**
 * 子智能体配置仓库（SubAgentStore）的档位兜底与读写日志（r599 收口）。
 *
 * <p>内置体名字「屏幕操作员」是种子数据，只在 {@link SubAgentStore} 里保留。
 */
public final class SubAgentStoreText {

    private SubAgentStoreText() {
    }

    public static String levelFallback(int level) {
        return "档位 " + level;
    }

    public static String configReadFailed(String message) {
        return "子智能体配置读不出来，当成还没有: " + message;
    }

    public static String builtinFailed(String message) {
        return "内置子智能体失败: " + message;
    }

    public static String promptSynced(int version) {
        return "屏幕操作员提示词已同步到 v" + version;
    }

    public static String builtinCreated(String name) {
        return "已内置固定子智能体：" + name;
    }

    public static String configWriteFailed(String message) {
        return "子智能体配置写不进去: " + message;
    }
}