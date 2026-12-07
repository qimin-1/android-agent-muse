package com.linyuan.app.ui;

/** 地图文本与距离换算（r626 从 AmapMapPanel 外提，全部为纯函数）。 */
final class AmapGeoText {

    private AmapGeoText() { }

    static String fmtDist(int meters) {
        return MapText.formatDistance(meters);
    }

    /** 距离文案：起点 + 终点（点号分隔）优先，两者皆无才回落到「距我」。 */
    static String poiDistanceText(String dStart, String dEnd, String dHere) {
        StringBuilder dTxt = new StringBuilder();
        if (!dStart.isEmpty()) dTxt.append(MapText.distanceToStart()).append(dStart);
        if (!dEnd.isEmpty()) {
            if (dTxt.length() > 0) dTxt.append(MapText.middleDot());
            dTxt.append(MapText.distanceToEnd()).append(dEnd);
        }
        if (dTxt.length() == 0 && !dHere.isEmpty()) dTxt.append(dHere);
        return dTxt.toString();
    }

    /** 球面距离（米）：Haversine，半径 6371km。 */
    static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** 转向图标 → 文案（V3-015 从 AmapNaviFlow 外提）。 */
    static String turnText(int iconType) {
        switch (iconType) {
            case 0: return "continue";
            case 1: return "follow the navigation";
            case 2: return "turn left";
            case 3: return "turn right";
            case 4: return "bear left";
            case 5: return "bear right";
            case 6: return "sharp left";
            case 7: return "sharp right";
            case 8: return "make a U-turn";
            case 9: return "go straight";
            case 10: return "arrived at waypoint";
            case 11: return "enter the roundabout";
            case 12: return "exit the roundabout";
            case 13: return "arrived at service area";
            case 14: return "arrived at toll station";
            case 15: return "arrived at destination";
            case 16: return "enter tunnel";
            case 19: return "make a U-turn";
            case 20: return "keep going straight";
            case 29: return "cross the pedestrian crossing";
            case 30: return "get on the overpass";
            case 31: return "take the underpass";
            case 38: return "take the passage";
            case 45: return "cross the bridge";
            case 46: return "take the ferry";
            case 47: return "take the subway";
            default: return "follow the navigation";
        }
    }
}