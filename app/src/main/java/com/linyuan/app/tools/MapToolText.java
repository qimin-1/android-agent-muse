package com.linyuan.app.tools;

/**
 * 内置地图工具的结果文案（r532 收口）。
 *
 * <p>打开/搜索/图层/定位/路线导航/天气/停止/关闭八类工具返回给模型的固定文本；
 * 与地图面板自身的画布文案（ui/MapText）分开，改字必须同步改测试。
 */
public final class MapToolText {

    private MapToolText() {
    }

    public static String unknownTool() {
        return "未知地图工具";
    }

    // ==== 定位 / 打开 ====

    public static String locateTimeout() {
        return "定位超时（20 秒没结果）";
    }

    public static String pointLabel() {
        return "纬度,经度";
    }

    public static String markedCenter(String center) {
        return "已在内置地图上标出 " + center;
    }

    public static String placeTimeout(String center) {
        return "找「" + center + "」超时了";
    }

    public static String shownToUser() {
        return "地图已显示给用户";
    }

    public static String openNote() {
        return "已在内置地图上显示这个位置，用户能直接看到。";
    }

    // ==== 搜索 ====

    public static String queryRequired() {
        return "query 不能为空";
    }

    public static String nearbyNeedsPermission() {
        return "搜附近需要定位权限，还没有。"
                + "已在屏幕上发起申请，用户点「允许」后再试。";
    }

    public static String nearbyLocateTimeout() {
        return "定位超时，没法确定「附近」的中心点";
    }

    public static String locateParseFailed(Throwable t) {
        return "定位结果解析失败：" + t;
    }

    public static String searchTimeout() {
        return "搜索超时（20 秒没结果）";
    }

    // ==== 图层 ====

    public static String layerInvalid() {
        return "layer 只能是 traffic（路况）或 satellite（卫星图）";
    }

    public static String trafficOnNote() {
        return "已在地图上打开实时路况（红线=堵、黄=缓行、绿=畅通）。";
    }

    public static String trafficOffNote() {
        return "已关闭实时路况。";
    }

    public static String satelliteOnNote() {
        return "已切换到卫星影像图。";
    }

    public static String satelliteOffNote() {
        return "已切回普通地图。";
    }

    // ==== 路线 / 导航 ====

    public static String destinationRequired() {
        return "to 不能为空（目的地）";
    }

    public static String fromNotFound(String from) {
        return "找不到起点「" + from + "」";
    }

    public static String routeNeedsPermission() {
        return "还没有定位权限，没法确定出发点。"
                + "已在屏幕上发起申请，用户点「允许」后再试；或者让用户直接说从哪儿出发。";
    }

    public static String routeLocateTimeout() {
        return "定位出发位置超时，没法开始规划";
    }

    public static String toNotFound(String to) {
        return "找不到目的地「" + to + "」";
    }

    public static String routeTimeout() {
        return "算路超时（30 秒没结果）";
    }

    // ==== 天气 ====

    public static String weatherTimeout() {
        return "天气查询超时（25 秒没结果）";
    }

    // ==== 停止 / 关闭 ====

    public static String notNavigating() {
        return "当前没有在内置地图里导航";
    }

    public static String stopNaviLabel() {
        return "已结束导航";
    }

    public static String naviStopped() {
        return "已结束内置地图的导航（地图面板还开着）";
    }

    public static String mapClosed() {
        return "已关闭内置地图";
    }
}