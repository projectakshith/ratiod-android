package com.ratiod.portalprobe.compat;

import android.content.Context;

/** Base class for the native services that used to be Capacitor plugins. */
public abstract class Plugin {
    public interface Listener {
        void onEvent(String eventName, JSObject data);
    }

    private Context context;
    private volatile Listener listener;

    public void attach(Context context) {
        this.context = context.getApplicationContext();
        load();
    }

    public void load() { }

    public Context getContext() { return context; }

    public void setListener(Listener listener) { this.listener = listener; }

    protected void notifyListeners(String eventName, JSObject data) {
        Listener l = listener;
        if (l != null) l.onEvent(eventName, data);
    }
}
