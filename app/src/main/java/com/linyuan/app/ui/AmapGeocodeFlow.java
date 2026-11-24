package com.linyuan.app.ui;

import android.app.Activity;
import android.os.Handler;

import com.amap.api.services.core.LatLonPoint;
import com.amap.api.services.core.PoiItem;
import com.amap.api.services.geocoder.GeocodeQuery;
import com.amap.api.services.geocoder.GeocodeResult;
import com.amap.api.services.geocoder.GeocodeSearch;
import com.amap.api.services.geocoder.RegeocodeResult;
import com.amap.api.services.poisearch.PoiResult;
import com.amap.api.services.poisearch.PoiSearch;
import com.linyuan.app.core.AmapHolder;

import java.util.List;

/** 地址→坐标、关键词→首个坐标（r626 从 AmapMapPanel 外提）。 */
final class AmapGeocodeFlow {

    interface Host {
        Activity activity();

        Handler ui();

        String apiKey();

        String searchHint(int code);
    }

    private final Host host;

    AmapGeocodeFlow(Host host) {
        this.host = host;
    }

    void geocodeTo(final String address, final String city,
                   final java.util.function.Consumer<double[]> onResult,
                   final java.util.function.Consumer<String> onFail) {
        host.ui().post(() -> {
            try {
                AmapHolder.init(host.activity(), host.apiKey());
                GeocodeSearch gs = new GeocodeSearch(host.activity());
                gs.setOnGeocodeSearchListener(new GeocodeSearch.OnGeocodeSearchListener() {
                    @Override public void onRegeocodeSearched(RegeocodeResult r, int code) { }
                    @Override public void onGeocodeSearched(GeocodeResult r, int code) {
                        host.ui().post(() -> {
                            try {
                                if (code == 1000 && r != null && r.getGeocodeAddressList() != null
                                        && !r.getGeocodeAddressList().isEmpty()) {
                                    LatLonPoint p = r.getGeocodeAddressList().get(0).getLatLonPoint();
                                    if (onResult != null) onResult.accept(new double[]{p.getLatitude(), p.getLongitude()});
                                } else {
                                    if (onFail != null) onFail.accept("Cannot find \"" + address + "\" (code=" + code + ") "
                                            + host.searchHint(code));
                                }
                            } catch (Throwable t) {
                                if (onFail != null) onFail.accept("Geocoding error: " + t);
                            }
                        });
                    }
                });
                gs.getFromLocationNameAsyn(new GeocodeQuery(address, city == null ? "" : city));
            } catch (Throwable t) {
                if (onFail != null) onFail.accept("Geocoding failed: " + t);
            }
        });
    }

    void firstPlaceOf(final String keyword, final String city,
                      final java.util.function.Consumer<double[]> onResult,
                      final java.util.function.Consumer<String> onFail) {
        host.ui().post(() -> {
            try {
                AmapHolder.init(host.activity(), host.apiKey());
                PoiSearch.Query q = new PoiSearch.Query(keyword, "", city == null ? "" : city);
                q.setPageSize(5);
                q.setPageNum(1);
                PoiSearch poiSearch = new PoiSearch(host.activity(), q);
                poiSearch.setOnPoiSearchListener(new PoiSearch.OnPoiSearchListener() {
                    @Override public void onPoiSearched(PoiResult result, int code) {
                        host.ui().post(() -> {
                            try {
                                List<PoiItem> items = (result == null) ? null : result.getPois();
                                if (code == 1000 && items != null && !items.isEmpty()
                                        && items.get(0).getLatLonPoint() != null) {
                                    LatLonPoint p = items.get(0).getLatLonPoint();
                                    if (onResult != null) onResult.accept(new double[]{p.getLatitude(), p.getLongitude()});
                                } else {
                                    if (onFail != null) onFail.accept("No search results for \"" + keyword + "\" (code=" + code + ") "
                                            + host.searchHint(code));
                                }
                            } catch (Throwable t) {
                                if (onFail != null) onFail.accept("Search error: " + t);
                            }
                        });
                    }
                    @Override public void onPoiItemSearched(PoiItem item, int code) { }
                });
                poiSearch.searchPOIAsyn();
            } catch (Throwable t) {
                if (onFail != null) onFail.accept("Search failed: " + t);
            }
        });
    }
}