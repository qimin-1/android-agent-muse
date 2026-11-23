package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MapToolTextTest {

    @Test
    public void openCopy() {
        assertEquals("未知地图工具", MapToolText.unknownTool());
        assertEquals("定位超时（20 秒没结果）", MapToolText.locateTimeout());
        assertEquals("纬度,经度", MapToolText.pointLabel());
        assertEquals("已在内置地图上标出 上海外滩", MapToolText.markedCenter("上海外滩"));
        assertEquals("找「上海外滩」超时了", MapToolText.placeTimeout("上海外滩"));
        assertEquals("地图已显示给用户", MapToolText.shownToUser());
        assertEquals("已在内置地图上显示这个位置，用户能直接看到。", MapToolText.openNote());
    }

    @Test
    public void searchCopy() {
        assertEquals("query 不能为空", MapToolText.queryRequired());
        assertEquals("搜附近需要定位权限，还没有。已在屏幕上发起申请，用户点「允许」后再试。",
                MapToolText.nearbyNeedsPermission());
        assertEquals("定位超时，没法确定「附近」的中心点", MapToolText.nearbyLocateTimeout());
        assertEquals("定位结果解析失败：java.lang.RuntimeException: oops",
                MapToolText.locateParseFailed(new RuntimeException("oops")));
        assertEquals("搜索超时（20 秒没结果）", MapToolText.searchTimeout());
    }

    @Test
    public void layerCopy() {
        assertEquals("layer 只能是 traffic（路况）或 satellite（卫星图）", MapToolText.layerInvalid());
        assertEquals("已在地图上打开实时路况（红线=堵、黄=缓行、绿=畅通）。", MapToolText.trafficOnNote());
        assertEquals("已关闭实时路况。", MapToolText.trafficOffNote());
        assertEquals("已切换到卫星影像图。", MapToolText.satelliteOnNote());
        assertEquals("已切回普通地图。", MapToolText.satelliteOffNote());
    }

    @Test
    public void routeCopy() {
        assertEquals("to 不能为空（目的地）", MapToolText.destinationRequired());
        assertEquals("找不到起点「公司」", MapToolText.fromNotFound("公司"));
        assertEquals("还没有定位权限，没法确定出发点。"
                        + "已在屏幕上发起申请，用户点「允许」后再试；或者让用户直接说从哪儿出发。",
                MapToolText.routeNeedsPermission());
        assertEquals("定位出发位置超时，没法开始规划", MapToolText.routeLocateTimeout());
        assertEquals("找不到目的地「机场」", MapToolText.toNotFound("机场"));
        assertEquals("算路超时（30 秒没结果）", MapToolText.routeTimeout());
    }

    @Test
    public void weatherAndLifecycleCopy() {
        assertEquals("天气查询超时（25 秒没结果）", MapToolText.weatherTimeout());
        assertEquals("当前没有在内置地图里导航", MapToolText.notNavigating());
        assertEquals("已结束导航", MapToolText.stopNaviLabel());
        assertEquals("已结束内置地图的导航（地图面板还开着）", MapToolText.naviStopped());
        assertEquals("已关闭内置地图", MapToolText.mapClosed());
    }
}