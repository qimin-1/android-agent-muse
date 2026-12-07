package com.linyuan.app.ui;

import com.amap.api.location.AMapLocationClient;
import com.amap.api.location.AMapLocationClientOption;

/** 地图蓝点：定位源、持续定位（3s/高精度/非单次/不取地址）与我的位置样式。V3-014 外提。 */
final class AmapBlueDot {

    private final AmapMapPanel p;

    private AMapLocationClient continuousClient;
    private com.amap.api.maps.LocationSource locSource;
    private com.amap.api.maps.LocationSource.OnLocationChangedListener locListener;

    AmapBlueDot(AmapMapPanel p) {
        this.p = p;
    }

    void setup() {
        setupLocationLayer();
    }

    void stop() {
        stopLocationLayer();
    }

    void onTouchable(boolean on) {
        if (!on) {
            stopLocationLayer();
            return;
        }
        if (locSource == null) {
            return;
        }
        try {
            p.aMap.setLocationSource(null);
            p.aMap.setLocationSource(locSource);
        } catch (Throwable ignored) { }
    }

    /** 地图控件与定位图层；初始化失败只在状态行提示，不中断面板挂载。 */
    private void setupLocationLayer() {
        if (p.aMap == null) {
            return;
        }
        try {
            if (!p.hasLocationPermission()) {
                return;
            }
            ensureLocationSource();
            applyMyLocationStyle();
            p.dlog(MapText.blueDotOn());
        } catch (Throwable t) {
            p.dlog(MapText.blueDotEnableFailPrefix() + t);
        }
    }

    /** 定位源（只建一次）：activate 时才真正开持续定位，面板不可见就不开。 */
    private void ensureLocationSource() {
        if (locSource == null) {
            locSource = newLocationSource();
            p.aMap.setLocationSource(locSource);
        }
    }

    private com.amap.api.maps.LocationSource newLocationSource() {
        return new com.amap.api.maps.LocationSource() {
            @Override public void activate(com.amap.api.maps.LocationSource.OnLocationChangedListener listener) {

                if (!p.visible) {
                    p.dlog(MapText.inactiveLog());
                    return;
                }
                locListener = listener;
                try {
                    if (continuousClient == null) {
                        continuousClient = new AMapLocationClient(p.activity.getApplicationContext());
                    }
                    AMapLocationClientOption o = new AMapLocationClientOption();
                    o.setLocationMode(AMapLocationClientOption.AMapLocationMode.Hight_Accuracy);
                    o.setOnceLocation(false);
                    o.setInterval(3000);
                    o.setNeedAddress(false);
                    continuousClient.setLocationOption(o);
                    continuousClient.setLocationListener(loc -> {
                        if (loc == null || loc.getErrorCode() != 0) {
                            return;
                        }

                        try {
                            android.location.Location l = new android.location.Location("amap");
                            l.setLatitude(loc.getLatitude());
                            l.setLongitude(loc.getLongitude());
                            l.setAccuracy(loc.getAccuracy());
                            l.setTime(System.currentTimeMillis());
                            if (locListener != null) {
                                locListener.onLocationChanged(l);
                            }
                            p.lastLat = loc.getLatitude();
                            p.lastLon = loc.getLongitude();
                            String ct = nz(loc.getCity());
                            if (!ct.isEmpty()) {
                                p.lastCity = ct;
                            }
                        } catch (Throwable ignored) { }
                    });
                    continuousClient.startLocation();
                } catch (Throwable t) { p.dlog(MapText.blueDotLocateFailPrefix() + t); }
            }
            @Override public void deactivate() {
                locListener = null;
                try {
                    if (continuousClient != null) {
                        continuousClient.stopLocation();
                    }
                } catch (Throwable ignored) { }
            }
        };
    }

    /** 蓝点样式：跟随定位、3s 刷新。 */
    private void applyMyLocationStyle() {
        com.amap.api.maps.model.MyLocationStyle st = new com.amap.api.maps.model.MyLocationStyle();

        st.myLocationType(com.amap.api.maps.model.MyLocationStyle.LOCATION_TYPE_LOCATE);
        st.showMyLocation(true);
        st.interval(3000);
        p.aMap.setMyLocationStyle(st);
        p.aMap.setMyLocationEnabled(true);
    }

    private void stopLocationLayer() {
        try {
            if (continuousClient != null) {
                continuousClient.stopLocation();
            }
        } catch (Throwable ignored) { }
        locListener = null;
    }

    private static String nz(String s) { return s == null ? "" : s; }
}