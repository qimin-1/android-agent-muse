package com.linyuan.app.ui;

import com.amap.api.services.core.LatLonPoint;
import com.amap.api.services.core.PoiItem;
import com.amap.api.services.poisearch.PoiResult;
import com.amap.api.services.poisearch.PoiSearch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** POI 搜索与结果列表：检索、逐条算距/拼 JSON/建卡、点选定位、无结果联想。V3-014 外提。 */
final class AmapSearchFlow {

    private final AmapMapPanel p;

    AmapSearchFlow(AmapMapPanel p) {
        this.p = p;
    }

    private static String nz(String s) { return s == null ? "" : s; }

    void search(final String keyword, final String city,
                final java.util.function.Consumer<String> onResult) {
        search(keyword, city, null, null, onResult);
    }

    void search(final String keyword, final String city,
                final Double nearLat, final Double nearLon,
                final java.util.function.Consumer<String> onResult) {
        p.ui.post(() -> {
            p.ensurePanel();
            p.raisePanel();
            boolean nearby = (nearLat != null && nearLon != null);
            p.setTitle(nearby ? MapText.nearbyTitle(keyword) : MapText.searchTitle(keyword));
            p.setStatus(nearby ? MapText.searchingNearby() : MapText.searching());
            com.linyuan.app.core.AmapHolder.init(p.activity, p.apiKey);
            try {
                PoiSearch.Query q = new PoiSearch.Query(keyword, "", city == null ? "" : city);
                q.setPageSize(10);
                q.setPageNum(1);
                PoiSearch poiSearch = new PoiSearch(p.activity, q);
                if (nearby) {
                    LatLonPoint center = new LatLonPoint(nearLat, nearLon);
                    q.setLocation(center);
                    q.setDistanceSort(true);
                    poiSearch.setBound(new PoiSearch.SearchBound(center, 3000, true));
                }
                poiSearch.setOnPoiSearchListener(new PoiSearch.OnPoiSearchListener() {
                    @Override public void onPoiSearched(PoiResult result, int code) {
                        p.ui.post(() -> handlePoiResult(result, code, keyword, onResult, nearby));
                    }
                    @Override public void onPoiItemSearched(PoiItem item, int code) { }
                });
                poiSearch.searchPOIAsyn();
            } catch (Throwable t) {
                String msg = MapText.searchFailPrefix() + t.getMessage();
                p.setStatus(msg);
                if (onResult != null) {
                    onResult.accept(AmapMapPanel.toolErr(msg));
                }
            }
        });
    }

    String showPointBlocking(final double lat, final double lon,
                             final String title, final String sub,
                             float zoom, long timeoutMs) {
        final float z = (zoom < 3f || zoom > 19f) ? 16f : zoom;
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final String[] out = new String[1];
        p.ui.post(() -> {
            try {
                p.ensurePanel();
                p.raisePanel();
                if (p.aMap == null) {
                    out[0] = AmapMapPanel.toolErr(
                            "The built-in map failed to initialize (possibly a Key or network issue)");
                    return;
                }
                com.amap.api.maps.model.LatLng ll =
                        new com.amap.api.maps.model.LatLng(lat, lon);
                p.aMap.clear();
                p.aMap.addMarker(new com.amap.api.maps.model.MarkerOptions()
                        .position(ll).title(nz(title)).snippet(nz(sub)));
                p.aMap.moveCamera(com.amap.api.maps.CameraUpdateFactory.newLatLngZoom(ll, z));
                p.lastLat = lat;
                p.lastLon = lon;
                p.setTitle(title);
                p.setStatus(sub);
            } catch (Throwable t) {
                out[0] = AmapMapPanel.toolErr("Failed to show the location: " + t);
            } finally {
                latch.countDown();
            }
        });
        try {
            if (!latch.await(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                return AmapMapPanel.toolErr(
                        "Showing the location timed out (the main thread did not respond)");
            }
        } catch (InterruptedException ignored) { }
        return out[0];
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
            p.listBox.removeAllViews();
            JSONArray arr = new JSONArray();
            int shown = 0;
            for (int i = 0; i < items.size(); i++) {
                shown += appendPoiItem(items.get(i), arr, shown + 1);
            }
            if (p.listScroll != null) {
                p.listScroll.setVisibility(android.view.View.VISIBLE);
            }
            p.setStatus(MapText.found(arr.length(), keyword));
            if (onResult != null) {
                onResult.accept(buildPoiResponse(arr, keyword));
            }
        } catch (Throwable t) {
            String msg = MapText.searchErrorPrefix() + t.getMessage();
            p.setStatus(msg);
            if (onResult != null) {
                    onResult.accept(AmapMapPanel.toolErr(msg));
                }
        }
    }

