package com.linyuan.app.ui;

import android.app.Activity;
import android.os.Handler;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.amap.api.maps.AMap;
import com.amap.api.navi.AMapNaviView;

/**
 * 地图面板与五条能力流（导航/公交/天气/定位/地理编码）之间的宿主适配器
 * （L-010 从 AmapMapPanel 外提）。
 */
final class AmapHosts {

    private AmapHosts() { }

    static AmapNaviFlow.Host navi(AmapMapPanel p) {
        return new AmapNaviFlow.Host() {
            @Override public Activity activity() { return p.activity; }
            @Override public Handler ui() { return p.ui; }
            @Override public void ensurePanel() { p.ensurePanel(); }
            @Override public void raisePanel() { p.raisePanel(); }
            @Override public void setTitle(String s) { p.setTitle(s); }
            @Override public void setStatus(String s) { p.setStatus(s); }
            @Override public void pushStatus(String s) { p.pushStatus(s); }
            @Override public AMap map() { return p.aMap; }
            @Override public String apiKey() { return p.apiKey; }
            @Override public int dp(int v) { return p.dp(v); }
            @Override public void dlog(String msg) { p.dlog(msg); }
            @Override public String routeFailHint(int code) { return p.amapRouteHint(code); }
            @Override public void setLastLocation(double lat, double lon) {
                p.lastLat = lat; p.lastLon = lon;
            }
            @Override public void addNaviView(AMapNaviView v) {
                p.panel.addView(v, 1, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            @Override public void hideChromeForNavi() {
                if (p.statusText != null) p.statusText.setVisibility(View.GONE);
                if (p.listScroll != null) p.listScroll.setVisibility(View.GONE);
            }
        };
    }

    static AmapBusFlow.Host bus(AmapMapPanel p) {
        return new AmapBusFlow.Host() {
            @Override public Activity activity() { return p.activity; }
            @Override public Handler ui() { return p.ui; }
            @Override public void ensurePanel() { p.ensurePanel(); }
            @Override public void raisePanel() { p.raisePanel(); }
            @Override public void setTitle(String s) { p.setTitle(s); }
            @Override public void setStatus(String s) { p.setStatus(s); }
            @Override public AMap map() { return p.aMap; }
            @Override public String apiKey() { return p.apiKey; }
            @Override public int dp(int v) { return p.dp(v); }
            @Override public String searchHint(int code) { return p.amapSearchHint(code); }
        };
    }

    static AmapForecastFlow.Host forecast(AmapMapPanel p) {
        return new AmapForecastFlow.Host() {
            @Override public Activity activity() { return p.activity; }
            @Override public Handler ui() { return p.ui; }
            @Override public void ensurePanel() { p.ensurePanel(); }
            @Override public void raisePanel() { p.raisePanel(); }
            @Override public void setTitle(String s) { p.setTitle(s); }
            @Override public void setStatus(String s) { p.setStatus(s); }
            @Override public String apiKey() { return p.apiKey; }
            @Override public String lastCity() { return p.lastCity; }
            @Override public void lastCity(String c) { p.lastCity = c; }
            @Override public String searchHint(int code) { return p.amapSearchHint(code); }
        };
    }

    static AmapLocateFlow.Host locate(AmapMapPanel p) {
        return new AmapLocateFlow.Host() {
            @Override public Activity activity() { return p.activity; }
            @Override public Handler ui() { return p.ui; }
            @Override public void ensurePanel() { p.ensurePanel(); }
            @Override public void raisePanel() { p.raisePanel(); }
            @Override public void setTitle(String s) { p.setTitle(s); }
            @Override public void setStatus(String s) { p.setStatus(s); }
            @Override public String apiKey() { return p.apiKey; }
            @Override public AMap map() { return p.aMap; }
            @Override public void setLastLocation(double lat, double lon) {
                p.lastLat = lat; p.lastLon = lon;
            }
            @Override public void lastCity(String c) { p.lastCity = c; }
        };
    }

    static AmapGeocodeFlow.Host geocode(AmapMapPanel p) {
        return new AmapGeocodeFlow.Host() {
            @Override public Activity activity() { return p.activity; }
            @Override public Handler ui() { return p.ui; }
            @Override public String apiKey() { return p.apiKey; }
            @Override public String searchHint(int code) { return p.amapSearchHint(code); }
        };
    }
}
