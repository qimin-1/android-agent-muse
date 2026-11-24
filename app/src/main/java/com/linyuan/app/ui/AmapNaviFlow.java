package com.linyuan.app.ui;

import android.app.Activity;
import android.os.Handler;

import com.amap.api.maps.AMap;
import com.amap.api.maps.CameraUpdateFactory;
import com.amap.api.maps.model.BitmapDescriptorFactory;
import com.amap.api.maps.model.LatLng;
import com.amap.api.maps.model.MarkerOptions;
import com.amap.api.maps.model.PolylineOptions;
import com.amap.api.navi.AMapNavi;
import com.amap.api.navi.AMapNaviView;
import com.amap.api.navi.AMapNaviViewListener;
import com.amap.api.navi.AMapNaviViewOptions;
import com.amap.api.navi.AmapPageType;
import com.amap.api.navi.SimpleNaviListener;
import com.amap.api.navi.enums.NaviType;
import com.amap.api.navi.model.AMapCalcRouteResult;
import com.amap.api.navi.model.AMapNaviPath;
import com.amap.api.navi.model.NaviInfo;
import com.amap.api.navi.model.NaviLatLng;
import com.linyuan.app.core.AmapHolder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 路线规划与导航（r626 从 AmapMapPanel 外提）：驾车/步行/骑行算路、路线摘要与分步、
 * 导航视图进出与生命周期、导航事件监听。面板只保留公开入口的委托。
 */
final class AmapNaviFlow {

    interface Host {
        Activity activity();

        Handler ui();

        void ensurePanel();

        void raisePanel();

        void setTitle(String s);

        void setStatus(String s);

        void pushStatus(String s);

        AMap map();

        String apiKey();

        int dp(int v);

        void dlog(String msg);

        String routeFailHint(int code);

        void setLastLocation(double lat, double lon);

        void addNaviView(AMapNaviView v);

        void hideChromeForNavi();
    }

    private final Host host;

    private AMapNavi navi;
    private boolean naviReady = false;
    private Runnable pendingAction;
    private boolean naviMode = false;
    private AMapNaviView naviView;

    private Double routeFromLat = null, routeFromLon = null;
    private Double routeToLat = null, routeToLon = null;

    private String pendingMode = "drive";
    private java.util.function.Consumer<String> pendingNaviResult;
    private java.util.function.Consumer<String> pendingRouteResult;

    AmapNaviFlow(Host host) {
        this.host = host;
    }

    private static String nz(String s) { return s == null ? "" : s; }

    boolean isNaviMode() { return naviMode; }

    Double routeFromLat() { return routeFromLat; }

    Double routeFromLon() { return routeFromLon; }

    Double routeToLat() { return routeToLat; }

    Double routeToLon() { return routeToLon; }

    void onResume() {
        if (naviView != null) {
            try { naviView.onResume(); } catch (Throwable ignored) { }
        }
    }

    void onPause() {
        if (naviView != null) {
            try { naviView.onPause(); } catch (Throwable ignored) { }
        }
    }

    void destroy() {
        try {
            if (navi != null) {
                navi.stopNavi();
                navi.removeAMapNaviListener(naviListener);
            }
        } catch (Throwable ignored) { }

        navi = null;
        naviReady = false;
        try {
            if (naviView != null) {
                naviView.onDestroy();
                naviView = null;
            }
        } catch (Throwable ignored) { }
    }

    private void ensureNavi() throws Exception {
        AmapHolder.init(host.activity(), host.apiKey());
        if (navi == null) {
            navi = AMapNavi.getInstance(host.activity().getApplicationContext());
            navi.addAMapNaviListener(naviListener);
            naviReady = false;
        }
    }

    private void runWhenReady(Runnable r) {
        if (naviReady) { r.run(); return; }
        pendingAction = r;
        host.ui().postDelayed(() -> {
            if (pendingAction == r) {

                pendingAction = null;
                String msg = MapText.navNotReady();
                if (pendingNaviResult != null) { pendingNaviResult.accept(AmapMapPanel.toolErr(msg)); pendingNaviResult = null; }
                if (pendingRouteResult != null) { pendingRouteResult.accept(AmapMapPanel.toolErr(msg)); pendingRouteResult = null; }
                host.setStatus(msg);
            }
        }, 15000);
    }

