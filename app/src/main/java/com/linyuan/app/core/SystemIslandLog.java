package com.linyuan.app.core;

/**
 * 灵动岛挂载链路的诊断日志（r548 收口）。
 *
 * <p>这一层没有可直接断言的 UI：挂载依赖 WindowManager、挖孔几何与无障碍服务，排查时只能靠
 * tag 为 `VC_ISLAND` 的这些句子。文案改动要同步真机 `adb logcat` 检索习惯。
 */
public final class SystemIslandLog {

    private SystemIslandLog() {
    }

    public static String removedRewarn() {
        return "岛被摘掉 → 立即重挂";
    }

    public static String immediateRewarnFailed(Throwable t) {
        return "即时重挂失败: " + t;
    }

    public static String mountFailed(Throwable t) {
        return "挂载失败: " + t;
    }

    public static String windowGoneCleanup() {
        return "岛窗口已不在屏幕上，清理后重挂";
    }

    public static String mountStart(int type) {
        return "开始挂载：类型=" + type;
    }

    public static String mounted(int capH, int holeH, int padPx, int y) {
        return "系统灵动岛已挂载：胶囊高 " + capH + "px（孔高 "
                + holeH + "px + 上下各 " + padPx + "px），窗口 y=" + y + "px"
                + "，类型=纯显示浮窗(不吃触摸)";
    }

    public static String cameraCenter(int camCy, int holeH, int capH, int y) {
        return "摄像头开孔圆心 y=" + camCy + "px、孔高 " + holeH
                + "px → 胶囊高 " + capH + "px，窗口 y=" + y + "px";
    }

    public static String noCameraCenter() {
        return "拿不到开孔圆心，胶囊顶格显示（y=0）";
    }

    public static String cutoutLobes(int holeW, int gapW, int l0, int l1, int l2) {
        return "按挖孔开缝：孔宽 " + holeW
                + "px → 缝宽 " + gapW + "px，瓣宽 桌面" + l0
                + "/通话待命" + l1 + "/干活" + l2 + "px";
    }

    public static String noCutoutGeometry() {
        return "没有挖孔几何，灵动岛按整块胶囊显示";
    }

    public static String typeSwitch(boolean touchable, boolean curAcc) {
        return "窗口类型需切换（可点=" + touchable
                + "）→ 重挂：当前" + (curAcc ? "无障碍浮窗" : "普通浮窗");
    }

    public static String switchTouchFailed(Throwable t) {
        return "切换可触摸失败: " + t;
    }

    public static String callStickyFailed(Throwable t) {
        return "进入通话常驻态失败: " + t;
    }

    public static String desktopPersistFailed(Throwable t) {
        return "桌面常驻切换失败: " + t;
    }

    public static String operatorPaused(int n) {
        return n > 0 ? "已暂停屏幕操作员" : "现在没有屏幕操作员在跑";
    }

    public static String tripleTap(String msg) {
        return "三连点：" + msg;
    }

    public static String watchdogMissing(boolean present) {
        return "看门狗：岛不在屏幕上（island="
                + (present ? "有" : "null") + "）→ 重挂";
    }

    public static String watchdogFailed(Throwable t) {
        return "看门狗重挂失败: " + t;
    }

    public static String accessibilityMissing() {
        return "无障碍服务未连接 → 桌面常驻岛只能显示、双击无效。"
                + "请到 设置→手机感知→无障碍设置 打开本应用的无障碍服务。"
                + "（ColorOS 会在 App 更新/重装后撤销该授权，需重新打开）";
    }

    public static String accessibilityReady(boolean upgraded, boolean touchable) {
        return "借无障碍就绪重挂/升级窗口（当前"
                + (upgraded ? "无障碍浮窗" : "普通浮窗") + "，期望可点=" + touchable + "）";
    }

    public static String rewarnFailed(Throwable t) {
        return "岛重挂失败: " + t;
    }

    public static String seamAlignFailed(Throwable t) {
        return "中缝对位失败: " + t;
    }
}