package com.gaspari.gridiron.nfl;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Lets the web app hand the home-screen widget its latest standings or playoff matchups. */
@CapacitorPlugin(name = "GridironWidget")
public class GridironWidgetPlugin extends Plugin {
    @PluginMethod
    public void update(PluginCall call) {
        String data = call.getString("data");
        if (data == null) {
            call.reject("No widget data");
            return;
        }
        GridironWidget.store(getContext(), data);
        GridironWidget.refreshAll(getContext());
        call.resolve();
    }
}
