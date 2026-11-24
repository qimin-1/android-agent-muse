package com.linyuan.app.ui;

import android.app.Activity;
import android.os.Handler;

import com.amap.api.maps.AMap;
import com.amap.api.maps.CameraUpdateFactory;
import com.amap.api.maps.model.LatLng;
import com.amap.api.maps.model.MarkerOptions;
import com.amap.api.maps.model.PolylineOptions;
import com.amap.api.services.core.LatLonPoint;
import com.linyuan.app.core.AmapHolder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 公交路线查询、文案拼接与线路绘制（r626 从 AmapMapPanel 外提）。 */
final class AmapBusFlow {

    interface Host {
        Activity activity();

        Handler ui();

        void ensurePanel();

        void raisePanel();

        void setTitle(String s);

        void setStatus(String s);

        AMap map();

        String apiKey();

        int dp(int v);

        String searchHint(int code);
    }

    private final Host host;

    AmapBusFlow(Host host) {
        this.host = host;
    }

    private static String nz(String s) { return s == null ? "" : s; }

    void routeBus(final double fromLat, final double fromLon,
                  final double toLat, final double toLon,
                  final java.util.function.Consumer<String> onResult) {
        host.ui().post(() -> {
            host.ensurePanel();
            host.raisePanel();
            host.setTitle(MapText.busTitle());
            host.setStatus(MapText.busQuerying());
            try {
                AmapHolder.init(host.activity(), host.apiKey());
                com.amap.api.services.route.RouteSearch rs =
                        new com.amap.api.services.route.RouteSearch(host.activity());
                com.amap.api.services.route.RouteSearch.FromAndTo fromTo =
                        new com.amap.api.services.route.RouteSearch.FromAndTo(
                                new LatLonPoint(fromLat, fromLon), new LatLonPoint(toLat, toLon));

                com.amap.api.services.route.RouteSearch.BusRouteQuery q =
                        new com.amap.api.services.route.RouteSearch.BusRouteQuery(
                                fromTo, com.amap.api.services.route.RouteSearch.BusDefault, "", 0);
                q.setCityd("");
                rs.setRouteSearchListener(new com.amap.api.services.route.RouteSearch.OnRouteSearchListener() {
                    @Override public void onBusRouteSearched(
                            com.amap.api.services.route.BusRouteResult result, int code) {
                        host.ui().post(() -> handleBusResult(result, code, onResult));
                    }
                    @Override public void onDriveRouteSearched(
                            com.amap.api.services.route.DriveRouteResult r, int c) { }
                    @Override public void onWalkRouteSearched(
                            com.amap.api.services.route.WalkRouteResult r, int c) { }
                    @Override public void onRideRouteSearched(
                            com.amap.api.services.route.RideRouteResult r, int c) { }
                });
                rs.calculateBusRouteAsyn(q);
            } catch (Throwable t) {
                String msg = MapText.busFailPrefix() + t.getMessage();
                host.setStatus(msg);
                if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
            }
        });
    }

    private void handleBusResult(com.amap.api.services.route.BusRouteResult result, int code,
                                 java.util.function.Consumer<String> onResult) {
        try {
            List<com.amap.api.services.route.BusPath> paths =
                    (result == null) ? null : result.getPaths();
            if (code != 1000 || paths == null || paths.isEmpty()) {
                reportBusFailure(onResult, code);
                return;
            }

            com.amap.api.services.route.BusPath p = paths.get(0);
            StringBuilder sb = new StringBuilder();
            appendBusHeader(sb, p);

            JSONArray segs = new JSONArray();
            int lineCount = 0;

            List<LatLng> poly = new ArrayList<>();
            List<com.amap.api.services.route.BusStep> steps = p.getSteps();
            if (steps != null) {
                for (com.amap.api.services.route.BusStep st : steps) {
                    if (st == null) continue;
                    lineCount += appendBusStep(sb, segs, poly, st);
                }
            }
            String summary = sb.toString();
            if (summary.endsWith(MapText.arrow())) summary = summary.substring(0, summary.length() - 1);

            final String fs = summary;
            drawBusRoute(poly, fs);

            if (onResult != null) onResult.accept(buildBusPayload(fs, lineCount, segs));
        } catch (Throwable t) {
            String msg = MapText.busParseFailPrefix() + t.getMessage();
            host.setStatus(msg);
            if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
        }
    }

