package com.linyuan.app.tools;

import org.json.JSONArray;
import org.json.JSONObject;

/** 内置地图的 9 个工具 schema（r621 从 ToolRegistry 整块外提，输出逐字不变）。 */
final class MapToolCatalog {

    private MapToolCatalog() { }

    static void addTo(JSONArray tools) {
        try {
            tools.put(new JSONObject().put("type", "function").put("function", mapOpenTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapSearchTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapRouteTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapNavigateTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapLocateTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapLayerTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapWeatherTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapStopTool()));
            tools.put(new JSONObject().put("type", "function").put("function", mapCloseTool()));
        } catch (Exception ignored) { }
    }

    private static JSONObject mapOpenTool() throws Exception {
        JSONObject mOpen = new JSONObject();
    mOpen.put("name", "map_open");
    mOpen.put("description", "Show a location on the app's **built-in map** (the map view comes to the foreground so the user sees it directly)."
            + "This map is drawn by the app itself — no other app is opened."
            + "center accepts a place name (e.g. \"上海外滩\" (the Shanghai Bund)), \"latitude,longitude\" coordinates, or can be left empty for the user's current location."
            + "Use this whenever you just want to show the user a map, or where some place is.");
    JSONObject moP = new JSONObject();
    moP.put("center", new JSONObject().put("type", "string")
            .put("description", "The place to show: place name / \"latitude,longitude\" / empty = current location"));
    moP.put("zoom", new JSONObject().put("type", "number")
            .put("description", "Optional: zoom level 3~19, default 16 (higher = closer)"));
    mOpen.put("parameters", new JSONObject().put("type", "object").put("properties", moP));
        return mOpen;
    }

    private static JSONObject mapSearchTool() throws Exception {
        JSONObject mSearch = new JSONObject();
    mSearch.put("name", "map_search");
    mSearch.put("description", "Find places by keyword on the built-in map. Results are **listed on the map for the user to tap**,"
            + "and each result's name/address/coordinates are also returned to you."
            + "Good for \"find a gas station nearby\" / \"where is such-and-such store\"; once you have coordinates you can navigate straight there with map_navigate."
            + "city is optional (e.g. \"杭州\" (Hangzhou)) and makes results more accurate."
            + "nearby=true means **search around the user**: sorted nearest-first, with distances included."
            + "Use it when the user asks for something nearby / the closest one / what's around.");
    JSONObject msP = new JSONObject();
    msP.put("query", new JSONObject().put("type", "string").put("description", "Keyword for the place to find, e.g. \"人民广场\" (People's Square), \"加油站\" (gas station), \"星巴克\" (Starbucks)"));
    msP.put("city", new JSONObject().put("type", "string").put("description", "Optional: restrict to a city, e.g. \"杭州\" (Hangzhou)"));
    msP.put("nearby", new JSONObject().put("type", "boolean")
            .put("description", "true=search near the user's current location (sorted by distance, distances included); default false=keyword search across the whole region"));
    mSearch.put("parameters", new JSONObject().put("type", "object").put("properties", msP)
            .put("required", new JSONArray().put("query")));
        return mSearch;
    }

    private static JSONObject mapRouteTool() throws Exception {
        JSONObject mRoute = new JSONObject();
    mRoute.put("name", "map_route");
    mRoute.put("description", "**Draw a route** on the built-in map (origin → destination, with distance and estimated time); display only, navigation does not start."
            + "Use it to preview how to get somewhere and how far it is."
            + "from / to both accept a place name or \"latitude,longitude\"; leave from empty for the user's current location."
            + "mode: drive=driving (default) / walk=walking / ride=cycling / bus=transit."
            + "bus returns a transit plan (which lines, boarding/alighting stops, walking legs, fare) and draws it on the map.");
    JSONObject mrP = new JSONObject();
    mrP.put("from", new JSONObject().put("type", "string").put("description", "Origin: place name or \"latitude,longitude\"; empty = user's current location"));
    mrP.put("to", new JSONObject().put("type", "string").put("description", "Destination: place name or \"latitude,longitude\""));
    mrP.put("mode", new JSONObject().put("type", "string")
            .put("enum", new JSONArray().put("drive").put("walk").put("ride").put("bus"))
            .put("description", "drive=driving / walk=walking / ride=cycling / bus=transit"));
    mRoute.put("parameters", new JSONObject().put("type", "object").put("properties", mrP)
            .put("required", new JSONArray().put("to")));
        return mRoute;
    }