    void route(final double fromLat, final double fromLon,
               final double toLat, final double toLon, final String mode,
               final java.util.function.Consumer<String> onResult) {
        host.ui().post(() -> {
            host.ensurePanel();
            host.raisePanel();
            host.setTitle(MapText.routeTitle());
            host.setStatus(MapText.routeCalculating());
            try {
                ensureNavi();
                pendingMode = mode == null ? "drive" : mode.toLowerCase();
                pendingRouteResult = onResult;
                pendingNaviResult = null;
                runWhenReady(() -> calcRoute(fromLat, fromLon, toLat, toLon));
            } catch (Throwable t) {
                String msg = MapText.routeFailPrefix() + t.getMessage();
                host.setStatus(msg);
                if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
            }
        });
    }

    void navigateTo(final double fromLat, final double fromLon,
                    final double toLat, final double toLon, final String mode,
                    final java.util.function.Consumer<String> onResult) {
        host.ui().post(() -> {
            host.ensurePanel();
            host.raisePanel();
            host.setTitle(MapText.navTitle());
            host.setStatus(MapText.navPlanning());
            try {
                ensureNavi();
                pendingMode = mode == null ? "drive" : mode.toLowerCase();
                pendingNaviResult = onResult;
                pendingRouteResult = null;
                runWhenReady(() -> calcRoute(fromLat, fromLon, toLat, toLon));
            } catch (Throwable t) {
                String msg = MapText.navFailPrefix() + t.getMessage();
                host.setStatus(msg);
                if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
            }
        });
    }

    private void calcRoute(double fromLat, double fromLon, double toLat, double toLon) {
        try {
            host.setLastLocation(toLat, toLon);

            routeFromLat = fromLat; routeFromLon = fromLon;
            routeToLat = toLat; routeToLon = toLon;
            boolean ok;
            String m = pendingMode == null ? "drive" : pendingMode;
            if ("walk".equals(m)) {
                ok = navi.calculateWalkRoute(new NaviLatLng(fromLat, fromLon), new NaviLatLng(toLat, toLon));
            } else if ("ride".equals(m)) {
                ok = navi.calculateRideRoute(new NaviLatLng(fromLat, fromLon), new NaviLatLng(toLat, toLon));
            } else {
                List<NaviLatLng> from = new ArrayList<>();
                from.add(new NaviLatLng(fromLat, fromLon));
                List<NaviLatLng> to = new ArrayList<>();
                to.add(new NaviLatLng(toLat, toLon));
                ok = navi.calculateDriveRoute(from, to, null, 0 );
            }
            if (!ok) {
                String msg = MapText.routeNotSent();
                host.setStatus(msg);
                failPending(msg);
            }
        } catch (Throwable t) {
            String msg = MapText.routeFailPrefix() + t.getMessage();
            host.setStatus(msg);
            failPending(msg);
        }
    }

    private void failPending(String msg) {
        if (pendingNaviResult != null) { pendingNaviResult.accept(AmapMapPanel.toolErr(msg)); pendingNaviResult = null; }
        if (pendingRouteResult != null) { pendingRouteResult.accept(AmapMapPanel.toolErr(msg)); pendingRouteResult = null; }
    }

    private void enterNaviView() {
        host.ensurePanel();
        if (naviView == null) {
            naviView = new AMapNaviView(host.activity());

            host.addNaviView(naviView);
            naviView.onCreate(new android.os.Bundle());
            try {
                AMapNaviViewOptions opt = naviView.getViewOptions();

                opt.setAutoLockCar(true);
                try { naviView.setNaviMode(AMapNaviView.CAR_UP_MODE); }
                catch (Throwable ignored) { }
                opt.setAutoChangeZoom(false);
                opt.setLayoutVisible(true);
                opt.setTrafficBarEnabled(true);
                opt.setSettingMenuEnabled(false);

                try { opt.setRealCrossDisplayShow(true); } catch (Throwable ignored) { }
                try { opt.setLaneInfoShow(true); } catch (Throwable ignored) { }
                try { opt.setCompassEnabled(true); } catch (Throwable ignored) { }
            } catch (Throwable t) {
                host.dlog(MapText.navViewOptionsFailPrefix() + t);
            }
            naviView.setAMapNaviViewListener(naviViewListener);
        }
        naviView.setVisibility(android.view.View.VISIBLE);
        naviMode = true;
        host.hideChromeForNavi();
        try { naviView.onResume(); } catch (Throwable ignored) { }
    }

    private void exitNaviView() {
        naviMode = false;
        if (naviView != null) {
            try { naviView.onPause(); } catch (Throwable ignored) { }
            naviView.setVisibility(android.view.View.GONE);
        }
    }

    void stopNavi(String note) {
        host.ui().post(() -> {
            try { if (navi != null) navi.stopNavi(); } catch (Throwable ignored) { }
            exitNaviView();
            host.setTitle(MapText.title());
            host.setStatus(note);
            host.pushStatus(null);
        });
    }

