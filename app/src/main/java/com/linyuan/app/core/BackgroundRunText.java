package com.linyuan.app.core;

/** 后台运行相关提示：唤醒锁、后台任务丢弃与模型预热。 */
public final class BackgroundRunText {

    private BackgroundRunText() { }

    public static String wakeLockAcquired() {
        return "已申请唤醒锁（熄屏/退后台时主对话继续生成）";
    }

    public static String wakeLockFailed(String message) {
        return "申请唤醒锁失败: " + message;
    }

    public static String wakeLockReleased() {
        return "已释放唤醒锁";
    }

    public static String taskDropped(String message) {
        return "后台任务在 Activity 销毁后到达，已丢弃: " + message;
    }

    public static String prewarmDone(long elapsedMs) {
        return "模型预热完成 " + elapsedMs + "ms";
    }

    public static String prewarmFailed(Throwable error) {
        return "模型预热失败（不影响功能，届时再加载）: " + error;
    }
}