    private static JSONObject mapNavigateTool() throws Exception {
        JSONObject mNavi = new JSONObject();
    mNavi.put("name", "map_navigate");
    mNavi.put("description", "**Start navigation** to a destination on the built-in map: the UI enters navigation mode"
            + "with turn-by-turn prompts, remaining distance/time and voice announcements — the user never has to switch to another app."
            + "Destination to accepts a place name or \"latitude,longitude\"; leave from empty to start from the user's current location."
            + "Currently **only driving (drive) supports turn-by-turn navigation**;"
            + "walk/ride degrade to \"draw the route on the map + report distance and time\", not turn-by-turn."
            + "Use map_stop to end navigation.");
    JSONObject mnP = new JSONObject();
    mnP.put("to", new JSONObject().put("type", "string").put("description", "Destination: place name or \"latitude,longitude\""));
    mnP.put("from", new JSONObject().put("type", "string").put("description", "Optional: origin; empty = user's current location"));
    mnP.put("mode", new JSONObject().put("type", "string")
            .put("enum", new JSONArray().put("drive").put("walk").put("ride"))
            .put("description", "drive=turn-by-turn driving navigation (default) / walk=walking (route drawn only) / ride=cycling (route drawn only)"));
    mNavi.put("parameters", new JSONObject().put("type", "object").put("properties", mnP)
            .put("required", new JSONArray().put("to")));
        return mNavi;
    }

    private static JSONObject mapLocateTool() throws Exception {
        JSONObject mLocate = new JSONObject();
    mLocate.put("name", "map_locate");
    mLocate.put("description", "Mark **the user's current location** on the map and return its address and coordinates."
            + "Requires location permission; without it, the permission request is prompted on the spot and the outcome is reported back truthfully.");
    mLocate.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        return mLocate;
    }

    private static JSONObject mapLayerTool() throws Exception {
        JSONObject mLayer = new JSONObject();
    mLayer.put("name", "map_layer");
    mLayer.put("description", "Toggle display layers on the built-in map: live traffic (where it's congested) and satellite imagery (real photos)."
            + "Turn on traffic when the user asks about congestion/traffic conditions; turn on satellite when they want the satellite/real-scenery view."
            + "Pass on=false to turn a layer off.");
    JSONObject mlP = new JSONObject();
    mlP.put("layer", new JSONObject().put("type", "string")
            .put("enum", new JSONArray().put("traffic").put("satellite"))
            .put("description", "traffic=live traffic / satellite=satellite imagery"));
    mlP.put("on", new JSONObject().put("type", "boolean")
            .put("description", "true=on, false=off; omitted=toggle (turn off if on, on if off)"));
    mLayer.put("parameters", new JSONObject().put("type", "object").put("properties", mlP)
            .put("required", new JSONArray().put("layer")));
        return mLayer;
    }

    private static JSONObject mapWeatherTool() throws Exception {
        JSONObject mWeather = new JSONObject();
    mWeather.put("name", "map_weather");
    mWeather.put("description", "Check the weather: current conditions (temperature/sky/wind/humidity) plus a multi-day forecast."
            + "Leave city empty to use the user's city (requires a prior location fix, or the user having said which city they're in)."
            + "Use it when the user asks whether it's hot today / cold tomorrow / should bring an umbrella / how the weather is.");
    JSONObject mwP = new JSONObject();
    mwP.put("city", new JSONObject().put("type", "string")
            .put("description", "Optional: city name (e.g. \"杭州\" (Hangzhou), \"北京\" (Beijing)). Empty = the user's city"));
    mWeather.put("parameters", new JSONObject().put("type", "object").put("properties", mwP));
        return mWeather;
    }

    private static JSONObject mapStopTool() throws Exception {
        JSONObject mStop = new JSONObject();
    mStop.put("name", "map_stop");
    mStop.put("description", "End navigation on the built-in map (back to map browsing; the map panel stays open).");
    mStop.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        return mStop;
    }

    private static JSONObject mapCloseTool() throws Exception {
        JSONObject mClose = new JSONObject();
    mClose.put("name", "map_close");
    mClose.put("description", "Close the built-in map panel and return to the chat page.");
    mClose.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        return mClose;
    }
}