    private void drawPath(AMapNaviPath path) {
        AMap aMap = host.map();
        if (aMap == null || path == null) return;
        try {
            List<NaviLatLng> coords = path.getCoordList();
            if (coords == null || coords.isEmpty()) return;
            List<LatLng> pts = new ArrayList<>(coords.size());
            for (NaviLatLng n : coords) pts.add(new LatLng(n.getLatitude(), n.getLongitude()));
            aMap.clear();
            aMap.addPolyline(new PolylineOptions().addAll(pts).width(14f).color(0xFF2F6BE6));
            NaviLatLng s = path.getStartPoint(), e = path.getEndPoint();
            if (s != null) aMap.addMarker(new MarkerOptions()
                    .position(new LatLng(s.getLatitude(), s.getLongitude())).title(MapText.startPoint()));
            if (e != null) aMap.addMarker(new MarkerOptions()
                    .position(new LatLng(e.getLatitude(), e.getLongitude())).title(MapText.endPoint())
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));
            LatLng mid = new LatLng((pts.get(0).latitude + pts.get(pts.size() - 1).latitude) / 2,
                    (pts.get(0).longitude + pts.get(pts.size() - 1).longitude) / 2);
            aMap.moveCamera(CameraUpdateFactory.newLatLngZoom(mid, 12f));
        } catch (Throwable t) {
            host.dlog(MapText.drawPathFailPrefix() + t);
        }
    }

    private String pathSummary(AMapNaviPath path) {
        if (path == null) return "";
        String modeCn;
        if ("walk".equals(pendingMode)) modeCn = MapText.modeWalk();
        else if ("ride".equals(pendingMode)) modeCn = MapText.modeRide();
        else modeCn = MapText.modeDrive();
        return MapText.routeSummary(modeCn, path.getAllLength(), path.getAllTime());
    }

    private final SimpleNaviListener naviListener = new SimpleNaviListener() {
        @Override public void onInitNaviSuccess() {
            naviReady = true;
            host.dlog(MapText.engineReady());
            Runnable r = pendingAction;
            pendingAction = null;
            if (r != null) host.ui().post(r);
        }

        @Override public void onInitNaviFailure() {
            naviReady = false;
            host.dlog(MapText.engineInitFail());
            String msg = MapText.engineInitFailDetail();
            host.setStatus(msg);
            failPending(msg);
        }

        @Override public void onCalculateRouteSuccess(AMapCalcRouteResult result) {
            host.ui().post(() -> onRouteOk());
        }

        @Override public void onCalculateRouteFailure(AMapCalcRouteResult result) {
            host.ui().post(() -> {
                int code = result == null ? 0 : result.getErrorCode();
                String msg = MapText.routeFail()
                        + (result == null ? "" : MapText.codeWithDescription(code,
                        nz(result.getErrorDescription())))
                        + host.routeFailHint(code);
                host.setStatus(msg);
                failPending(msg);
            });
        }

        @Override public void onNaviInfoUpdate(NaviInfo info) {
            if (info == null) return;

            host.pushStatus(MapText.navRemaining(nz(info.getCurrentRoadName()),
                    nz(info.getNextRoadName()),
                    AmapGeoText.fmtDist(info.getPathRetainDistance()), Math.max(0, info.getPathRetainTime() / 60)));
        }

        @Override public void onArriveDestination() {
            host.ui().post(() -> {
                exitNaviView();
                host.setTitle(MapText.title());
                host.setStatus(MapText.arrived());
                host.pushStatus(null);
            });
        }

        @Override public void onEndEmulatorNavi() {
            host.ui().post(() -> {
                exitNaviView();
                host.setStatus(MapText.emulatorEnded());
                host.pushStatus(null);
            });
        }
    };

    private void onRouteOk() {
        try {
            AMapNaviPath path = (navi == null) ? null : navi.getNaviPath();
            String summary = pathSummary(path);

            JSONArray steps = buildStepList(path);
            boolean wantNavi = pendingNaviResult != null;
            String m = pendingMode == null ? "drive" : pendingMode;

            if (wantNavi && "drive".equals(m)) {
                enterNaviView();
                try { navi.startNavi(NaviType.GPS); }
                catch (Throwable t) { host.setStatus(MapText.navStartFailPrefix() + t.getMessage()); }
                if (pendingNaviResult != null) {
                    pendingNaviResult.accept(new JSONObject()
                            .put("ok", true).put("mode", "drive").put("route", summary)
                            .put("steps", steps)
                            .put("note", "Turn-by-turn navigation has started in the built-in map (with voice guidance); the user can see the navigation screen directly.").toString());
                    pendingNaviResult = null;
                }
                host.pushStatus(summary.isEmpty() ? MapText.navRunning() : summary);
            } else if (wantNavi) {

                exitNaviView();
                drawPath(path);
                host.setTitle(MapText.modeRouteTitle("walk".equals(m)));
                host.setStatus(summary);
                if (pendingNaviResult != null) {
                    pendingNaviResult.accept(new JSONObject()
                            .put("ok", true).put("mode", m).put("route", summary)
                            .put("steps", steps)
                            .put("note", "The route has been drawn on the built-in map (start / end / full route); the user can see it directly. "
                                    + "Note: the app's built-in turn-by-turn navigation only supports driving; for walking/cycling this shows the route with distance and time, not turn-by-turn guidance.").toString());
                    pendingNaviResult = null;
                }
            } else {
                exitNaviView();
                drawPath(path);
                host.setStatus(summary);
                if (pendingRouteResult != null) {
                    pendingRouteResult.accept(new JSONObject()
                            .put("ok", true).put("mode", m).put("route", summary)
                            .put("steps", steps)
                            .put("toll", path == null ? 0 : path.getTollCost())
                            .put("note", "The route has been drawn on the built-in map. To start turn-by-turn navigation (driving only), call map_navigate with the same destination.").toString());
                    pendingRouteResult = null;
                }
            }
        } catch (Throwable t) {
            String msg = MapText.routeResultFailPrefix() + t.getMessage();
            host.setStatus(msg);
            failPending(msg);
        }
    }

    private JSONArray buildStepList(AMapNaviPath path) {
        JSONArray arr = new JSONArray();
        if (path == null) return arr;
        try {
            List<com.amap.api.navi.model.AMapNaviStep> steps = path.getSteps();
            if (steps == null) return arr;
            int shown = 0;
            for (com.amap.api.navi.model.AMapNaviStep st : steps) {
                if (st == null || shown >= 12) break;

                StringBuilder roads = new StringBuilder();
                List<com.amap.api.navi.model.AMapNaviLink> links = st.getLinks();
                if (links != null) {
                    for (com.amap.api.navi.model.AMapNaviLink lk : links) {
                        if (lk == null) continue;
                        String rn = nz(lk.getRoadName()).trim();
                        if (rn.isEmpty()) continue;
                        if (roads.indexOf(rn) >= 0) continue;
                        if (roads.length() > 0) roads.append("/");
                        roads.append(rn);
                    }
                }
                JSONObject o = new JSONObject();
                String road = roads.toString();
                o.put("road", road.isEmpty() ? "(unnamed road)" : road);
                o.put("distance", AmapGeoText.fmtDist(st.getLength()));
                o.put("time", Math.max(1, st.getTime() / 60) + " min");

                o.put("turn", turnText(st.getIconType()));
                arr.put(o);
                shown++;
            }
            if (steps.size() > 12) {
                arr.put(new JSONObject().put("note", "(" + (steps.size() - 12) + " more steps follow, omitted)"));
            }
        } catch (Throwable ignored) { }
        return arr;
    }

    private static String turnText(int iconType) {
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

    private final AMapNaviViewListener naviViewListener = new AMapNaviViewListener() {
        @Override public void onNaviSetting() { }
        @Override public void onNaviCancel() { stopNavi(MapText.navExited()); }
        @Override public boolean onNaviBackClick() { stopNavi(MapText.navExited()); return true; }
        @Override public void onNaviMapMode(int i) { }
        @Override public void onNaviTurnClick() { }
        @Override public void onNextRoadClick() { }
        @Override public void onScanViewButtonClick() { }
        @Override public void onLockMap(boolean b) { }
        @Override public void onNaviViewLoaded() { }
        @Override public void onMapTypeChanged(int i) { }
        @Override public void onNaviViewShowMode(int i) { }
        @Override public void onStopSpeaking() { }
        @Override public void onViewTypeChanged(AmapPageType t) { }
        @Override public void onAMapNaviViewExit() { stopNavi(MapText.navExited()); }
        @Override public void onStrategyChanged(int i) { }
        @Override public void onBroadcastModeChanged(int i) { }
        @Override public void onDayAndNightModeChanged(int i) { }
        @Override public void onScaleAutoChanged(boolean b) { }
        @Override public void onListenToVoiceDuringCallChanged(boolean b) { }
        @Override public void onControlMusicVolumeModeChanged(int i) { }
        @Override public void onEagleChanged(boolean b) { }
        @Override public void onNaviRouteHighlightChange(long l, int i) { }
    };
}