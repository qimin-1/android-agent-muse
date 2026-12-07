package com.linyuan.app.ui;

import com.linyuan.app.R;
import com.linyuan.app.core.AmapHolder;
import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.amap.api.maps.AMap;
import com.amap.api.maps.CameraUpdateFactory;
import com.amap.api.maps.MapView;
import com.amap.api.maps.model.LatLng;
import com.amap.api.maps.model.MarkerOptions;
import com.amap.api.navi.AMapNaviView;

import org.json.JSONObject;

import java.util.List;

public class AmapMapPanel {

    private static final String TAG = "VC_AMAP";

    final Activity activity;
    final Handler ui = new Handler(Looper.getMainLooper());

    FrameLayout panel;
    private FrameLayout mapHost;
    private MapView mapView;
    AMap aMap;
    TextView titleText;
    TextView statusText;
    LinearLayout listBox;

    ScrollView listScroll;

    LinearLayout toolBar;
    Button trafficBtn, satelliteBtn, locateBtn;

    boolean trafficOn = false;
    boolean satelliteOn = false;

    boolean visible = false;
    private boolean barWasVisible = false;

    String apiKey = "";

    double lastLat = 0, lastLon = 0;

    private java.util.function.Consumer<String> statusSink;

    final AmapNaviFlow naviFlow;
    private final AmapBusFlow busFlow;
    private final AmapForecastFlow forecastFlow;
    private final AmapLocateFlow locateFlow;
    private final AmapGeocodeFlow geocodeFlow;
    private final AmapSearchFlow searchFlow;
    private final AmapBlueDot blueDot = new AmapBlueDot(this);

    public AmapMapPanel(Activity activity) {
        this.activity = activity;
        this.naviFlow = new AmapNaviFlow(makeNaviHost());
        this.busFlow = new AmapBusFlow(makeBusHost());
        this.forecastFlow = new AmapForecastFlow(makeForecastHost());
        this.locateFlow = new AmapLocateFlow(makeLocateHost());
        this.geocodeFlow = new AmapGeocodeFlow(makeGeocodeHost());
        this.searchFlow = new AmapSearchFlow(this);
    }

    private AmapNaviFlow.Host makeNaviHost() { return AmapHosts.navi(this); }

    private AmapBusFlow.Host makeBusHost() { return AmapHosts.bus(this); }

    private AmapForecastFlow.Host makeForecastHost() { return AmapHosts.forecast(this); }

    private AmapLocateFlow.Host makeLocateHost() { return AmapHosts.locate(this); }

    private AmapGeocodeFlow.Host makeGeocodeHost() { return AmapHosts.geocode(this); }

    public void setStatusSink(java.util.function.Consumer<String> sink) { this.statusSink = sink; }

    public void setApiKey(String key) {
        this.apiKey = key == null ? "" : key.trim();
        AmapHolder.init(activity, this.apiKey);
    }

    public boolean isVisible() { return visible; }
    public boolean isNaviMode() { return naviFlow.isNaviMode(); }
    public double getLastLat() { return lastLat; }
    public double getLastLon() { return lastLon; }

    void dlog(String msg) {
        try { android.util.Log.i(TAG, msg); } catch (Throwable ignored) { }
    }

