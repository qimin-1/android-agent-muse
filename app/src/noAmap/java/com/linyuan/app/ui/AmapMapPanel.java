package com.linyuan.app.ui;

import android.app.Activity;

import org.json.JSONObject;

import java.util.function.Consumer;

/**
 * Stub used when the proprietary AMAP SDK is not present.
 *
 * <p>It keeps the public surface used by the tools and the Activity, but
 * every map operation reports a clear "not enabled" error.  To build with the
 * real map, download the AMAP SDK jar into app/libs/ and build without
 * -PnoAmap.
 */
public class AmapMapPanel {

    private static final String DISABLED =
            "内置地图未启用：本构建未包含高德地图 SDK（见 README 的构建说明）";

    private final Activity activity;

    public AmapMapPanel(Activity activity) {
        this.activity = activity;
    }

    public static String toolErr(String msg) {
        try {
            return new JSONObject().put("ok", false).put("error", msg).toString();
        } catch (Throwable t) {
            return "{\"ok\":false}";
        }
    }

    public void setStatusSink(Consumer<String> sink) { }

    public void setApiKey(String key) { }

    public boolean isVisible() { return false; }

    public boolean isNaviMode() { return false; }

    public double getLastLat() { return 0; }

    public double getLastLon() { return 0; }

    public void toggleTraffic() { }

    public void toggleSatellite() { }

    public void setTraffic(boolean on) { }

    public void setSatellite(boolean on) { }

    public String layerState() { return "off"; }

    public boolean isTrafficOn() { return false; }

    public boolean isSatelliteOn() { return false; }

    public void showPanel() { }

    public void hidePanel() { }

    public void goBackOrClose() { }

    public boolean handleBack() { return false; }

    public void onResume() { }

    public void onPause() { }

    public void onDestroy() { }

    public void showPoint(double lat, double lon, String title, String sub) { }

    public void showPoint(double lat, double lon, String title, String sub, float zoom) { }

    public String showPointBlocking(double lat, double lon,
                                    String title, String sub,
                                    float zoom, long timeoutMs) {
        return toolErr(DISABLED);
    }

    public void search(String keyword, String city, Consumer<String> onResult) {
        if (onResult != null) onResult.accept(toolErr(DISABLED));
    }

    public void search(String keyword, String city,
                       Double nearLat, Double nearLon,
                       Consumer<String> onResult) {
        if (onResult != null) onResult.accept(toolErr(DISABLED));
    }

    public void weather(String city, Consumer<String> onResult) {
        if (onResult != null) onResult.accept(toolErr(DISABLED));
    }

    public void route(double fromLat, double fromLon,
                      double toLat, double toLon, String mode,
                      Consumer<String> onResult) {
        if (onResult != null) onResult.accept(toolErr(DISABLED));
    }

    public void navigateTo(double fromLat, double fromLon,
                           double toLat, double toLon, String mode,
                           Consumer<String> onResult) {
        if (onResult != null) onResult.accept(toolErr(DISABLED));
    }

    public void routeBus(double fromLat, double fromLon,
                         double toLat, double toLon,
                         Consumer<String> onResult) {
        if (onResult != null) onResult.accept(toolErr(DISABLED));
    }

    public void stopNavi(String note) { }

    public boolean hasLocationPermission() { return false; }

    public void requestLocationPermission() { }

    public void locateMe(Consumer<String> onResult) {
        if (onResult != null) onResult.accept(toolErr(DISABLED));
    }

    public void geocodeTo(String address, String city,
                          Consumer<double[]> onResult,
                          Consumer<String> onFail) {
        if (onFail != null) onFail.accept(DISABLED);
    }

    public void firstPlaceOf(String keyword, String city,
                             Consumer<double[]> onResult,
                             Consumer<String> onFail) {
        if (onFail != null) onFail.accept(DISABLED);
    }
}
