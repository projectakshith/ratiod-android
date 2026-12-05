package com.ratiod.portalprobe.compat;

/**
 * A single request to one of the native services. Holds the arguments and
 * reports back through a callback, the way a Capacitor PluginCall used to.
 */
public class PluginCall {
    public interface Callback {
        void onResolve(JSObject result);
        void onReject(String message);
    }

    private final JSObject data;
    private final Callback callback;
    private volatile boolean settled = false;

    public PluginCall(JSObject data, Callback callback) {
        this.data = data != null ? data : new JSObject();
        this.callback = callback;
    }

    public JSObject getData() { return data; }

    public String getString(String key) { return data.getString(key, null); }

    public String getString(String key, String defaultValue) { return data.getString(key, defaultValue); }

    public JSObject getObject(String key) { return data.getJSObject(key); }

    public void resolve() { resolve(new JSObject()); }

    public void resolve(JSObject result) {
        if (settled) return;
        settled = true;
        callback.onResolve(result != null ? result : new JSObject());
    }

    public void reject(String message) {
        if (settled) return;
        settled = true;
        callback.onReject(message != null ? message : "Unknown error");
    }
}
