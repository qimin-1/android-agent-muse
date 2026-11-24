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

import com.amap.api.location.AMapLocationClient;
import com.amap.api.location.AMapLocationClientOption;
import com.amap.api.maps.AMap;
import com.amap.api.maps.CameraUpdateFactory;
import com.amap.api.maps.MapView;
import com.amap.api.maps.model.LatLng;
import com.amap.api.maps.model.MarkerOptions;
import com.amap.api.navi.AMapNaviView;
import com.amap.api.services.core.LatLonPoint;
import com.amap.api.services.core.PoiItem;
import com.amap.api.services.poisearch.PoiResult;
import com.amap.api.services.poisearch.PoiSearch;

import org.json.JSONArray;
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

    private final AmapNaviFlow naviFlow;
    private final AmapBusFlow busFlow;
    private final AmapForecastFlow forecastFlow;
    private final AmapLocateFlow locateFlow;
    private final AmapGeocodeFlow geocodeFlow;

    private AMapLocationClient continuousClient;
    private com.amap.api.maps.LocationSource locSource;
    private com.amap.api.maps.LocationSource.OnLocationChangedListener locListener;

    public AmapMapPanel(Activity activity) {
        this.activity = activity;
        this.naviFlow = new AmapNaviFlow(makeNaviHost());
        this.busFlow = new AmapBusFlow(makeBusHost());
        this.forecastFlow = new AmapForecastFlow(makeForecastHost());
        this.locateFlow = new AmapLocateFlow(makeLocateHost());
        this.geocodeFlow = new AmapGeocodeFlow(makeGeocodeHost());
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

    private int color(int id) {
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

            setupLocationLayer();

            if (!visible) stopLocationLayer();
        } catch (Throwable t) {
            dlog(MapText.mapInitFailLogPrefix() + t);
            setStatus(MapText.mapInitFailPrefix() + t.getMessage());
        }
    }

    private void setupLocationLayer() {
        if (aMap == null) return;
        try {
            if (!hasLocationPermission()) return;
            ensureLocationSource();
            applyMyLocationStyle();
            dlog(MapText.blueDotOn());
        } catch (Throwable t) {
            dlog(MapText.blueDotEnableFailPrefix() + t);
        }
    }

    /** 定位源（只建一次）：activate 时才真正开持续定位，面板不可见就不开。 */
    private void ensureLocationSource() {
        if (locSource == null) {
            locSource = new com.amap.api.maps.LocationSource() {
                @Override public void activate(com.amap.api.maps.LocationSource.OnLocationChangedListener listener) {

                    if (!visible) { dlog(MapText.inactiveLog()); return; }
                    locListener = listener;
                    try {
                        if (continuousClient == null) {
                            continuousClient = new AMapLocationClient(activity.getApplicationContext());
                        }
                        AMapLocationClientOption o = new AMapLocationClientOption();
                        o.setLocationMode(AMapLocationClientOption.AMapLocationMode.Hight_Accuracy);
                        o.setOnceLocation(false);
                        o.setInterval(3000);
                        o.setNeedAddress(false);
                        continuousClient.setLocationOption(o);
                        continuousClient.setLocationListener(loc -> {
                            if (loc == null || loc.getErrorCode() != 0) return;

                            try {
                                android.location.Location l = new android.location.Location("amap");
                                l.setLatitude(loc.getLatitude());
                                l.setLongitude(loc.getLongitude());
                                l.setAccuracy(loc.getAccuracy());
                                l.setTime(System.currentTimeMillis());
                                if (locListener != null) locListener.onLocationChanged(l);
                                lastLat = loc.getLatitude();
                                lastLon = loc.getLongitude();
                                String ct = nz(loc.getCity());
                                if (!ct.isEmpty()) lastCity = ct;
                            } catch (Throwable ignored) { }
                        });
                        continuousClient.startLocation();
                    } catch (Throwable t) { dlog(MapText.blueDotLocateFailPrefix() + t); }
                }
                @Override public void deactivate() {
                    locListener = null;
                    try { if (continuousClient != null) continuousClient.stopLocation(); }
                    catch (Throwable ignored) { }
                }
            };
            aMap.setLocationSource(locSource);
        }
    }

    /** 蓝点样式：跟随定位、3s 刷新。 */
    private void applyMyLocationStyle() {
        com.amap.api.maps.model.MyLocationStyle st = new com.amap.api.maps.model.MyLocationStyle();

        st.myLocationType(com.amap.api.maps.model.MyLocationStyle.LOCATION_TYPE_LOCATE);
        st.showMyLocation(true);
        st.interval(3000);
        aMap.setMyLocationStyle(st);
        aMap.setMyLocationEnabled(true);
    }

    private void stopLocationLayer() {
        try {
            if (continuousClient != null) continuousClient.stopLocation();
        } catch (Throwable ignored) { }
        locListener = null;
    }

    Button mkSmallBtn(String text) {
        Button b = new Button(activity);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(color(R.color.text));
        try { b.setBackgroundResource(R.drawable.btn_secondary); } catch (Throwable ignored) { }
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(36)));
        return b;
    }

    Button mkToolBtn(String text, View.OnClickListener onClick) {
        Button b = new Button(activity);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(color(R.color.text));
        b.setTextSize(12);
        try { b.setBackgroundResource(R.drawable.btn_secondary); } catch (Throwable ignored) { }
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        lp.setMargins(0, 0, dp(6), 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(onClick);
        return b;
    }

    void paintToggle(Button b, boolean on) {
        if (b == null) return;
        try {
            b.setBackgroundResource(on ? R.drawable.btn_primary : R.drawable.btn_secondary);
        } catch (Throwable ignored) { }
        b.setTextColor(on ? color(R.color.onAccent) : color(R.color.text));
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

        if (!on) stopLocationLayer();
        else if (locSource != null) {
            try { aMap.setLocationSource(null); aMap.setLocationSource(locSource); } catch (Throwable ignored) { }
        }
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
        final float z = (zoom < 3f || zoom > 19f) ? 16f : zoom;
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final String[] out = new String[1];
        ui.post(() -> {
            try {
                ensurePanel();
                raisePanel();
                if (aMap == null) { out[0] = toolErr("The built-in map failed to initialize (possibly a Key or network issue)"); return; }
                LatLng ll = new LatLng(lat, lon);
                aMap.clear();
                aMap.addMarker(new MarkerOptions().position(ll).title(nz(title)).snippet(nz(sub)));
                aMap.moveCamera(CameraUpdateFactory.newLatLngZoom(ll, z));
                lastLat = lat; lastLon = lon;
                setTitle(title);
                setStatus(sub);
            } catch (Throwable t) {
                out[0] = toolErr("Failed to show the location: " + t);
            } finally {
                latch.countDown();
            }
        });
        try {
            if (!latch.await(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                return toolErr("Showing the location timed out (the main thread did not respond)");
            }
        } catch (InterruptedException ignored) { }
        return out[0];
    }

    public void search(final String keyword, final String city,
                       final java.util.function.Consumer<String> onResult) {
        search(keyword, city, null, null, onResult);
    }

    public void search(final String keyword, final String city,
                       final Double nearLat, final Double nearLon,
                       final java.util.function.Consumer<String> onResult) {
        ui.post(() -> {
            ensurePanel();
            raisePanel();
            boolean nearby = (nearLat != null && nearLon != null);
            setTitle(nearby ? MapText.nearbyTitle(keyword) : MapText.searchTitle(keyword));
            setStatus(nearby ? MapText.searchingNearby() : MapText.searching());
            AmapHolder.init(activity, apiKey);
            try {
                PoiSearch.Query q = new PoiSearch.Query(keyword, "", city == null ? "" : city);
                q.setPageSize(10);
                q.setPageNum(1);
                PoiSearch poiSearch = new PoiSearch(activity, q);
                if (nearby) {
                    LatLonPoint center = new LatLonPoint(nearLat, nearLon);
                    q.setLocation(center);
                    q.setDistanceSort(true);
                    poiSearch.setBound(new PoiSearch.SearchBound(center, 3000, true));
                }
                poiSearch.setOnPoiSearchListener(new PoiSearch.OnPoiSearchListener() {
                    @Override public void onPoiSearched(PoiResult result, int code) {
                        ui.post(() -> handlePoiResult(result, code, keyword, onResult, nearby));
                    }
                    @Override public void onPoiItemSearched(PoiItem item, int code) { }
                });
                poiSearch.searchPOIAsyn();
            } catch (Throwable t) {
                String msg = MapText.searchFailPrefix() + t.getMessage();
                setStatus(msg);
                if (onResult != null) onResult.accept(toolErr(msg));
            }
        });
    }

    private void handlePoiResult(PoiResult result, int code, String keyword,
                                 java.util.function.Consumer<String> onResult) {
        handlePoiResult(result, code, keyword, onResult, false);
    }

    private void handlePoiResult(PoiResult result, int code, String keyword,
                                 java.util.function.Consumer<String> onResult, boolean nearby) {
        try {
            List<PoiItem> items = (result == null) ? null : result.getPois();
            if (code != 1000 || items == null || items.isEmpty()) {

                suggest(keyword, tips -> reportPoiFailure(keyword, code, tips, onResult));
                return;
            }
            listBox.removeAllViews();
            JSONArray arr = new JSONArray();
            int shown = 0;
            for (int i = 0; i < items.size(); i++) {
                shown += appendPoiItem(items.get(i), arr, shown + 1);
            }
            if (listScroll != null) listScroll.setVisibility(View.VISIBLE);
            setStatus(MapText.found(arr.length(), keyword));
            if (onResult != null) onResult.accept(buildPoiResponse(arr, keyword));
        } catch (Throwable t) {
            String msg = MapText.searchErrorPrefix() + t.getMessage();
            setStatus(msg);
            if (onResult != null) onResult.accept(toolErr(msg));
        }
    }

    private void reportPoiFailure(String keyword, int code, JSONArray tips,
                                  java.util.function.Consumer<String> onResult) {
        String msg = MapText.noResult(keyword) + amapSearchHint(code);
        if (tips != null && tips.length() > 0) {
            msg += MapText.didYouMean(tips.optString(0), tips.length() > 1 ? tips.optString(1) : null);
        }
        setStatus(msg + (code == 1000 ? "" : MapText.errorCode(code)));
        if (onResult != null) {
            JSONObject o = new JSONObject();
            try {
                o.put("ok", false).put("error", msg);
                if (tips != null && tips.length() > 0) o.put("suggestions", tips);
            } catch (Throwable ignored) { }
            onResult.accept(o.toString());
        }
    }

    private int appendPoiItem(PoiItem it, JSONArray arr, int idx) throws Exception {
        if (it.getLatLonPoint() == null) return 0;
        final int idxF = idx;
        double la = it.getLatLonPoint().getLatitude();
        double lo = it.getLatLonPoint().getLongitude();

        String dStart = "", dEnd = "", dHere = "";
        if (naviFlow.routeFromLat() != null && naviFlow.routeFromLon() != null) {
            dStart = AmapGeoText.fmtDist((int) Math.round(AmapGeoText.distanceMeters(
                    naviFlow.routeFromLat(), naviFlow.routeFromLon(), la, lo)));
        }
        if (naviFlow.routeToLat() != null && naviFlow.routeToLon() != null) {
            dEnd = AmapGeoText.fmtDist((int) Math.round(AmapGeoText.distanceMeters(
                    naviFlow.routeToLat(), naviFlow.routeToLon(), la, lo)));
        }
        if (dStart.isEmpty() && dEnd.isEmpty()) {
            if (it.getDistance() > 0) dHere = AmapGeoText.fmtDist(it.getDistance());
            else if (lastLat != 0 || lastLon != 0) {
                dHere = AmapGeoText.fmtDist((int) Math.round(AmapGeoText.distanceMeters(lastLat, lastLon, la, lo)));
            }
        }

        JSONObject o = new JSONObject();
        o.put("index", idxF);
        o.put("name", nz(it.getTitle()));
        o.put("address", nz(it.getSnippet()));
        o.put("lat", la);
        o.put("lon", lo);
        if (!dStart.isEmpty()) o.put("distanceFromStart", dStart);
        if (!dEnd.isEmpty()) o.put("distanceToDestination", dEnd);
        if (!dHere.isEmpty()) o.put("distance", dHere);
        arr.put(o);

        listBox.addView(AmapPoiCardView.build(activity, idxF, it, dStart, dEnd, dHere,
                () -> selectPoi(idxF, it, la, lo)));
        return 1;
    }

    private void selectPoi(int idx, PoiItem it, double la, double lo) {
        if (listScroll != null) listScroll.setVisibility(View.GONE);
        setTitle(it.getTitle());
        setStatus(MapText.poiStatus(idx, nz(it.getSnippet())));
        lastLat = la; lastLon = lo;
        if (aMap != null) {
            aMap.clear();
            aMap.addMarker(new MarkerOptions()
                    .position(new LatLng(la, lo)).title(it.getTitle()));
            aMap.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(la, lo), 16f));
        }
    }

    private String buildPoiResponse(JSONArray arr, String keyword) throws Exception {
        return new JSONObject().put("ok", true)
                .put("count", arr.length()).put("places", arr)
                .put("note", "Already displayed in the built-in map; the user can tap a result directly. The coordinates can be passed straight to map_navigate.").toString();
    }

    private void suggest(String keyword, java.util.function.Consumer<JSONArray> cb) {
        ui.post(() -> {
            try {
                AmapHolder.init(activity, apiKey);
                com.amap.api.services.help.InputtipsQuery q =
                        new com.amap.api.services.help.InputtipsQuery(keyword, "");
                q.setType("");
                com.amap.api.services.help.Inputtips it =
                        new com.amap.api.services.help.Inputtips(activity, q);
                it.setInputtipsListener((list, code) -> ui.post(() -> {
                    JSONArray out = new JSONArray();
                    try {
                        if (code == 1000 && list != null) {
                            for (com.amap.api.services.help.Tip t : list) {
                                if (t == null) continue;
                                String n = nz(t.getName());
                                if (n.isEmpty()) continue;
                                out.put(n);
                                if (out.length() >= 3) break;
                            }
                        }
                    } catch (Throwable ignored) { }
                    if (cb != null) cb.accept(out);
                }));
                it.requestInputtipsAsyn();
            } catch (Throwable t) {
                if (cb != null) cb.accept(new JSONArray());
            }
        });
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
