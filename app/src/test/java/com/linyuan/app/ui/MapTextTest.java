package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 地图固定文案的精确值（r495 收口）。 */
public class MapTextTest {

    @Test
    public void hintsAndActionsAreExact() {
        assertEquals("（Key 无效，检查设置里的高德 Key）", MapText.amapSearchHint(1002, "签名"));
        assertEquals("", MapText.amapSearchHint(1000, "签名"));
        assertEquals("（起点或终点坐标不合法）", MapText.amapRouteHint(23, "签名"));
        assertEquals("（途经点数量超限）", MapText.amapRouteHint(24, "签名"));
        assertEquals("", MapText.amapRouteHint(1000, "签名"));
        assertEquals("蓝点已启用", MapText.blueDotOn());
        assertEquals("已开启实时路况", MapText.trafficOn());
        assertEquals("已关闭实时路况", MapText.trafficOff());
        assertEquals("已切换到卫星图", MapText.satelliteOn());
        assertEquals("已切回普通地图", MapText.satelliteOff());
        assertEquals("已退出导航", MapText.navExited());
        assertEquals("地图", MapText.title());
        assertEquals("地图还没准备好", MapText.notReady());
    }

    @Test
    public void routeAndWeatherCopyAreExact() {
        assertEquals("🚦 路况", MapText.trafficBtnLabel());
        assertEquals("🛰 卫星", MapText.satelliteBtnLabel());
        assertEquals("◎ 我的位置", MapText.locateBtnLabel());
        assertEquals("地图初始化失败：", MapText.mapInitFailPrefix());
        assertEquals("没查到天气数据（可能是城市名不对）", MapText.weatherNoData());
        assertEquals("路线规划", MapText.routeTitle());
        assertEquals("正在算路…", MapText.routeCalculating());
        assertEquals("导航", MapText.navTitle());
        assertEquals("公交路线", MapText.busTitle());
        assertEquals("正在查公交…", MapText.busQuerying());
        assertEquals("没查到公交方案", MapText.noBusPlan());
        assertEquals("起点", MapText.startPoint());
        assertEquals("终点", MapText.endPoint());
        assertEquals("步行", MapText.modeWalk());
        assertEquals("骑行", MapText.modeRide());
        assertEquals("驾车", MapText.modeDrive());
        assertEquals("导航引擎就绪", MapText.engineReady());
        assertEquals("算路失败", MapText.routeFail());
    }

    @Test
    public void formattingIsExact() {
        assertEquals("500 米", MapText.formatDistance(500));
        assertEquals("1.5 公里", MapText.formatDistance(1500));
        assertEquals("步行全程 1.5 公里，约 5 分钟", MapText.routeSummary("步行", 1500, 300));
        assertEquals("公交全程 1.0 公里，约 8 分钟", MapText.busSummaryHead("1.0 公里", 8));
        assertEquals("，票价约 2 元", MapText.busCostTail(2));
        assertEquals("。", MapText.sentenceEnd());
        assertEquals("步行 120 米", MapText.walkStepLine("120 米"));
    }

    @Test
    public void busStepAndSymbolsAreExact() {
        assertEquals("乘 300路（西站 → 东站，5 站）→",
                MapText.busStepLine("300路", "西站", "东站", 5));
        assertEquals("activate 被调用但面板不可见 → 不启动定位", MapText.inactiveLog());
        assertTrue(MapText.permissionHintForAgent().startsWith("No location permission yet."));
        assertTrue(MapText.permissionHintForAgent().contains("允许 (Allow)"));
        assertEquals("‹", MapText.backGlyph());
        assertEquals("26°C", MapText.celsius("26"));
        assertEquals("→", MapText.arrow());
        assertEquals("（code=1000 成功）", MapText.codeWithDescription(1000, "成功"));
    }

    @Test
    public void navAndLocateCopyAreExact() {
        assertEquals("第 3 条：咖啡馆", MapText.poiStatus(3, "咖啡馆"));
        assertEquals("（code=1001）", MapText.codeAnnotation(1001));
        assertEquals("导航视图选项设置失败: ", MapText.navViewOptionsFailPrefix());
        assertEquals("画路线失败: ", MapText.drawPathFailPrefix());
        assertEquals("启动导航失败：", MapText.navStartFailPrefix());
        assertEquals("已到达目的地", MapText.arrived());
        assertEquals("模拟导航结束", MapText.emulatorEnded());
        assertEquals("导航中", MapText.navRunning());
        assertEquals("步行路线", MapText.modeRouteTitle(true));
        assertEquals("骑行路线", MapText.modeRouteTitle(false));
        assertEquals("A → B，剩 1.2 公里（3 分钟）", MapText.navRemaining("A", "B", "1.2 公里", 3));
        assertEquals("还没有定位权限，正在申请…", MapText.locatingPermissionPending());
        assertEquals("正在定位…", MapText.locating());
        assertEquals("定位失败：", MapText.locateFailPrefix());
        assertEquals("定位失败（12：无信号）", MapText.locateFailDetail(12, "无信号"));
        assertEquals("我的位置", MapText.myLocationTitle());
        assertEquals("我在这里", MapText.hereTitle());
        assertEquals("定位超时（15 秒没拿到结果）：可能室内信号弱或系统定位没开。", MapText.locateTimeout());
    }

    @Test
    public void searchAndWeatherAreExact() {
        assertEquals("附近：咖啡", MapText.nearbyTitle("咖啡"));
        assertEquals("搜索：咖啡", MapText.searchTitle("咖啡"));
        assertEquals("正在搜附近…", MapText.searchingNearby());
        assertEquals("正在搜索…", MapText.searching());
        assertEquals("找到 3 个「咖啡」，点一条即可定位", MapText.found(3, "咖啡"));
        assertEquals("没有搜到「咖啡」", MapText.noResult("咖啡"));
        assertEquals("。是不是想说：咖啡馆？", MapText.didYouMean("咖啡馆", null));
        assertEquals("。是不是想说：咖啡馆、咖啡店？", MapText.didYouMean("咖啡馆", "咖啡店"));
        assertEquals("（错误码 1001）", MapText.errorCode(1001));
        assertEquals("距起点 ", MapText.distanceToStart());
        assertEquals("距终点 ", MapText.distanceToEnd());
        assertEquals(" · ", MapText.middleDot());
        assertEquals("天气", MapText.weatherTitle(""));
        assertEquals("天气：杭州", MapText.weatherTitle("杭州"));
        assertEquals("正在查天气…", MapText.weatherQuerying());
        assertEquals("°C", MapText.celsius());
        assertEquals("级", MapText.levelSuffix());
    }
}