    private void reportPoiFailure(String keyword, int code, JSONArray tips,
                                  java.util.function.Consumer<String> onResult) {
        String msg = MapText.noResult(keyword) + p.amapSearchHint(code);
        if (tips != null && tips.length() > 0) {
            msg += MapText.didYouMean(tips.optString(0), tips.length() > 1 ? tips.optString(1) : null);
        }
        p.setStatus(msg + (code == 1000 ? "" : MapText.errorCode(code)));
        if (onResult != null) {
            JSONObject o = new JSONObject();
            try {
                o.put("ok", false).put("error", msg);
                if (tips != null && tips.length() > 0) {
                    o.put("suggestions", tips);
                }
            } catch (Throwable ignored) { }
            onResult.accept(o.toString());
        }
    }

    private int appendPoiItem(PoiItem it, JSONArray arr, int idx) throws Exception {
        if (it.getLatLonPoint() == null) {
            return 0;
        }
        final int idxF = idx;
        double la = it.getLatLonPoint().getLatitude();
        double lo = it.getLatLonPoint().getLongitude();

        String dStart = "";
        String dEnd = "";
        String dHere = "";
        if (p.naviFlow.routeFromLat() != null && p.naviFlow.routeFromLon() != null) {
            dStart = AmapGeoText.fmtDist((int) Math.round(AmapGeoText.distanceMeters(
                    p.naviFlow.routeFromLat(), p.naviFlow.routeFromLon(), la, lo)));
        }
        if (p.naviFlow.routeToLat() != null && p.naviFlow.routeToLon() != null) {
            dEnd = AmapGeoText.fmtDist((int) Math.round(AmapGeoText.distanceMeters(
                    p.naviFlow.routeToLat(), p.naviFlow.routeToLon(), la, lo)));
        }
        if (dStart.isEmpty() && dEnd.isEmpty()) {
            if (it.getDistance() > 0) {
                dHere = AmapGeoText.fmtDist(it.getDistance());
            } else if (p.lastLat != 0 || p.lastLon != 0) {
                dHere = AmapGeoText.fmtDist((int) Math.round(AmapGeoText.distanceMeters(p.lastLat, p.lastLon, la, lo)));
            }
        }

        JSONObject o = new JSONObject();
        o.put("index", idxF);
        o.put("name", nz(it.getTitle()));
        o.put("address", nz(it.getSnippet()));
        o.put("lat", la);
        o.put("lon", lo);
        if (!dStart.isEmpty()) {
            o.put("distanceFromStart", dStart);
        }
        if (!dEnd.isEmpty()) {
            o.put("distanceToDestination", dEnd);
        }
        if (!dHere.isEmpty()) {
            o.put("distance", dHere);
        }
        arr.put(o);

        p.listBox.addView(AmapPoiCardView.build(p.activity, idxF, it, dStart, dEnd, dHere,
                () -> selectPoi(idxF, it, la, lo)));
        return 1;
    }

    private void selectPoi(int idx, PoiItem it, double la, double lo) {
        if (p.listScroll != null) {
            p.listScroll.setVisibility(android.view.View.GONE);
        }
        p.setTitle(it.getTitle());
        p.setStatus(MapText.poiStatus(idx, nz(it.getSnippet())));
        p.lastLat = la;
        p.lastLon = lo;
        if (p.aMap != null) {
            p.aMap.clear();
            p.aMap.addMarker(new com.amap.api.maps.model.MarkerOptions()
                    .position(new com.amap.api.maps.model.LatLng(la, lo)).title(it.getTitle()));
            p.aMap.moveCamera(com.amap.api.maps.CameraUpdateFactory.newLatLngZoom(
                    new com.amap.api.maps.model.LatLng(la, lo), 16f));
        }
    }

    private String buildPoiResponse(JSONArray arr, String keyword) throws Exception {
        return new JSONObject().put("ok", true)
                .put("count", arr.length()).put("places", arr)
                .put("note", "Already displayed in the built-in map; the user can tap a result directly. The coordinates can be passed straight to map_navigate.").toString();
    }

    private void suggest(String keyword, java.util.function.Consumer<JSONArray> cb) {
        p.ui.post(() -> {
            try {
                com.linyuan.app.core.AmapHolder.init(p.activity, p.apiKey);
                com.amap.api.services.help.InputtipsQuery q =
                        new com.amap.api.services.help.InputtipsQuery(keyword, "");
                q.setType("");
                com.amap.api.services.help.Inputtips it =
                        new com.amap.api.services.help.Inputtips(p.activity, q);
                it.setInputtipsListener((list, code) -> p.ui.post(() -> {
                    JSONArray out = new JSONArray();
                    try {
                        if (code == 1000 && list != null) {
                            for (com.amap.api.services.help.Tip t : list) {
                                if (t == null) {
                                    continue;
                                }
                                String n = nz(t.getName());
                                if (n.isEmpty()) {
                                    continue;
                                }
                                out.put(n);
                                if (out.length() >= 3) {
                                    break;
                                }
                            }
                        }
                    } catch (Throwable ignored) { }
                    if (cb != null) {
                        cb.accept(out);
                    }
                }));
                it.requestInputtipsAsyn();
            } catch (Throwable t) {
                if (cb != null) {
                    cb.accept(new JSONArray());
                }
            }
        });
    }
}