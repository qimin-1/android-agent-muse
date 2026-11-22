package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.json.JSONObject;
import org.junit.Test;

/** Behavior tests for tolerant JSON string reads. */
public class JsonTextTest {

    @Test
    public void nullObjectYieldsEmptyText() {
        assertEquals("", JsonText.text(null, "value"));
    }

    @Test
    public void missingKeyYieldsEmptyText() {
        assertEquals("", JsonText.text(new JSONObject(), "value"));
    }

    @Test
    public void plainTextIsReturnedAsIs() throws Exception {
        JSONObject o = new JSONObject().put("value", "hello");
        assertEquals("hello", JsonText.text(o, "value"));
    }

    @Test
    public void literalNullStringIsTreatedAsAbsent() throws Exception {
        JSONObject o = new JSONObject().put("value", "null");
        assertEquals("", JsonText.text(o, "value"));
    }

    @Test
    public void emptyStringStaysEmpty() throws Exception {
        JSONObject o = new JSONObject().put("value", "");
        assertEquals("", JsonText.text(o, "value"));
    }

    @Test
    public void numbersAndBooleansBecomeTheirText() throws Exception {
        JSONObject o = new JSONObject().put("count", 42).put("ok", true);
        assertEquals("42", JsonText.text(o, "count"));
        assertEquals("true", JsonText.text(o, "ok"));
    }

    @Test
    public void jsonNullValueYieldsEmptyText() throws Exception {
        JSONObject o = new JSONObject().put("value", JSONObject.NULL);
        assertEquals("", JsonText.text(o, "value"));
    }
}