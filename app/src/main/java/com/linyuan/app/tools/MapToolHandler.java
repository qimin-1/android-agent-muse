package com.linyuan.app.tools;

import com.linyuan.app.ui.AmapMapPanel;

import org.json.JSONObject;

/** 内置地图的 8 个工具：打开、搜索、图层、定位、路线/导航、天气、停止导航、关闭。 */
public final class MapToolHandler {

    public interface Host {
        /** 惰性创建并返回内置地图面板。 */
        AmapMapPanel panel();

        /** 已存在的面板，没有就返回 null（关闭/停止时不能顺手创建一个）。 */
        AmapMapPanel existingPanel();

        String waitHolder(String[] holder, long timeoutMs);

        double[] resolvePlace(String place);
    }

    private static final long LOCATE_TIMEOUT_MS = 20000L;
    private static final long ROUTE_TIMEOUT_MS = 30000L;
    private static final long WEATHER_TIMEOUT_MS = 25000L;

    private MapToolHandler() { }

    public static boolean handles(String name) {
        return name != null && name.startsWith("map_");
    }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        if ("map_open".equals(name)) return open(host, args);
        if ("map_search".equals(name)) return search(host, args);
        if ("map_layer".equals(name)) return layer(host, args);
        if ("map_locate".equals(name)) return locate(host);
        if ("map_route".equals(name) || "map_navigate".equals(name)) return route(host, name, args);
        if ("map_weather".equals(name)) return weather(host, args);
        if ("map_stop".equals(name)) return stop(host);
        if ("map_close".equals(name)) return close(host);
        return err(MapToolText.unknownTool());
    }

    private static String open(Host host, JSONObject args) throws Exception {
        String center = args.optString("center", "").trim();
        float zoom = (float) args.optDouble("zoom", 16);
        if (center.isEmpty()) {
            final String[] holder = new String[1];
            host.panel().locateMe(r -> holder[0] = r);
            String lr = host.waitHolder(holder, LOCATE_TIMEOUT_MS);
            return lr != null ? lr : AmapMapPanel.toolErr(MapToolText.locateTimeout());
        }

        double[] ll = parseLatLon(center);
        if (ll != null) {
            String r = host.panel().showPointBlocking(ll[0], ll[1], center, MapToolText.pointLabel(), zoom, 15000);
            if (r != null) return r;
            return ok(MapToolText.markedCenter(center));
        }

        PlaceResult pr = resolveWithPanel(host, center);
        if (pr.error != null) return pr.error;
        if (pr.coord == null) return AmapMapPanel.toolErr(MapToolText.placeTimeout(center));
        double[] coord = pr.coord;
        String shown = host.panel().showPointBlocking(coord[0], coord[1], center, MapToolText.shownToUser(), zoom, 15000);
        if (shown != null) return shown;
        return new JSONObject().put("ok", true).put("center", center)
                .put("lat", coord[0]).put("lon", coord[1])
                .put("note", MapToolText.openNote()).toString();
    }

    private static String search(Host host, JSONObject args) throws Exception {
        String q = args.optString("query", "").trim();
        if (q.isEmpty()) return err(MapToolText.queryRequired());
        String city = args.optString("city", "").trim();
        boolean nearby = args.optBoolean("nearby", false);
        Double nLat = null, nLon = null;
        if (nearby) {
            if (!host.panel().hasLocationPermission()) {
                host.panel().requestLocationPermission();
                return AmapMapPanel.toolErr(MapToolText.nearbyNeedsPermission());
            }
            String located = locateRaw(host);
            if (located == null) return AmapMapPanel.toolErr(MapToolText.nearbyLocateTimeout());
            try {
                JSONObject o = new JSONObject(located);
                if (!o.optBoolean("ok")) return located;
                nLat = o.optDouble("lat");
                nLon = o.optDouble("lon");
            } catch (Throwable t) {
                return AmapMapPanel.toolErr(MapToolText.locateParseFailed(t));
            }
        }
        final String[] holder = new String[1];
        host.panel().search(q, city, nLat, nLon, r -> holder[0] = r);
        String r = host.waitHolder(holder, LOCATE_TIMEOUT_MS);
        return r != null ? r : AmapMapPanel.toolErr(MapToolText.searchTimeout());
    }

    private static String layer(Host host, JSONObject args) throws Exception {
        String layer = args.optString("layer", "").trim();
        if (!"traffic".equals(layer) && !"satellite".equals(layer)) {
            return err(MapToolText.layerInvalid());
        }
        boolean hasOn = args.has("on");
        boolean on = hasOn && args.optBoolean("on", false);
        if ("traffic".equals(layer)) {
            if (!hasOn) host.panel().toggleTraffic();
            else if (on != host.panel().isTrafficOn()) host.panel().toggleTraffic();
            boolean now = host.panel().isTrafficOn();
            return new JSONObject().put("ok", true)
                    .put("layer", "traffic")
                    .put("state", now ? "on" : "off")
                    .put("note", now
                            ? MapToolText.trafficOnNote()
                            : MapToolText.trafficOffNote()).toString();
        }
        if (!hasOn) host.panel().toggleSatellite();
        else if (on != host.panel().isSatelliteOn()) host.panel().toggleSatellite();
        boolean now = host.panel().isSatelliteOn();
        return new JSONObject().put("ok", true)
                .put("layer", "satellite")
                .put("state", now ? "on" : "off")
                .put("note", now ? MapToolText.satelliteOnNote() : MapToolText.satelliteOffNote()).toString();
    }

    private static String locate(Host host) {
        final String[] holder = new String[1];
        host.panel().locateMe(r -> holder[0] = r);
        String r = host.waitHolder(holder, LOCATE_TIMEOUT_MS);
        return r != null ? r : AmapMapPanel.toolErr(MapToolText.locateTimeout());
    }

    private static String route(Host host, String name, JSONObject args) throws Exception {
        boolean wantNavi = "map_navigate".equals(name);
        String to = args.optString("to", "").trim();
        String from = args.optString("from", "").trim();
        String mode = args.optString("mode", "drive").trim();
        if (to.isEmpty()) return err(MapToolText.destinationRequired());

        double[] fromLL;
        if (!from.isEmpty()) {
            fromLL = host.resolvePlace(from);
            if (fromLL == null) return AmapMapPanel.toolErr(MapToolText.fromNotFound(from));
        } else {
            if (!host.panel().hasLocationPermission()) {
                host.panel().requestLocationPermission();
                return AmapMapPanel.toolErr(MapToolText.routeNeedsPermission());
            }
            String located = locateRaw(host);
            if (located == null) return AmapMapPanel.toolErr(MapToolText.routeLocateTimeout());
            try {
                JSONObject o = new JSONObject(located);
                if (!o.optBoolean("ok")) return located;
                fromLL = new double[]{o.optDouble("lat"), o.optDouble("lon")};
            } catch (Throwable t) {
                return AmapMapPanel.toolErr(MapToolText.locateParseFailed(t));
            }
        }

        double[] toLL = parseLatLon(to);
        if (toLL == null) {
            toLL = host.resolvePlace(to);
            if (toLL == null) return AmapMapPanel.toolErr(MapToolText.toNotFound(to));
        }

        final String[] holder = new String[1];
        if (wantNavi) {
            host.panel().navigateTo(fromLL[0], fromLL[1], toLL[0], toLL[1], mode, r -> holder[0] = r);
        } else {
            host.panel().route(fromLL[0], fromLL[1], toLL[0], toLL[1], mode, r -> holder[0] = r);
        }
        String r = host.waitHolder(holder, ROUTE_TIMEOUT_MS);
        return r != null ? r : AmapMapPanel.toolErr(MapToolText.routeTimeout());
    }

    private static String weather(Host host, JSONObject args) {
        String city = args.optString("city", "").trim();
        final String[] holder = new String[1];
        host.panel().weather(city, r -> holder[0] = r);
        String r = host.waitHolder(holder, WEATHER_TIMEOUT_MS);
        return r != null ? r : AmapMapPanel.toolErr(MapToolText.weatherTimeout());
    }

    private static String stop(Host host) throws Exception {
        AmapMapPanel panel = host.existingPanel();
        if (panel == null || !panel.isNaviMode()) return ok(MapToolText.notNavigating());
        panel.stopNavi(MapToolText.stopNaviLabel());
        return ok(MapToolText.naviStopped());
    }

    private static String close(Host host) throws Exception {
        AmapMapPanel panel = host.existingPanel();
        if (panel != null) panel.hidePanel();
        return ok(MapToolText.mapClosed());
    }

    /** 调面板定位并等结果；超时返回 null。 */
    private static String locateRaw(Host host) {
        final String[] holder = new String[1];
        host.panel().locateMe(r -> holder[0] = r);
        long deadline = System.currentTimeMillis() + LOCATE_TIMEOUT_MS;
        while (holder[0] == null && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(120); } catch (InterruptedException ignored) { }
        }
        return holder[0];
    }

    /** 用面板的地点搜索解析地名，带回面板自己的报错文案。 */
    private static PlaceResult resolveWithPanel(Host host, String place) {
        final String[] fail = new String[1];
        final double[][] coord = new double[1][];
        host.panel().firstPlaceOf(place, "", c -> coord[0] = c, msg -> fail[0] = AmapMapPanel.toolErr(msg));
        long deadline = System.currentTimeMillis() + LOCATE_TIMEOUT_MS;
        while (coord[0] == null && fail[0] == null && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(120); } catch (InterruptedException ignored) { }
        }
        return new PlaceResult(coord[0], fail[0]);
    }

    private static final class PlaceResult {
        final double[] coord;
        final String error;

        PlaceResult(double[] coord, String error) {
            this.coord = coord;
            this.error = error;
        }
    }

    /** "31.23,121.47" / "31.23 121.47" / "31.23，121.47" → [lat, lon]；不合法返回 null。 */
    public static double[] parseLatLon(String s) {
        if (s == null) return null;
        String t = s.trim().replace('，', ',').replace(' ', ',');
        if (!t.matches("-?\\d+(\\.\\d+)?(,-?\\d+(\\.\\d+)?)*")) return null;
        String[] parts = t.split(",");
        if (parts.length < 2) return null;
        try {
            double lat = Double.parseDouble(parts[0]);
            double lon = Double.parseDouble(parts[1]);
            if (Math.abs(lat) > 90 || Math.abs(lon) > 180) return null;
            return new double[]{lat, lon};
        } catch (Throwable t2) {
            return null;
        }
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}