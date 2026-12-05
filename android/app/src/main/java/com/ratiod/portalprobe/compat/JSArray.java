package com.ratiod.portalprobe.compat;

import org.json.JSONArray;
import org.json.JSONException;

/** Minimal stand-in for Capacitor's JSArray. */
public class JSArray extends JSONArray {
    public JSArray() { super(); }

    public JSArray(String json) throws JSONException { super(json); }
}
