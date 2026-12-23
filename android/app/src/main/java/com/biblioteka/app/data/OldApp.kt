package com.biblioteka.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import java.io.File

/**
 * Wersja 1.x była stroną w WebView i trzymała książki w jej localStorage (adres https://localhost). Tylko WebView umie to
 * odczytać, więc raz, przy pierwszym starcie, otwieramy niewidoczną stronę pod tym samym adresem i ona oddaje zapis.
 * Strona pochodzi z [PAGE], nie z sieci; każde inne żądanie jest odrzucane. Starego zapisu nie zmieniamy ani nie kasujemy.
 */
object OldApp {
    data class Saved(val books: String?, val settings: String?)

    /** Ustawienia, które mają sens w nowej wersji. Motyw nie: 1.2 zawsze zapisywała „jasny”. */
    data class OldSettings(val language: String, val wallpaper: Boolean)

    fun exists(context: Context) = File(context.dataDir, "app_webview").isDirectory

    /** Kasuje także stary zapis („Usuń wszystkie dane”). */
    fun delete(context: Context) = File(context.dataDir, "app_webview").deleteRecursively()

    /** null = nie udało się (brak WebView, błąd strony, przekroczony czas): książki dalej leżą w starym miejscu. */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun read(context: Context): Saved? = withContext(Dispatchers.Main) {
        val parts = Parts()
        val web = runCatching { WebView(context) }.getOrNull() ?: return@withContext null
        try {
            web.settings.javaScriptEnabled = true
            web.settings.domStorageEnabled = true
            web.addJavascriptInterface(parts, "Old")
            web.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
                    if (request.url.toString() == ADDRESS) {
                        WebResourceResponse("text/html", "utf-8", PAGE.byteInputStream())
                    } else {
                        WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), "".byteInputStream())
                    }
            }
            web.loadUrl(ADDRESS)
            withTimeoutOrNull(20_000) { parts.result.await() }
        } finally {
            web.stopLoading()
            web.destroy()
        }
    }

    fun settings(text: String?): OldSettings? {
        val o = text?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() } as? JsonObject ?: return null
        return OldSettings(
            language = (o["language"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            wallpaper = (o["wallpaperColors"] as? JsonPrimitive)?.booleanOrNull ?: true,
        )
    }

    /** Skleja zapis przychodzący w kawałkach (z okładkami bywa kilkumegabajtowy). */
    class Parts {
        val result = CompletableDeferred<Saved?>()
        private val texts = HashMap<String, StringBuilder>()

        @JavascriptInterface
        @Synchronized
        fun part(key: String, text: String) {
            texts.getOrPut(key) { StringBuilder() }.append(text)
        }

        @JavascriptInterface
        @Synchronized
        fun done(error: String) {
            result.complete(if (error.isEmpty()) Saved(texts[BOOKS]?.toString(), texts[SETTINGS]?.toString()) else null)
        }
    }

    const val ADDRESS = "https://localhost/"
    private const val BOOKS = "biblioteka_books"
    private const val SETTINGS = "biblioteka_settings"

    /** Kawałek nie może się kończyć w połowie znaku zapisanego dwoma kodami (emoji), stąd przesunięcie o jeden. */
    const val PAGE = """<!doctype html><meta charset="utf-8"><script>
(function(){try{['$BOOKS','$SETTINGS'].forEach(function(k){var v=localStorage.getItem(k),p=0;if(v===null)return;
while(p<v.length){var e=Math.min(v.length,p+200000),c=v.charCodeAt(e-1);if(e<v.length&&c>=0xD800&&c<=0xDBFF)e--;Old.part(k,v.substring(p,e));p=e}});
Old.done('')}catch(x){Old.done(String(x)||'error')}})()
</script>"""
}
