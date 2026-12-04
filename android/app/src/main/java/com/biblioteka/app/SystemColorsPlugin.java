package com.biblioteka.app;

import android.os.Build;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Material You: tells the web app the accent colour Android took from the wallpaper (Android 12+), so the whole
 * interface can be coloured from it. Nothing is stored or sent anywhere; without dynamic colours it says so.
 */
@CapacitorPlugin(name = "SystemColors")
public class SystemColorsPlugin extends Plugin {

    static String hex(int color) {
        return String.format("#%06x", color & 0xFFFFFF);
    }

    @PluginMethod
    public void accent(PluginCall call) {
        JSObject out = new JSObject();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                out.put("available", true);
                out.put("seed", hex(getContext().getColor(android.R.color.system_accent1_600)));
            } catch (RuntimeException e) {
                out.put("available", false);
            }
        } else {
            out.put("available", false);
        }
        call.resolve(out);
    }
}
