package com.linyuan.app.ui;

/** 地图面板的固定文案：高德错误提示、开关状态、搜索、天气与距离。 */
public final class MapText {

    private MapText() { }

    public static String amapSearchHint(int code, String signingHint) {
        switch (code) {
            case 1001: return "（签名错误，" + signingHint + "，需与高德控制台登记的一致）";
            case 1002: return "（Key 无效，检查设置里的高德 Key）";
            case 1008: return "（签名校验没过：高德控制台里这把 Key 需要登记本机签名 SHA1 —— " + signingHint
                    + "；也可以先用「纬度,经度」坐标代替地名）";
            case 1009: return "（这把 Key 的平台类型不对，要用 Android 平台 Key）";
            case 1003: return "（该服务未开通/不可用）";
            case 1004: return "（今日查询次数已达上限）";
            case 1005: return "（访问过于频繁，稍后再试）";
            default: return "";
        }
    }

    public static String amapRouteHint(int code, String signingHint) {
        switch (code) {
            case 22: return "（签名安全码没过：高德控制台里这把 Key 要登记本机签名 SHA1 —— " + signingHint + "）";
            case 23: return "（起点或终点坐标不合法）";
            case 24: return "（途经点数量超限）";
            default: return "";
        }
    }

    public static String blueDotOn() {
        return "蓝点已启用";
    }

    public static String blueDotEnableFailPrefix() {
        return "蓝点启用失败: ";
    }

    public static String blueDotLocateFailPrefix() {
        return "蓝点定位启动失败: ";
    }

    public static String trafficOn() {
        return "已开启实时路况";
    }

    public static String trafficOff() {
        return "已关闭实时路况";
    }

    public static String trafficFailPrefix() {
        return "路况开关失败：";
    }

    public static String satelliteOn() {
        return "已切换到卫星图";
    }

    public static String satelliteOff() {
        return "已切回普通地图";
    }

    public static String satelliteFailPrefix() {
        return "卫星图切换失败：";
    }

    public static String navExited() {
        return "已退出导航";
    }

    public static String title() {
        return "地图";
    }

    public static String notReady() {
        return "地图还没准备好";
    }

    public static String nearbyTitle(String keyword) {
        return "附近：" + keyword;
    }

    public static String searchTitle(String keyword) {
        return "搜索：" + keyword;
    }

    public static String searchingNearby() {
        return "正在搜附近…";
    }

    public static String searching() {
        return "正在搜索…";
    }

    public static String searchFailPrefix() {
        return "搜索失败：";
    }

    public static String searchErrorPrefix() {
        return "搜索出错：";
    }

    public static String found(int count, String keyword) {
        return "找到 " + count + " 个「" + keyword + "」，点一条即可定位";
    }

    public static String noResult(String keyword) {
        return "没有搜到「" + keyword + "」";
    }

    public static String didYouMean(String first, String second) {
        return "。是不是想说：" + first + (second == null ? "" : "、" + second) + "？";
    }

    public static String errorCode(int code) {
        return "（错误码 " + code + "）";
    }

    public static String distanceToStart() {
        return "距起点 ";
    }

    public static String distanceToEnd() {
        return "距终点 ";
    }

    public static String middleDot() {
        return " · ";
    }

    public static String weatherTitle(String city) {
        return "天气" + (city == null || city.isEmpty() ? "" : "：" + city);
    }

    public static String weatherQuerying() {
        return "正在查天气…";
    }

    public static String weatherNoCity() {
        return "还不知道你在哪个城市，先定位一次（或告诉我要查哪个城市）";
    }

    public static String weatherFailPrefix() {
        return "天气实况查询失败";
    }

    public static String celsius() {
        return "°C";
    }

    public static String levelSuffix() {
        return "级";
    }
}
