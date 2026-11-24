package com.linyuan.app.tools;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住 r621：内置地图 9 个工具 schema 从 {@code tools/ToolRegistry} 整块外提到
 * {@code tools/MapToolCatalog}。工具名与顺序由已有的 schema 快照测试锁住，这里只锁结构边界：
 * 注册表不再持有 builder、外提类按原顺序装配、9 个 builder 都在新类里。
 */
public class MapToolCatalogStructureTest {

    private static final String REGISTRY = "src/main/java/com/linyuan/app/tools/ToolRegistry.java";

    private static final String CATALOG = "src/main/java/com/linyuan/app/tools/MapToolCatalog.java";

    private static String read(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return "";
    }

    @Test
    public void registryDelegatesInsteadOfBuildingMaps() {
        String src = read(REGISTRY);
        assertTrue(src.contains("MapToolCatalog.addTo(tools);"));
        assertFalse(src.contains("private static JSONObject mapOpenTool()"));
        assertFalse(src.contains("\"map_open\""));
    }

    @Test
    public void catalogKeepsAllNineBuilders() {
        String src = read(CATALOG);
        for (String name : new String[]{"mapOpenTool", "mapSearchTool", "mapRouteTool", "mapNavigateTool",
                "mapLocateTool", "mapLayerTool", "mapWeatherTool", "mapStopTool", "mapCloseTool"}) {
            assertTrue(name + " missing", src.contains("private static JSONObject " + name + "()"));
        }
    }

    @Test
    public void catalogKeepsRegistrationOrder() {
        String src = read(CATALOG);
        int prev = -1;
        for (String tool : new String[]{"mapOpenTool", "mapSearchTool", "mapRouteTool", "mapNavigateTool",
                "mapLocateTool", "mapLayerTool", "mapWeatherTool", "mapStopTool", "mapCloseTool"}) {
            int at = src.indexOf("function\", " + tool + "())");
            assertTrue("registration order broken at " + tool, at > prev);
            prev = at;
        }
    }
}