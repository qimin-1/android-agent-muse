package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 地图文本与距离（AmapGeoText，0% → 实测，全部纯函数）。
 *
 * <p>距离文案的优先级是「起点 + 终点」优于「距我」，两者都没有才回落；Haversine 用 6371km 半径，
 * 这里用已知城市间距钉住量级；转向图标映射覆盖代表值，未知值一律回落到「跟着导航走」。
 */
public class AmapGeoTextTest {

    @Test
    public void fmtDistanceDelegatesToMapText() {
        assertEquals(MapText.formatDistance(0), AmapGeoText.fmtDist(0));
        assertEquals(MapText.formatDistance(999), AmapGeoText.fmtDist(999));
        assertEquals(MapText.formatDistance(1500), AmapGeoText.fmtDist(1500));
        assertTrue(AmapGeoText.fmtDist(999).endsWith("米"));
        assertTrue(AmapGeoText.fmtDist(1000).endsWith("公里"));
    }

    @Test
    public void poiDistancePrefersBothEndsOverHere() {
        String both = AmapGeoText.poiDistanceText("1.2 公里", "800 米", "距我 3 公里");
        assertTrue(both, both.contains("1.2 公里") && both.contains("800 米"));
        assertTrue("两个端点之间用点号分隔: " + both, both.contains(MapText.middleDot()));
        assertTrue("有起终点就不用「距我」", !both.contains("距我"));

        String startOnly = AmapGeoText.poiDistanceText("1.2 公里", "", "距我 3 公里");
        assertTrue(startOnly, startOnly.contains("1.2 公里") && !startOnly.contains("距我"));

        String endOnly = AmapGeoText.poiDistanceText("", "800 米", "距我 3 公里");
        assertTrue(endOnly, endOnly.contains("800 米") && !endOnly.contains("距我"));

        assertEquals("都没有才回落「距我」", "距我 3 公里",
                AmapGeoText.poiDistanceText("", "", "距我 3 公里"));
        assertEquals("全空就是空串", "", AmapGeoText.poiDistanceText("", "", ""));
    }

    @Test
    public void haversineMatchesKnownDistances() {
        assertEquals(0.0, AmapGeoText.distanceMeters(39.9, 116.4, 39.9, 116.4), 0.001);

        double oneDegreeLat = AmapGeoText.distanceMeters(0, 0, 1, 0);
        assertEquals("一个纬度约 111.2 公里", 111_195, oneDegreeLat, 500);

        double beijingToShanghai = AmapGeoText.distanceMeters(39.9042, 116.4074, 31.2304, 121.4737);
        assertEquals("北京到上海约 1067 公里", 1_067_000, beijingToShanghai, 30_000);

        double ab = AmapGeoText.distanceMeters(31.23, 121.47, 39.90, 116.40);
        double ba = AmapGeoText.distanceMeters(39.90, 116.40, 31.23, 121.47);
        assertEquals("距离对称", ab, ba, 0.001);
    }

    @Test
    public void turnIconsMapToDirections() {
        assertEquals("continue", AmapGeoText.turnText(0));
        assertEquals("follow the navigation", AmapGeoText.turnText(1));
        assertEquals("turn left", AmapGeoText.turnText(2));
        assertEquals("turn right", AmapGeoText.turnText(3));
        assertEquals("make a U-turn", AmapGeoText.turnText(8));
        assertEquals("make a U-turn", AmapGeoText.turnText(19));
        assertEquals("go straight", AmapGeoText.turnText(9));
        assertEquals("arrived at destination", AmapGeoText.turnText(15));
        assertEquals("take the subway", AmapGeoText.turnText(47));

        // 余下档位逐个钉住（图标表是产品文案，错一个就会让模型转述错方向）
        assertEquals("bear left", AmapGeoText.turnText(4));
        assertEquals("bear right", AmapGeoText.turnText(5));
        assertEquals("sharp left", AmapGeoText.turnText(6));
        assertEquals("sharp right", AmapGeoText.turnText(7));
        assertEquals("arrived at waypoint", AmapGeoText.turnText(10));
        assertEquals("enter the roundabout", AmapGeoText.turnText(11));
        assertEquals("exit the roundabout", AmapGeoText.turnText(12));
        assertEquals("arrived at service area", AmapGeoText.turnText(13));
        assertEquals("arrived at toll station", AmapGeoText.turnText(14));
        assertEquals("enter tunnel", AmapGeoText.turnText(16));
        assertEquals("keep going straight", AmapGeoText.turnText(20));
        assertEquals("cross the pedestrian crossing", AmapGeoText.turnText(29));
        assertEquals("get on the overpass", AmapGeoText.turnText(30));
        assertEquals("take the underpass", AmapGeoText.turnText(31));
        assertEquals("take the passage", AmapGeoText.turnText(38));
        assertEquals("cross the bridge", AmapGeoText.turnText(45));
        assertEquals("take the ferry", AmapGeoText.turnText(46));
        assertEquals("未知图标回落到跟着导航走", "follow the navigation", AmapGeoText.turnText(999));
        assertEquals("负数也回落", "follow the navigation", AmapGeoText.turnText(-1));
    }
}