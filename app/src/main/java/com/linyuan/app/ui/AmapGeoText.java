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
}