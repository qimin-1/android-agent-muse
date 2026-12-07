package com.linyuan.app.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住 r626 对 AmapMapPanel 的五向拆分：导航、公交、天气、定位、地理编码各成一个类，
 * 卡片与距离换算两个纯工具独立；面板只保留公开入口的委托与 Host 适配器工厂。
 *
 * <p>这条边界的意义：面板从 1,863 行降到阈值内，而每个流程仍能在自己的文件里被逐段钉住；
 * 适配器工厂必须保持短小，否则「构造函数/工厂又变成第二个上帝方法」。
 */
public class AmapPanelSplitStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/ui/AmapMapPanel.java";

    private static final String[] FLOWS = {
            "AmapNaviFlow", "AmapBusFlow", "AmapForecastFlow",
            "AmapLocateFlow", "AmapGeocodeFlow", "AmapGeoText", "AmapPoiCardView",
    };

    private static List<String> lines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    List<String> out = new ArrayList<String>();
                    for (String line : text.split("\n", -1)) {
                        out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
                    }
                    return out;
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    @Test
    public void panelStaysUnderTheLineLimit() {
        int n = lines(PANEL).size();
        assertTrue("AmapMapPanel is " + n + " lines", n <= 1000);
    }

    @Test
    public void everyFlowFileExistsAndIsSelfContained() {
        for (String name : FLOWS) {
            List<String> src = lines("src/main/java/com/linyuan/app/ui/" + name + ".java");
            assertTrue(name + " is a shell", src.size() > 20);
            String all = String.join("\n", src);
            assertTrue(name + " must be package-private", all.contains("final class " + name));
        }
    }

    @Test
    public void panelOnlyKeepsThinEntryPoints() {
        String all = String.join("\n", lines(PANEL))
                + "\n" + String.join("\n", lines("src/main/java/com/linyuan/app/ui/AmapSearchFlow.java"));
        assertTrue(all.contains("naviFlow.route(fromLat, fromLon, toLat, toLon, mode, onResult);"));
        assertTrue(all.contains("naviFlow.navigateTo(fromLat, fromLon, toLat, toLon, mode, onResult);"));
        assertTrue(all.contains("naviFlow.stopNavi(note);"));
        assertTrue(all.contains("busFlow.routeBus(fromLat, fromLon, toLat, toLon, onResult);"));
        assertTrue(all.contains("forecastFlow.weather(city, onResult);"));
        assertTrue(all.contains("locateFlow.locateMe(onResult);"));
        assertTrue(all.contains("geocodeFlow.geocodeTo(address, city, onResult, onFail);"));
        assertTrue(all.contains("geocodeFlow.firstPlaceOf(keyword, city, onResult, onFail);"));
        assertTrue(all.contains("AmapPoiCardView.build(p.activity, idxF, it, dStart, dEnd, dHere,"));
        // 搬走的东西不许回来
        for (String gone : new String[]{"SimpleNaviListener", "AMapNaviViewListener", "WeatherSearch",
                "GeocodeSearch", "startLocationOnce", "appendBusStep", "turnText("}) {
            assertFalse(gone + " must not be back in the panel", all.contains(gone));
        }
    }

    @Test
    public void hostFactoriesStayShort() {
        List<String> src = lines(PANEL);
        String[] names = {"makeNaviHost", "makeBusHost", "makeForecastHost", "makeLocateHost", "makeGeocodeHost"};
        for (String name : names) {
            int at = -1;
            for (int i = 0; i < src.size(); i++) {
                if (src.get(i).contains(name + "() {")) at = i;
            }
            assertTrue(name + " not found", at >= 0);
            int depth = 0;
            int end = at;
            for (int i = at; i < src.size(); i++) {
                depth += count(src.get(i), '{') - count(src.get(i), '}');
                if (depth == 0) { end = i; break; }
            }
            int n = end - at + 1;
            assertTrue(name + " is " + n + " lines", n <= 30);
        }
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }
}