    int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }

    int color(int id) {
        try { return activity.getResources().getColor(id); } catch (Throwable t) { return Color.WHITE; }
    }

    static final int ON_DARK_BAR = 0xFFEAF0FB;

    private static String nz(String s) { return s == null ? "" : s; }

    String amapSearchHint(int code) {
        return MapText.amapSearchHint(code, AmapHolder.signingHint(activity));
    }

    String amapRouteHint(int code) {
        return MapText.amapRouteHint(code, AmapHolder.signingHint(activity));
    }

    public static String toolErr(String msg) {
        try { return new JSONObject().put("ok", false).put("error", msg).toString(); }
        catch (Throwable t) { return "{\"ok\":false}"; }
    }

    void ensurePanel() {
        if (panel != null) return;
        AmapHolder.init(activity, apiKey);

        createPanel();
        buildListScroll();
        buildTopBar();
        buildStatusText();
        buildBottomBar();
        refreshToolButtons();

        ViewGroup rootContent = (ViewGroup) activity.findViewById(android.R.id.content);
        rootContent.addView(panel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        panel.setAlpha(0f);
        panel.setVisibility(View.VISIBLE);
        setTouchable(false);

        createMap();
        dlog("ensurePanel done idx=" + rootContent.indexOfChild(panel));
    }

    /** 全屏遮罩 + 地图宿主（底层）。 */
    private void createPanel() {
        panel = new PassthroughFrame(activity);
        panel.setBackgroundColor(0xFF0E1116);

        mapHost = new FrameLayout(activity);
        panel.addView(mapHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** 左下角的标记/结果列表（默认隐藏，高 330dp）。 */
    private void buildListScroll() { AmapChrome.buildListScroll(this); }

    /** 顶部标题条。 */
    private void buildTopBar() { AmapChrome.buildTopBar(this); }

    /** 底栏上方的状态行（创建在前，由 buildBottomBar 挂上去）。 */
    private void buildStatusText() { AmapChrome.buildStatusText(this); }

    /** 底部：返回 + 路况/卫星/定位三个工具按钮 + 状态行。 */
    private void buildBottomBar() { AmapChrome.buildBottomBar(this); }

    /** 地图控件与定位图层；初始化失败只在状态行提示，不中断面板挂载。 */
    private void createMap() {
        mapView = new MapView(activity);
        mapHost.addView(mapView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mapView.onCreate(new Bundle());
        try {
            aMap = mapView.getMap();
            aMap.getUiSettings().setZoomControlsEnabled(false);
            aMap.getUiSettings().setRotateGesturesEnabled(true);
            aMap.getUiSettings().setTiltGesturesEnabled(false);
            aMap.getUiSettings().setCompassEnabled(false);

            aMap.getUiSettings().setScaleControlsEnabled(true);

            blueDot.setup();

            if (!visible) blueDot.stop();
        } catch (Throwable t) {
            dlog(MapText.mapInitFailLogPrefix() + t);
            setStatus(MapText.mapInitFailPrefix() + t.getMessage());
        }
    }

    
    
    private void refreshToolButtons() { AmapChrome.refreshToolButtons(this); }

    public void toggleTraffic() { setTraffic(!trafficOn); }

    public void toggleSatellite() { setSatellite(!satelliteOn); }

    public void setTraffic(final boolean on) {
        runOnUiBlocking(() -> {
            ensurePanel();
            raisePanel();
            if (aMap == null) return;
            trafficOn = on;
            try {
                aMap.setTrafficEnabled(on);
                setStatus(on ? MapText.trafficOn() : MapText.trafficOff());
            } catch (Throwable t) {
                setStatus(MapText.trafficFailPrefix() + t.getMessage());
            }
            refreshToolButtons();
        });
    }

    public void setSatellite(final boolean on) {
        runOnUiBlocking(() -> {
            ensurePanel();
            raisePanel();
            if (aMap == null) return;
            satelliteOn = on;
            try {
                aMap.setMapType(on ? AMap.MAP_TYPE_SATELLITE : AMap.MAP_TYPE_NORMAL);
                setStatus(on ? MapText.satelliteOn() : MapText.satelliteOff());
            } catch (Throwable t) {
                setStatus(MapText.satelliteFailPrefix() + t.getMessage());
            }
            refreshToolButtons();
        });
    }

    private void runOnUiBlocking(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) { r.run(); return; }
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        ui.post(() -> {
            try { r.run(); } finally { latch.countDown(); }
        });
        try { latch.await(8, java.util.concurrent.TimeUnit.SECONDS); }
        catch (InterruptedException ignored) { }
    }

    public String layerState() {
        return new StringBuilder()
                .append("traffic=").append(trafficOn ? "on" : "off")
                .append(", mapType=").append(satelliteOn ? "satellite" : "normal").toString();
    }

    public boolean isTrafficOn() { return trafficOn; }
    public boolean isSatelliteOn() { return satelliteOn; }

    private void setTouchable(boolean on) {
        if (panel == null) return;

        if (panel instanceof PassthroughFrame) ((PassthroughFrame) panel).setInterceptTouch(on);
        panel.setClickable(on);
        panel.setFocusable(on);
        panel.setAlpha(on ? 1f : 0f);
        visible = on;

        blueDot.onTouchable(on);
    }

    static class PassthroughFrame extends FrameLayout {
        private boolean interceptTouch = true;
        PassthroughFrame(android.content.Context c) { super(c); }
        void setInterceptTouch(boolean on) { interceptTouch = on; }
        @Override
        public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
            if (!interceptTouch) return false;
            return super.dispatchTouchEvent(ev);
        }
    }

    public void showPanel() { ui.post(this::raisePanel); }

    void raisePanel() {
        ensurePanel();
        View backBar = activity.findViewById(R.id.settingsBackBar);
        if (!visible && backBar != null) barWasVisible = backBar.getVisibility() == View.VISIBLE;
        if (backBar != null) backBar.setVisibility(View.GONE);
        panel.setAlpha(1f);
        setTouchable(true);
        if (mapView != null) { try { mapView.onResume(); } catch (Throwable ignored) { } }
        naviFlow.onResume();
        ui.postDelayed(this::resizeMap, 60);
    }

    private void resizeMap() {
        if (mapView == null || panel == null) return;
        int w = panel.getWidth(), h = panel.getHeight();
        if (w > 0 && h > 0) {
            mapView.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            mapView.layout(0, 0, w, h);
        }
    }

    public void hidePanel() {
        ui.post(() -> {
            if (panel == null) return;
            if (barWasVisible) {
                View backBar = activity.findViewById(R.id.settingsBackBar);
                if (backBar != null) backBar.setVisibility(View.VISIBLE);
            }
            panel.setAlpha(0f);

            setTouchable(false);
            if (mapView != null) { try { mapView.onPause(); } catch (Throwable ignored) { } }
            naviFlow.onPause();
        });
    }

    public void goBackOrClose() {

        if (naviFlow.isNaviMode()) { stopNavi(MapText.navExited()); return; }

        if (listScroll != null && listScroll.getVisibility() == View.VISIBLE) {
            listScroll.setVisibility(View.GONE);
            return;
        }
        hidePanel();
    }

    public boolean handleBack() {
        if (!visible) return false;
        goBackOrClose();
        return true;
    }

    public void onResume() {

        if (!visible) return;
        if (mapView != null) try { mapView.onResume(); } catch (Throwable ignored) { }
        naviFlow.onResume();
    }

    public void onPause() {

        if (!visible) return;
        if (mapView != null) try { mapView.onPause(); } catch (Throwable ignored) { }
        naviFlow.onPause();
    }

    public void onDestroy() {
        naviFlow.destroy();
        try { if (mapView != null) { mapView.onDestroy(); mapView = null; } } catch (Throwable ignored) { }
        locateFlow.destroy();
        panel = null;
    }

    void setTitle(String s) {
        String t = nz(s);
        if (titleText != null) titleText.setText(t.isEmpty() ? MapText.title() : t);
    }

    void setStatus(String s) {
        if (statusText == null) return;

        if (naviFlow.isNaviMode()) return;
        if (s == null || s.trim().isEmpty()) { statusText.setVisibility(View.GONE); return; }
        statusText.setVisibility(View.VISIBLE);
        statusText.setText(s);
    }

    void pushStatus(String s) {
        java.util.function.Consumer<String> sink = statusSink;
        if (sink != null) { try { sink.accept(s); } catch (Throwable ignored) { } }
    }

    public void showPoint(final double lat, final double lon, final String title, String sub) {
        showPoint(lat, lon, title, sub, 16f);
    }

    public void showPoint(final double lat, final double lon, final String title, String sub, float zoom) {
        final float z = (zoom < 3f || zoom > 19f) ? 16f : zoom;
        ui.post(() -> {
            ensurePanel();
            raisePanel();
            if (aMap == null) { setStatus(MapText.notReady()); return; }
            LatLng ll = new LatLng(lat, lon);
            aMap.clear();
            aMap.addMarker(new MarkerOptions().position(ll).title(nz(title)).snippet(nz(sub)));
            aMap.moveCamera(CameraUpdateFactory.newLatLngZoom(ll, z));
            lastLat = lat; lastLon = lon;
            setTitle(title);
            setStatus(sub);
        });
    }

    public String showPointBlocking(final double lat, final double lon,
                                    final String title, final String sub,
                                    float zoom, long timeoutMs) {
        return searchFlow.showPointBlocking(lat, lon, title, sub, zoom, timeoutMs);
    }

    public void search(final String keyword, final String city,
                       final java.util.function.Consumer<String> onResult) {
        searchFlow.search(keyword, city, onResult);
    }

    public void search(final String keyword, final String city,
                       final Double nearLat, final Double nearLon,
                       final java.util.function.Consumer<String> onResult) {
        searchFlow.search(keyword, city, nearLat, nearLon, onResult);
    }

    
    
    
    public void weather(final String city, final java.util.function.Consumer<String> onResult) {
        forecastFlow.weather(city, onResult);
    }

    String lastCity = "";

    public void route(final double fromLat, final double fromLon,
                      final double toLat, final double toLon, final String mode,
                      final java.util.function.Consumer<String> onResult) {

        if ("bus".equalsIgnoreCase(mode) || "transit".equalsIgnoreCase(mode)) {
            routeBus(fromLat, fromLon, toLat, toLon, onResult);
            return;
        }
        naviFlow.route(fromLat, fromLon, toLat, toLon, mode, onResult);
    }

    public void navigateTo(final double fromLat, final double fromLon,
                           final double toLat, final double toLon, final String mode,
                           final java.util.function.Consumer<String> onResult) {
        naviFlow.navigateTo(fromLat, fromLon, toLat, toLon, mode, onResult);
    }

    public void stopNavi(String note) {
        naviFlow.stopNavi(note);
    }

    public void routeBus(final double fromLat, final double fromLon,
                         final double toLat, final double toLon,
                         final java.util.function.Consumer<String> onResult) {
        busFlow.routeBus(fromLat, fromLon, toLat, toLon, onResult);
    }

    public boolean hasLocationPermission() {
        return locateFlow.hasLocationPermission();
    }

    public void requestLocationPermission() {
        locateFlow.requestLocationPermission();
    }

    public void locateMe(final java.util.function.Consumer<String> onResult) {
        locateFlow.locateMe(onResult);
    }

    public void geocodeTo(final String address, final String city,
                          final java.util.function.Consumer<double[]> onResult,
                          final java.util.function.Consumer<String> onFail) {
        geocodeFlow.geocodeTo(address, city, onResult, onFail);
    }

    public void firstPlaceOf(final String keyword, final String city,
                             final java.util.function.Consumer<double[]> onResult,
                             final java.util.function.Consumer<String> onFail) {
        geocodeFlow.firstPlaceOf(keyword, city, onResult, onFail);
    }
}
