package com.linyuan.app.tools;

import com.linyuan.app.core.AppSettings;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 锁住工具清单的名字与顺序：拆分 build() 时行为必须完全一致。 */
public class ToolRegistryTest {

    private static List<String> names(JSONArray tools) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < tools.length(); i++) {
            JSONObject item = tools.optJSONObject(i);
            JSONObject fn = item == null ? null : item.optJSONObject("function");
            if (fn != null) out.add(fn.optString("name"));
        }
        return out;
    }

    @Test
    public void assistantToolListIsStable() {
        AppSettings s = new AppSettings();
        assertEquals("map_open,map_search,map_route,map_navigate,map_locate,map_layer,map_weather,map_stop,map_close,create_task,list_tasks,manage_task,manage_memory,self_note,search_sessions,read_memory_library,perception,read_phone_history,open_maps_app,send_sms,browser_open,browser_search,browser_read,browser_click,browser_links,browser_type,browser_back,browser_close,phone_status,media_control,contacts,take_screenshot,list_group_rooms,read_group_chat,save_document,generate_image,list_image_models,schedule_self,get_device_status,flashlight,open_app,make_call,read_photos,set_volume,set_brightness,set_dnd,set_alarm,list_apps,read_sms,list_contacts,read_calendar,add_calendar_event,get_system_info,accessibility,tap_script,app_control,file_manager", String.join(",", names(ToolRegistry.build(s, true))));
    }

    @Test
    public void mainChatToolListIsStable() {
        AppSettings s = new AppSettings();
        assertEquals("map_open,map_search,map_route,map_navigate,map_locate,map_layer,map_weather,map_stop,map_close,create_task,list_tasks,manage_task,manage_memory,search_sessions,perception,read_phone_history,open_maps_app,send_sms,browser_open,browser_search,browser_read,browser_click,browser_links,browser_type,browser_back,browser_close,phone_status,media_control,contacts,take_screenshot,list_group_rooms,read_group_chat,save_document,generate_image,list_image_models,diary,web_link,get_device_status,flashlight,open_app,make_call,read_photos,set_volume,set_brightness,set_dnd,set_alarm,list_apps,read_sms,list_contacts,read_calendar,add_calendar_event,get_system_info,accessibility,tap_script,dsh_computer,app_control,file_manager", String.join(",", names(ToolRegistry.build(s, false))));
    }

    private static String canonical(Object v) throws Exception {
        if (v instanceof JSONObject) {
            JSONObject o = (JSONObject) v;
            List<String> keys = new ArrayList<>();
            for (Iterator<String> it = o.keys(); it.hasNext(); ) keys.add(it.next());
            Collections.sort(keys);
            StringBuilder b = new StringBuilder("{");
            for (String k : keys) {
                if (b.length() > 1) b.append(",");
                b.append(JSONObject.quote(k)).append(":").append(canonical(o.get(k)));
            }
            return b.append("}").toString();
        }
        if (v instanceof JSONArray) {
            JSONArray a = (JSONArray) v;
            StringBuilder b = new StringBuilder("[");
            for (int i = 0; i < a.length(); i++) {
                if (i > 0) b.append(",");
                b.append(canonical(a.get(i)));
            }
            return b.append("]").toString();
        }
        if (v instanceof String) return JSONObject.quote((String) v);
        return String.valueOf(v);
    }

    private static String sha256(String s) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(s.getBytes("UTF-8"));
        StringBuilder b = new StringBuilder();
        for (byte x : d) b.append(String.format("%02x", x));
        return b.toString();
    }

    /** 地图 9 个工具的参数 schema 快照：拆 addMapTools 时参数不能变一个字。 */
    @Test
    public void mapToolSchemasAreStable() throws Exception {
        JSONArray tools = ToolRegistry.build(new AppSettings(), true);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < tools.length(); i++) {
            JSONObject fn = tools.getJSONObject(i).getJSONObject("function");
            String name = fn.getString("name");
            if (name.startsWith("map_")) out.add(name + "=" + sha256(canonical(fn)));
        }
        assertEquals("map_open=de3ce73eb4fe859d41d8912816823825ecc50bee58c35fb2afde661360519d23,"
                + "map_search=9e7684da6d436e94dbc897a6b6ccf38c78556c7fd50625a8fe48b4e178f2db02,"
                + "map_route=bb0ed0a25dabc70ea1f389e6c401a89c8a8d0cb4cc5232a33a77db81214576fd,"
                + "map_navigate=dd0c0c937d763abc657e0d2818c7407ed25ad0b8198cfeaf557751ab4b22fd75,"
                + "map_locate=b8a3688f7b19fe46a8352418b78f6c5fb36be361c168c85dcf2ce83b02d7bdb3,"
                + "map_layer=83cc99db02fca69b853c259263722352051d463d871470fc5553ddf834007e36,"
                + "map_weather=58c2d9462327e46635ebfe2ad675f3b2cc16ab0c44cd03837adb7573008ccd9a,"
                + "map_stop=4617d624dadfd26a9f45d2e045ebf7240e613f0d4b10f20f328f9337baab81dd,"
                + "map_close=31d8795c4764051c025606af394bb18f7684b7b032babdfd1b0f60527c8af3bc",
                String.join(",", out));
    }

    @Test
    public void memorySwitchesFilterTools() {
        AppSettings s = new AppSettings();
        List<String> assistant = names(ToolRegistry.build(s, true));
        assertTrue(assistant.contains("manage_memory"));
        assertTrue(assistant.contains("self_note"));
        assertTrue(assistant.contains("read_memory_library"));

        List<String> main = names(ToolRegistry.build(s, false));
        assertTrue(main.contains("manage_memory"));
        assertFalse(main.contains("self_note"));
        assertFalse(main.contains("read_memory_library"));

        s.memoryEnabled = false;
        assistant = names(ToolRegistry.build(s, true));
        assertFalse(assistant.contains("manage_memory"));
        assertFalse(assistant.contains("self_note"));
        main = names(ToolRegistry.build(s, false));
        assertFalse(main.contains("manage_memory"));

        s.memoryEnabled = true;
        s.useMemoryTools = false;
        main = names(ToolRegistry.build(s, false));
        assertFalse(main.contains("manage_memory"));
        assertTrue(names(ToolRegistry.build(s, true)).contains("manage_memory"));
    }
}
