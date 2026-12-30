package com.myownlauncher.szyna

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle

/**
 * The app's side of the bus: a read-only provider `content://<package>.dayfeed/cards`. The app subclasses it, answers [cards] and (optionally) [act].
 * Declare it in the manifest as exported with `android:authorities="${applicationId}.dayfeed"` (the exported-component allow-lists name it).
 * Who may call: [Access] (a known reader; same signing key when the app shares the key). Nothing can be written through it.
 */
abstract class DayFeedProvider : ContentProvider() {
    /** The cards of today, already sanitised by the owning app (a PRIVATE card carries no secret). Called on a binder thread. */
    protected abstract fun cards(context: Context): List<DayCard>

    /** The same for a caller that may see more or less than the others (null = the app itself). */
    protected open fun cards(context: Context, caller: String?): List<DayCard> = cards(context)

    /** What was done on the days since [from] (epoch day), for the goals of Plan dnia and Nawyki; nobody else may ask. */
    protected open fun gains(context: Context, from: Long): List<Gain> = emptyList()

    /** A button was pressed: do it (the app's own data) and return true when it worked. The caller was already checked. */
    protected open fun act(context: Context, cardId: String, action: String): Boolean = false

    /** Who may read this provider; an app that wants to be stricter than "the three centres" overrides it (Finanse: Minimalizm only). */
    protected open val readers: Set<String> get() = KnownApps.READERS

    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val context = requireNotNull(context)
        check(context)
        if (uri.lastPathSegment == GAINS) return gains(context, uri)
        val cursor = MatrixCursor(Codec.COLUMNS)
        cards(context, callingPackage).take(Codec.MAX_CARDS).forEach { cursor.addRow(Codec.row(it)) }
        cursor.setNotificationUri(context.contentResolver, uri(context))
        return cursor
    }

    private fun gains(context: Context, uri: Uri): Cursor {
        val caller = callingPackage
        if (caller != null && caller != context.packageName && caller !in KnownApps.PLANNERS) throw SecurityException("Szyna: $caller nie może pytać o minione dni")
        val cursor = MatrixCursor(Codec.GAIN_COLUMNS)
        val from = uri.getQueryParameter(FROM)?.toLongOrNull() ?: 0L
        gains(context, from).filter { it.day >= from }.sortedByDescending { it.day }.take(Codec.MAX_GAINS).forEach { cursor.addRow(Codec.row(it)) }
        cursor.setNotificationUri(context.contentResolver, uri(context))
        return cursor
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = requireNotNull(context)
        check(context)
        if (method != METHOD_ACT) return null
        val cardId = arg ?: return null
        val action = extras?.getString(EXTRA_ACTION) ?: return null
        val ok = act(context, cardId, action)
        if (ok) notifyChanged(context)
        return Bundle().apply { putBoolean(RESULT_OK, ok) }
    }

    private fun check(context: Context) {
        val caller = callingPackage
        val own = context.packageName
        val shared = KnownApps.byPackage(own)?.sharedKey ?: true
        val sameKey = caller != null && caller != own && context.packageManager.checkSignatures(caller, own) == PackageManager.SIGNATURE_MATCH
        if (!Access.allowed(caller, own, shared, sameKey, readers)) throw SecurityException("Szyna: ${caller ?: "?"} nie może czytać tej aplikacji")
    }

    private fun uri(context: Context) = uriOf(context.packageName)

    override fun getType(uri: Uri) = "vnd.android.cursor.dir/vnd.com.myownlauncher.szyna.card"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("tylko do odczytu")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException("tylko do odczytu")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException("tylko do odczytu")

    companion object {
        const val METHOD_ACT = "act"
        const val EXTRA_ACTION = "action"
        const val RESULT_OK = "ok"

        const val GAINS = "gains"
        const val FROM = "from"

        fun uriOf(pkg: String): Uri = Uri.parse("content://$pkg.dayfeed/cards")

        fun gainsUriOf(pkg: String, from: Long): Uri = Uri.parse("content://$pkg.dayfeed/$GAINS?$FROM=$from")

        /** Tell the readers that the cards changed (call after the app's data changed). */
        fun notifyChanged(context: Context) = context.contentResolver.notifyChange(uriOf(context.packageName), null)
    }
}
