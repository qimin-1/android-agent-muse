package com.linyuan.app.ui;

import android.app.Activity;
import android.os.Handler;

import com.amap.api.services.weather.LocalDayWeatherForecast;
import com.amap.api.services.weather.LocalWeatherForecastResult;
import com.amap.api.services.weather.LocalWeatherLive;
import com.amap.api.services.weather.LocalWeatherLiveResult;
import com.amap.api.services.weather.WeatherSearch;
import com.amap.api.services.weather.WeatherSearchQuery;
import com.linyuan.app.core.AmapHolder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** 天气实况 + 逐日预报查询与摘要（r626 从 AmapMapPanel 外提）。 */
final class AmapForecastFlow {

    interface Host {
        Activity activity();

        Handler ui();

        void ensurePanel();

        void raisePanel();

        void setTitle(String s);

        void setStatus(String s);

        String apiKey();

        String lastCity();

        void lastCity(String c);

        String searchHint(int code);
    }

    private final Host host;

    AmapForecastFlow(Host host) {
        this.host = host;
    }

    private static String nz(String s) { return s == null ? "" : s; }

    void weather(final String city, final java.util.function.Consumer<String> onResult) {
        host.ui().post(() -> {
            host.ensurePanel();
            host.raisePanel();
            host.setTitle(MapText.weatherTitle(nz(city)));
            host.setStatus(MapText.weatherQuerying());
            try {
                AmapHolder.init(host.activity(), host.apiKey());
                String c = nz(city).trim();
                if (c.isEmpty()) c = host.lastCity();
                if (c.isEmpty()) {
                    String msg = MapText.weatherNoCity();
                    host.setStatus(msg);
                    if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
                    return;
                }
                final String cityFinal = c;
                final JSONObject out = new JSONObject();
                final String[] liveErr = new String[1];

                WeatherSearchQuery liveQ = new WeatherSearchQuery(
                        cityFinal, WeatherSearchQuery.WEATHER_TYPE_LIVE);
                WeatherSearch liveSearch = new WeatherSearch(host.activity());
                liveSearch.setQuery(liveQ);
                liveSearch.setOnWeatherSearchListener(new WeatherSearch.OnWeatherSearchListener() {
                    @Override public void onWeatherLiveSearched(LocalWeatherLiveResult result, int code) {
                        if (code == 1000 && result != null && result.getLiveResult() != null) {
                            LocalWeatherLive w = result.getLiveResult();
                            try {
                                out.put("city", nz(w.getCity()));
                                out.put("weather", nz(w.getWeather()));
                                out.put("temperature", nz(w.getTemperature()) + MapText.celsius());
                                out.put("windDirection", nz(w.getWindDirection()));
                                out.put("windPower", nz(w.getWindPower()) + MapText.levelSuffix());
                                out.put("humidity", nz(w.getHumidity()) + "%");
                                out.put("reportTime", nz(w.getReportTime()));
                            } catch (Throwable ignored) { }
                        } else {
                            liveErr[0] = MapText.weatherFailPrefix() + host.searchHint(code) + MapText.codeAnnotation(code);
                        }

                        host.ui().post(() -> forecast(cityFinal, out, liveErr[0], onResult));
                    }

                    @Override public void onWeatherForecastSearched(LocalWeatherForecastResult r, int c) { }
                });
                liveSearch.searchWeatherAsyn();
            } catch (Throwable t) {
                String msg = MapText.weatherQueryFailPrefix() + t.getMessage();
                host.setStatus(msg);
                if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
            }
        });
    }

    private void forecast(String city, JSONObject out, String liveErr,
                          java.util.function.Consumer<String> onResult) {
        try {
            WeatherSearchQuery fq = new WeatherSearchQuery(
                    city, WeatherSearchQuery.WEATHER_TYPE_FORECAST);
            WeatherSearch fs = new WeatherSearch(host.activity());
            fs.setQuery(fq);
            fs.setOnWeatherSearchListener(new WeatherSearch.OnWeatherSearchListener() {
                @Override public void onWeatherLiveSearched(LocalWeatherLiveResult r, int c) { }

                @Override public void onWeatherForecastSearched(LocalWeatherForecastResult result, int code) {
                    host.ui().post(() -> applyForecastResult(out, daysOf(result, code), liveErr, onResult));
                }
            });
            fs.searchWeatherAsyn();
        } catch (Throwable t) {
            String msg = MapText.weatherForecastFailPrefix() + t.getMessage();
            host.setStatus(msg);
            if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
        }
    }

    /** 把 SDK 的逐日预报转成 JSON 数组；单日字段缺失各自吞异常，不影响其余天。 */
    private static JSONArray daysOf(LocalWeatherForecastResult result, int code) {
        JSONArray days = new JSONArray();
        if (code == 1000 && result != null && result.getForecastResult() != null
                && result.getForecastResult().getWeatherForecast() != null) {
            List<LocalDayWeatherForecast> list =
                    result.getForecastResult().getWeatherForecast();
            for (LocalDayWeatherForecast d : list) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("date", nz(d.getDate()));
                    o.put("week", nz(d.getWeek()));
                    o.put("dayWeather", nz(d.getDayWeather()));
                    o.put("nightWeather", nz(d.getNightWeather()));
                    o.put("dayTemp", MapText.celsius(nz(d.getDayTemp())));
                    o.put("nightTemp", MapText.celsius(nz(d.getNightTemp())));
                    o.put("dayWind", nz(d.getDayWindDirection()) + nz(d.getDayWindPower()) + MapText.levelSuffix());
                    days.put(o);
                } catch (Throwable ignored) { }
            }
        }
        return days;
    }

    /** 回填 forecast、判定「实况与预报皆空」并回传；否则拼一句人话摘要写进状态与 out。 */
    private void applyForecastResult(JSONObject out, JSONArray days, String liveErr,
                                     final java.util.function.Consumer<String> onResult) {
        try {
            if (days.length() > 0) out.put("forecast", days);
        } catch (Throwable ignored) { }

        boolean hasLive = out.has("weather");
        if (!hasLive && days.length() == 0) {
            String msg = liveErr != null ? liveErr : MapText.weatherNoData();
            host.setStatus(msg);
            if (onResult != null) onResult.accept(AmapMapPanel.toolErr(msg));
            return;
        }

        final String human = buildForecastSummary(out, days, hasLive);
        host.setStatus(human);
        try {
            out.put("ok", true).put("summary", human);
        } catch (Throwable ignored) { }
        if (onResult != null) onResult.accept(out.toString());
    }

    /** 摘要顺序：城市 →（有实况时）天气/温度/风向风力/湿度 →（有预报时）明天或首日的天气与温差。 */
    private static String buildForecastSummary(JSONObject out, JSONArray days, boolean hasLive) {
        StringBuilder sb = new StringBuilder();
        if (out.has("city")) sb.append(out.optString("city")).append(" ");
        if (hasLive) {
            sb.append(out.optString("weather")).append(" ")
              .append(out.optString("temperature")).append("  ")
              .append(out.optString("windDirection")).append(out.optString("windPower"))
              .append(MapText.humidityPrefix()).append(out.optString("humidity"));
        }
        if (days.length() > 0) {
            JSONObject d0 = days.optJSONObject(0);
            if (d0 != null) {
                sb.append(days.length() > 1 ? MapText.tomorrowDivider() : MapText.dayDivider())
                  .append(d0.optString("dayWeather")).append(" ")
                  .append(d0.optString("nightTemp")).append("~")
                  .append(d0.optString("dayTemp"));
            }
        }
        return sb.toString().trim();
    }
}