    private void reportBusFailure(java.util.function.Consumer<String> onResult, int code) {
        String msg = MapText.noBusPlan() + host.searchHint(code);
        host.setStatus(msg + (code == 1000 ? "" : MapText.errorCode(code)));
        if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg + MapText.codeAnnotation(code)));
    }

    private void appendBusHeader(StringBuilder sb, com.amap.api.services.route.BusPath p) {
        sb.append(MapText.busSummaryHead(AmapGeoText.fmtDist(Math.round(p.getDistance())),
                (int) Math.max(1, p.getDuration() / 60)));
        if (p.getCost() > 0) sb.append(MapText.busCostTail((int) p.getCost()));
        sb.append(MapText.sentenceEnd());
    }

    private int appendBusStep(StringBuilder sb, JSONArray segs, List<LatLng> poly,
                              com.amap.api.services.route.BusStep st) {
        com.amap.api.services.route.RouteBusWalkItem walk = st.getWalk();
        if (walk != null && walk.getDistance() > 1) {
            String line = MapText.walkStepLine(AmapGeoText.fmtDist(Math.round(walk.getDistance())));
            sb.append(" ").append(line).append(MapText.arrow());
            collectPoly(walk.getPolyline(), poly);
            try { segs.put(new JSONObject().put("type", "walk")
                    .put("distance", AmapGeoText.fmtDist(Math.round(walk.getDistance())))); } catch (Throwable ignored) { }
        }

        List<com.amap.api.services.route.RouteBusLineItem> lines = st.getBusLines();
        if (lines == null || lines.isEmpty()) return 0;
        appendBusLine(sb, segs, poly, lines.get(0));
        return 1;
    }

    private void appendBusLine(StringBuilder sb, JSONArray segs, List<LatLng> poly,
                               com.amap.api.services.route.RouteBusLineItem ln) {
        String name = nz(ln.getBusLineName());
        int i = name.indexOf('(');
        if (i > 0) name = name.substring(0, i);
        String dep = ln.getDepartureBusStation() == null ? ""
                : nz(ln.getDepartureBusStation().getBusStationName());
        String arr = ln.getArrivalBusStation() == null ? ""
                : nz(ln.getArrivalBusStation().getBusStationName());
        sb.append(MapText.busStepLine(name, dep, arr, ln.getPassStationNum()));
        collectPoly(ln.getPolyline(), poly);
        try {
            JSONObject o = new JSONObject();
            o.put("type", "bus");
            o.put("line", name);
            o.put("from", dep);
            o.put("to", arr);
            o.put("stops", ln.getPassStationNum());
            segs.put(o);
        } catch (Throwable ignored) { }
    }

    private void drawBusRoute(List<LatLng> poly, String fs) {
        host.ui().post(() -> {
            AMap aMap = host.map();
            if (aMap != null && !poly.isEmpty()) {
                aMap.clear();
                aMap.addPolyline(new PolylineOptions().addAll(poly)
                        .width(14f).color(0xFF2F6BE6));

                aMap.addMarker(new MarkerOptions().position(poly.get(0)).title(MapText.startPoint()));
                aMap.addMarker(new MarkerOptions().position(poly.get(poly.size() - 1)).title(MapText.endPoint()));

                com.amap.api.maps.model.LatLngBounds.Builder bb =
                        new com.amap.api.maps.model.LatLngBounds.Builder();
                for (LatLng ll : poly) bb.include(ll);
                try {
                    aMap.moveCamera(CameraUpdateFactory.newLatLngBounds(bb.build(), host.dp(60)));
                } catch (Throwable ignored) {
                    aMap.moveCamera(CameraUpdateFactory.newLatLngZoom(poly.get(0), 12f));
                }
            }
            host.setStatus(fs);
        });
    }

    private String buildBusPayload(String fs, int lineCount, JSONArray segs) throws Exception {
        return new JSONObject().put("ok", true)
                .put("mode", "bus")
                .put("route", fs)
                .put("busLines", lineCount)
                .put("segments", segs)
                .put("note", "The bus route has been drawn on the built-in map (blue line); the user can see it directly.").toString();
    }

    private void collectPoly(List<LatLonPoint> src, List<LatLng> out) {
        if (src == null) return;
        for (LatLonPoint q : src) {
            if (q != null) out.add(new LatLng(q.getLatitude(), q.getLongitude()));
        }
    }
}