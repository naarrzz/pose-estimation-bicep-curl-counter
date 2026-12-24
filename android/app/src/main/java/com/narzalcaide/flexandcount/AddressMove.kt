package com.narzalcaide.flexandcount

import android.content.Context
import android.webkit.WebResourceResponse
import android.webkit.WebView
import java.io.ByteArrayInputStream

/**
 * The site moved from naarrzz.github.io to narzangelo.com. What the page keeps on the phone (saved sets and settings)
 * is stored per address, so without this it would look gone after the update.
 *
 * Once, before the first load: open an empty page at the old address, read what was saved there, open an empty page at the
 * new address, and write it there. The app answers both empty pages itself, so this works offline too. Nothing at the new
 * address is overwritten, and the old copy stays where it is.
 */
class AddressMove(private val context: Context, private val done: () -> Unit) {
    private var saved = "{}"

    private fun prefs() = context.getSharedPreferences("move", Context.MODE_PRIVATE)
    fun needed() = !prefs().getBoolean("done", false)
    fun start(web: WebView) = web.loadUrl(OLD)

    /** The empty pages. Anything else loads as usual. */
    fun answer(url: String): WebResourceResponse? =
        if (url != OLD && url != NEW) null
        else WebResourceResponse("text/html", "utf-8", ByteArrayInputStream("<!doctype html><title>Moving</title>".toByteArray()))

    /** True when the finished page was one of the empty ones. */
    fun finished(web: WebView, url: String?): Boolean {
        when (url) {
            OLD -> web.evaluateJavascript(READ) { json ->
                saved = json?.takeIf { it.startsWith("{") } ?: "{}"
                if (saved == "{}") finish(true) else web.loadUrl(NEW)
            }
            NEW -> web.evaluateJavascript("($WRITE)($saved)") { ok -> finish(ok == "true") }
            else -> return false
        }
        return true
    }

    // Not saved as done when the write failed (storage full): it tries again on the next open.
    private fun finish(ok: Boolean) {
        if (ok) prefs().edit().putBoolean("done", true).apply()
        done()
    }

    private companion object {
        const val OLD = "https://naarrzz.github.io/__move"
        const val NEW = "https://narzangelo.com/__move"
        const val READ = "(function(){var o={};for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);" +
            "if(/^fc-/.test(k))o[k]=localStorage.getItem(k)}return o})()"
        const val WRITE = "function(o){try{for(var k in o)if(localStorage.getItem(k)===null)localStorage.setItem(k,o[k]);" +
            "return true}catch(e){return false}}"
    }
}
