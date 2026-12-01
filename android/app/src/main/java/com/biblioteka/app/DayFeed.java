package com.biblioteka.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * "Szyna dnia" (koncepty/2026-12-01-razem): the book you read as a card of the day for the owner's launcher, Minimalizm and Wyspa. This project has no Kotlin, so this is
 * the Java mirror of the common provider (szyna/ in the main repository): same authority "<package>.dayfeed", same 13 columns, same caller rule (a known reader AND the
 * same signing key). Read-only; the card's only button just opens the app.
 */
public class DayFeed extends ContentProvider {
    static final String[] COLUMNS = {"id", "kind", "title", "detail", "at", "until", "effort", "state", "weight", "privacy", "actions", "open", "updated"};
    private static final String[] READERS = {
        "com.myownlauncher", "com.myownlauncher.debug", "com.myownlauncher.minimalizm", "com.myownlauncher.minimalizm.debug",
        "com.myownlauncher.island", "com.myownlauncher.island.debug",
    };

    static boolean isReader(String pkg) {
        for (String r : READERS) if (r.equals(pkg)) return true;
        return false;
    }

    @Override public boolean onCreate() { return true; }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        Context context = getContext();
        check(context);
        MatrixCursor cursor = new MatrixCursor(COLUMNS);
        List<BookCards.Book> books = new ArrayList<>();
        try {
            JSONArray list = new JSONArray(context.getSharedPreferences(GlanceProvider.PREFS, Context.MODE_PRIVATE).getString(GlanceProvider.KEY_READING, "[]"));
            for (int i = 0; i < list.length(); i++) {
                JSONObject b = list.getJSONObject(i);
                books.add(new BookCards.Book(b.optString("title"), b.optString("author"), b.optInt("page", 0), b.optLong("lastReadAt", 0L)));
            }
        } catch (Exception ignored) {
            // A damaged list is an empty list.
        }
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        for (Object[] row : BookCards.build(books, c.getTimeInMillis())) cursor.addRow(row);
        cursor.setNotificationUri(context.getContentResolver(), Uri.parse("content://" + context.getPackageName() + ".dayfeed/cards"));
        return cursor;
    }

    /** No buttons of its own: "open" is done by the reader. */
    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        check(getContext());
        Bundle out = new Bundle();
        out.putBoolean("ok", false);
        return "act".equals(method) ? out : null;
    }

    private void check(Context context) {
        String caller = getCallingPackage();
        String own = context.getPackageName();
        if (caller == null || caller.equals(own)) return;
        boolean sameKey = context.getPackageManager().checkSignatures(caller, own) == PackageManager.SIGNATURE_MATCH;
        if (!isReader(caller) || !sameKey) throw new SecurityException("Szyna: " + caller + " nie może czytać tej aplikacji");
    }

    @Override public String getType(Uri uri) { return "vnd.android.cursor.dir/vnd.com.myownlauncher.szyna.card"; }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException("tylko do odczytu"); }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { throw new UnsupportedOperationException("tylko do odczytu"); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { throw new UnsupportedOperationException("tylko do odczytu"); }
}
