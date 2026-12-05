package com.ratiod.portalprobe.compat;

import org.json.JSONException;
import org.json.JSONObject;

/** Minimal stand-in for Capacitor's JSObject: a JSONObject whose put() never throws. */
public class JSObject extends JSONObject {
    public JSObject() { super(); }

    public JSObject(String json) throws JSONException { super(json); }

    public static JSObject from(JSONObject source) {
        if (source == null) return null;
        if (source instanceof JSObject) return (JSObject) source;
        try {
            return new JSObject(source.toString());
        } catch (JSONException e) {
            return new JSObject();
        }
    }

    @Override
    public JSObject put(String key, Object value) {
        try { super.put(key, value == null ? JSONObject.NULL : value); } catch (JSONException ignored) { }
        return this;
    }

    @Override
    public JSObject put(String key, boolean value) {
        try { super.put(key, value); } catch (JSONException ignored) { }
        return this;
    }

    @Override
    public JSObject put(String key, int value) {
        try { super.put(key, value); } catch (JSONException ignored) { }
        return this;
    }

    @Override
    public JSObject put(String key, long value) {
        try { super.put(key, value); } catch (JSONException ignored) { }
        return this;
    }

    @Override
    public JSObject put(String key, double value) {
        try { super.put(key, value); } catch (JSONException ignored) { }
        return this;
    }

    public String getString(String key, String defaultValue) {
        Object value = opt(key);
        if (value == null || value == JSONObject.NULL) return defaultValue;
        return String.valueOf(value);
    }

    @Override
    public String getString(String key) {
        return getString(key, null);
    }

    public JSObject getJSObject(String key) {
        Object value = opt(key);
        return value instanceof JSONObject ? from((JSONObject) value) : null;
    }
}
