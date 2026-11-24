package com.biblioteka.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Read-only list of the books on the "Reading" shelf for the owner's launcher (At a Glance / the "Plan dnia" page).
 * Protected by a SIGNATURE permission (only apps signed with the same key) and a package allow-list. Columns:
 * kind (always READING), title, author, current_page, last_read_at (ms, 0 = never), updated_at. Never writes.
 */
public class GlanceProvider extends ContentProvider {
    static final String PREFS = "glance";
    static final String KEY_READING = "reading";
    static final String KEY_UPDATED = "updated";
    static final Uri URI = Uri.parse("content://com.biblioteka.app.glance/reading");

    static final String[] COLUMNS = {"kind", "title", "author", "current_page", "last_read_at", "updated_at"};
    private static final String[] ALLOWED = {
        "com.myownlauncher", "com.myownlauncher.debug", "com.myownlauncher.island", "com.myownlauncher.island.debug",
    };

    @Override public boolean onCreate() { return true; }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        Context context = getContext();
        String caller = getCallingPackage();
        // null = a call from inside this app's own process.
        if (caller != null && !caller.equals(context.getPackageName()) && !allowed(caller)) {
            throw new SecurityException("Biblioteka: tylko dla MyOwnLauncher i Wyspy");
        }
        MatrixCursor cursor = new MatrixCursor(COLUMNS);
        android.content.SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long updated = prefs.getLong(KEY_UPDATED, 0L);
        try {
            JSONArray books = new JSONArray(prefs.getString(KEY_READING, "[]"));
            for (int i = 0; i < books.length(); i++) {
                JSONObject b = books.getJSONObject(i);
                cursor.addRow(new Object[] {
                    "READING", b.optString("title"), b.optString("author"), b.optInt("page", 0), b.optLong("lastReadAt", 0L), updated,
                });
            }
        } catch (Exception ignored) {
            // A damaged list is an empty list.
        }
        cursor.setNotificationUri(context.getContentResolver(), URI);
        return cursor;
    }

    private static boolean allowed(String pkg) {
        for (String a : ALLOWED) if (a.equals(pkg)) return true;
        return false;
    }

    @Override public String getType(Uri uri) { return "vnd.android.cursor.dir/vnd.com.biblioteka.app.reading"; }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException("tylko do odczytu"); }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { throw new UnsupportedOperationException("tylko do odczytu"); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { throw new UnsupportedOperationException("tylko do odczytu"); }
}
