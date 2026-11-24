package com.linyuan.app.ui;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Handler;

import com.amap.api.location.AMapLocation;
import com.amap.api.location.AMapLocationClient;
import com.amap.api.location.AMapLocationClientOption;
import com.amap.api.maps.AMap;
import com.amap.api.maps.CameraUpdateFactory;
import com.amap.api.maps.model.BitmapDescriptorFactory;
import com.amap.api.maps.model.LatLng;
import com.amap.api.maps.model.MarkerOptions;
import com.linyuan.app.core.AmapHolder;

import org.json.JSONObject;

/** 权限、单次定位、我的位置打点与超时（r626 从 AmapMapPanel 外提）。 */
final class AmapLocateFlow {

    interface Host {
        Activity activity();

        Handler ui();

        void ensurePanel();

        void raisePanel();

        void setTitle(String s);

        void setStatus(String s);

        String apiKey();

        AMap map();

        void setLastLocation(double lat, double lon);

        void lastCity(String c);
    }

    private final Host host;
    private AMapLocationClient locClient;

    AmapLocateFlow(Host host) {
        this.host = host;
    }

    private static String nz(String s) { return s == null ? "" : s; }

    boolean hasLocationPermission() {
        try {
            return host.activity().checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED
                    || host.activity().checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    void requestLocationPermission() {
        try {

            host.activity().runOnUiThread(() -> {
                try {
                    host.activity().requestPermissions(new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION}, 0x9A17);
                } catch (Throwable ignored) { }
            });
        } catch (Throwable ignored) { }
    }

    void locateMe(final java.util.function.Consumer<String> onResult) {
        host.ui().post(() -> {
            host.ensurePanel();
            host.raisePanel();
            if (!hasLocationPermission()) {
                host.setStatus(MapText.locatingPermissionPending());
                requestLocationPermission();
                if (onResult != null) onResult.accept(AmapMapPanel.toolErr(
                        MapText.permissionHintForAgent()));
                return;
            }
            host.setStatus(MapText.locating());
            try {
                final boolean[] done = startLocationOnce(onResult);
                scheduleLocationTimeout(done, onResult);
            } catch (Throwable t) {
                String msg = MapText.locateFailPrefix() + t.getMessage();
                host.setStatus(msg);
                if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
            }
        });
    }

    /** 配好一次定位（高精度 + 只要最新 + 要地址）并启动；返回共享的完成标记。 */
    private boolean[] startLocationOnce(final java.util.function.Consumer<String> onResult) throws Exception {
        AmapHolder.init(host.activity(), host.apiKey());
        if (locClient == null) locClient = new AMapLocationClient(host.activity().getApplicationContext());
        AMapLocationClientOption opt = new AMapLocationClientOption();
        opt.setLocationMode(AMapLocationClientOption.AMapLocationMode.Hight_Accuracy);
        opt.setOnceLocationLatest(true);
        opt.setNeedAddress(true);
        locClient.setLocationOption(opt);
        final boolean[] done = new boolean[1];
        locClient.setLocationListener(loc -> {
            if (loc == null || done[0]) return;
            done[0] = true;
            stopLocalClient();
            host.ui().post(() -> onLocationFix(loc, onResult));
        });
        locClient.startLocation();
        return done;
    }

    /** 定位回调：错误码非 0 直接回报，成功则打点、改标题城市并回传经纬度 JSON。 */
    private void onLocationFix(AMapLocation loc,
                               final java.util.function.Consumer<String> onResult) {
        if (loc.getErrorCode() != 0) {
            String msg = MapText.locateFailDetail(loc.getErrorCode(), nz(loc.getErrorInfo()));
            host.setStatus(msg);
            if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
            return;
        }
        double lat = loc.getLatitude(), lon = loc.getLongitude();
        host.setLastLocation(lat, lon);
        markerMyLocation(lat, lon);
        host.setTitle(MapText.myLocationTitle());

        String ct = nz(loc.getCity());
        if (!ct.isEmpty()) host.lastCity(ct);
        host.setStatus(nz(loc.getAddress()));
        if (onResult != null) {
            try {
                onResult.accept(new JSONObject().put("ok", true)
                        .put("lat", lat).put("lon", lon)
                        .put("address", nz(loc.getAddress()))
                        .put("city", nz(loc.getCity()))
                        .put("note", "The user's current location has been marked on the built-in map.").toString());
            } catch (Throwable ignored) { }
        }
    }

    /** 在已就绪的地图上清空旧标记并把我这里标成青色、拉近到 16 级。 */
    private void markerMyLocation(double lat, double lon) {
        AMap aMap = host.map();
        if (aMap == null) return;
        LatLng ll = new LatLng(lat, lon);
        aMap.clear();
        aMap.addMarker(new MarkerOptions().position(ll).title(MapText.hereTitle())
                .icon(BitmapDescriptorFactory.defaultMarker(
                        BitmapDescriptorFactory.HUE_AZURE)));
        aMap.moveCamera(CameraUpdateFactory.newLatLngZoom(ll, 16f));
    }

    /** 15 秒还没回调就判超时，避免工具调用一直挂着。 */
    private void scheduleLocationTimeout(final boolean[] done,
                                         final java.util.function.Consumer<String> onResult) {
        host.ui().postDelayed(() -> {
            if (done[0]) return;
            done[0] = true;

            stopLocalClient();
            String msg = MapText.locateTimeout();
            host.setStatus(msg);
            if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
        }, 15000);
    }

    void stopLocalClient() {
        try {
            if (locClient != null) locClient.stopLocation();
        } catch (Throwable ignored) { }
    }

    void destroy() {
        try {
            if (locClient != null) {
                locClient.onDestroy();
                locClient = null;
            }
        } catch (Throwable ignored) { }
    }
}