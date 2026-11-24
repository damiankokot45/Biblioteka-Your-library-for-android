package com.biblioteka.app;

import android.content.Context;
import com.getcapacitor.JSArray;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Takes the "currently reading" list from the web app and keeps it in this app's private storage; the read-only
 * {@link GlanceProvider} hands it to the owner's launcher. Nothing is sent anywhere else.
 */
@CapacitorPlugin(name = "GlanceBridge")
public class GlanceBridgePlugin extends Plugin {

    @PluginMethod
    public void publish(PluginCall call) {
        JSArray books = call.getArray("books");
        String json = books == null ? "[]" : books.toString();
        getContext()
            .getSharedPreferences(GlanceProvider.PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(GlanceProvider.KEY_READING, json)
            .putLong(GlanceProvider.KEY_UPDATED, System.currentTimeMillis())
            .apply();
        getContext().getContentResolver().notifyChange(GlanceProvider.URI, null);
        call.resolve();
    }
}
