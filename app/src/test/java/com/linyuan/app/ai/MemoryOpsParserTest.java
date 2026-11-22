package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MemoryOpsParserTest {

    private static JSONObject op(String op, long id, String store, String category, String content) throws Exception {
        JSONObject o = new JSONObject();
        o.put("op", op);
        if (id > 0) o.put("id", id);
        if (store != null) o.put("store", store);
        if (category != null) o.put("category", category);
        o.put("content", content);
        return o;
    }

    @Test public void parsesOpsWithExplicitStore() throws Exception {
        JSONArray ops = new JSONArray();
        ops.put(op("add", 0, "self", "情感", "我记得那次日落"));
        JSONObject root = new JSONObject().put("ops", ops);
        List<MemoryOpsParser.MemoryOp> out = new ArrayList<>();
        MemoryOpsParser.parse(root, out, new ArrayList<>());
        assertEquals(1, out.size());
        assertEquals("add", out.get(0).op);
        assertEquals("self", out.get(0).store);
        assertEquals("情感", out.get(0).category);
    }

    @Test public void fallsBackToFirstPersonSubject() throws Exception {
        JSONArray ops = new JSONArray();
        ops.put(op("add", 0, null, "偏好", "I like quiet mornings"));
        ops.put(op("add", 0, null, "偏好", "用户喜欢安静"));
        JSONObject root = new JSONObject().put("ops", ops);
        List<MemoryOpsParser.MemoryOp> out = new ArrayList<>();
        MemoryOpsParser.parse(root, out, new ArrayList<>());
        assertEquals(2, out.size());
        assertEquals("self", out.get(0).store);
        assertEquals("身份", out.get(0).category);   // self 维度里没有"偏好"
        assertEquals("memory", out.get(1).store);
        assertEquals("偏好", out.get(1).category);
    }

    @Test public void dropsUnsupportedAndIncompleteOps() throws Exception {
        JSONArray ops = new JSONArray();
        ops.put(op("delete", 1, null, null, "删掉这条"));
        ops.put(op("add", 0, null, null, "  "));
        ops.put(op("update", 0, null, null, "没有 id 的更新"));
        ops.put(op("update", 7, "memory", "笔记", "有 id 的更新"));
        ops.put(op("merge", 8, "memory", "笔记", "有 id 的合并"));
        JSONObject root = new JSONObject().put("ops", ops);
        List<MemoryOpsParser.MemoryOp> out = new ArrayList<>();
        MemoryOpsParser.parse(root, out, new ArrayList<>());
        assertEquals(2, out.size());
        assertEquals(7, out.get(0).id);
        assertEquals(8, out.get(1).id);
    }

    @Test public void parsesEntitiesWithDefaults() throws Exception {
        JSONArray ents = new JSONArray();
        ents.put(new JSONObject().put("name", "阿岚").put("type", "").put("attributes",
                new JSONObject().put("关系", "朋友")));
        ents.put(new JSONObject().put("name", "  "));
        JSONObject root = new JSONObject().put("entities", ents);
        List<MemoryOpsParser.EntityOp> out = new ArrayList<>();
        MemoryOpsParser.parse(root, new ArrayList<>(), out);
        assertEquals(1, out.size());
        assertEquals("阿岚", out.get(0).name);
        assertEquals("其他", out.get(0).type);
        assertTrue(out.get(0).attributes.contains("朋友"));
    }

    @Test public void missingArraysLeaveListsEmpty() throws Exception {
        List<MemoryOpsParser.MemoryOp> ops = new ArrayList<>();
        List<MemoryOpsParser.EntityOp> ents = new ArrayList<>();
        MemoryOpsParser.parse(new JSONObject(), ops, ents);
        assertTrue(ops.isEmpty());
        assertTrue(ents.isEmpty());
    }

    @Test public void firstPersonDetectorHandlesPunctuation() {
        assertTrue(MemoryOpsParser.looksFirstPerson("I am tired."));
        assertTrue(MemoryOpsParser.looksFirstPerson("- my favorite color is blue"));
        assertTrue(MemoryOpsParser.looksFirstPerson("\"I've been thinking\""));
        assertTrue(MemoryOpsParser.looksFirstPerson("I, honestly, like it"));
        assertFalse(MemoryOpsParser.looksFirstPerson("他喜欢这个"));
        assertFalse(MemoryOpsParser.looksFirstPerson("we should go"));
        assertFalse(MemoryOpsParser.looksFirstPerson(null));
    }
}
