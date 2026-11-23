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

    public static String trafficBtnLabel() {
        return "🚦 路况";
    }

    public static String satelliteBtnLabel() {
        return "🛰 卫星";
    }

    public static String locateBtnLabel() {
        return "◎ 我的位置";
    }

    public static String mapInitFailLogPrefix() {
        return "地图初始化失败: ";
    }

    public static String mapInitFailPrefix() {
        return "地图初始化失败：";
    }

    public static String weatherQueryFailPrefix() {
        return "天气查询失败：";
    }

    public static String weatherForecastFailPrefix() {
        return "天气预报查询失败：";
    }

    public static String weatherNoData() {
        return "没查到天气数据（可能是城市名不对）";
    }

    public static String humidityPrefix() {
        return "  湿度 ";
    }

    public static String tomorrowDivider() {
        return "  |  明天 ";
    }

    public static String dayDivider() {
        return "  |  ";
    }

    public static String navNotReady() {
        return "导航引擎还没准备好（可能是网络或 Key 配置问题），请稍后再试。";
    }

    public static String routeTitle() {
        return "路线规划";
    }

    public static String routeCalculating() {
        return "正在算路…";
    }

    public static String routeFailPrefix() {
        return "算路失败：";
    }

    public static String navTitle() {
        return "导航";
    }

    public static String navPlanning() {
        return "正在规划路线…";
    }

    public static String navFailPrefix() {
        return "导航失败：";
    }

    public static String routeNotSent() {
        return "算路请求没发出去（起点/终点或网络有问题）";
    }

    public static String busTitle() {
        return "公交路线";
    }

    public static String busQuerying() {
        return "正在查公交…";
    }

    public static String busFailPrefix() {
        return "公交查询失败：";
    }

    public static String busParseFailPrefix() {
        return "公交结果解析失败：";
    }

    public static String noBusPlan() {
        return "没查到公交方案";
    }

    public static String startPoint() {
        return "起点";
    }

    public static String endPoint() {
        return "终点";
    }

    public static String modeWalk() {
        return "步行";
    }

    public static String modeRide() {
        return "骑行";
    }

    public static String modeDrive() {
        return "驾车";
    }

    public static String engineReady() {
        return "导航引擎就绪";
    }

    public static String engineInitFail() {
        return "导航引擎初始化失败";
    }

    public static String engineInitFailDetail() {
        return "导航引擎初始化失败（检查高德 Key 是否 Android 平台 Key、包名/SHA1 是否匹配）";
    }

    public static String routeFail() {
        return "算路失败";
    }

    public static String formatDistance(int meters) {
        if (meters < 1000) {
            return meters + " 米";
        }
        return String.format(java.util.Locale.CHINA, "%.1f 公里", meters / 1000.0);
    }

    public static String routeSummary(String modeCn, int meters, int seconds) {
        return String.format(java.util.Locale.CHINA, "%s全程 %s，约 %d 分钟",
                modeCn, formatDistance(meters), Math.max(1, seconds / 60));
    }

    public static String busSummaryHead(String distance, int minutes) {
        return "公交全程 " + distance + "，约 " + minutes + " 分钟";
    }

    public static String busCostTail(int cost) {
        return "，票价约 " + cost + " 元";
    }

    public static String sentenceEnd() {
        return "。";
    }

    public static String walkStepLine(String distance) {
        return "步行 " + distance;
    }

    public static String poiStatus(int idx, String snippet) {
        return "第 " + idx + " 条：" + snippet;
    }

    public static String codeAnnotation(int code) {
        return "（code=" + code + "）";
    }

    public static String navViewOptionsFailPrefix() {
        return "导航视图选项设置失败: ";
    }

    public static String drawPathFailPrefix() {
        return "画路线失败: ";
    }

    public static String navStartFailPrefix() {
        return "启动导航失败：";
    }

    public static String routeResultFailPrefix() {
        return "算路结果处理出错：";
    }

    public static String arrived() {
        return "已到达目的地";
    }

    public static String emulatorEnded() {
        return "模拟导航结束";
    }

    public static String navRunning() {
        return "导航中";
    }

    public static String modeRouteTitle(boolean walk) {
        return (walk ? "步行" : "骑行") + "路线";
    }

    public static String navRemaining(String currentRoad, String nextRoad, String distance, int minutes) {
        return String.format(java.util.Locale.CHINA, "%s → %s，剩 %s（%d 分钟）",
                currentRoad, nextRoad, distance, minutes);
    }

    public static String locatingPermissionPending() {
        return "还没有定位权限，正在申请…";
    }

    public static String locating() {
        return "正在定位…";
    }

    public static String locateFailPrefix() {
        return "定位失败：";
    }

    public static String locateFailDetail(int code, String info) {
        return "定位失败（" + code + "：" + info + "）";
    }

    public static String myLocationTitle() {
        return "我的位置";
    }

    public static String hereTitle() {
        return "我在这里";
    }

    public static String locateTimeout() {
        return "定位超时（15 秒没拿到结果）：可能室内信号弱或系统定位没开。";
    }

    public static String busStepLine(String line, String from, String to, int stops) {
        return String.format(java.util.Locale.CHINA, "乘 %s（%s → %s，%d 站）→", line, from, to, stops);
    }

    public static String inactiveLog() {
        return "activate 被调用但面板不可见 → 不启动定位";
    }

    public static String permissionHintForAgent() {
        return "No location permission yet. The request has been shown on screen; "
                + "once the user taps 允许 (Allow), just ask again.";
    }

    public static String backGlyph() {
        return "‹";
    }

    public static String celsius(String temp) {
        return temp + "°C";
    }

    public static String arrow() {
        return "→";
    }

    public static String codeWithDescription(int code, String description) {
        return "（code=" + code + " " + description + "）";
    }
}
