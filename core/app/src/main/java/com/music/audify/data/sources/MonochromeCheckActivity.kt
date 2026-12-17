// Cloudflare Turnstile interaction for the Monochrome source.
// The user completes the provider's own check; Audify does not solve or bypass it.
package com.music.audify.data.sources

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext

/** Full-screen, user-visible verification page, mirroring Mochy's WebCheckRunner behaviour. */
class MonochromeCheckActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private var finished = false
    private val pollToken = object : Runnable {
        override fun run() {
            val page = webView ?: return
            if (finished) return
            page.evaluateJavascript(
                "(function(){var e=document.querySelector('input[name=\\\"cf-turnstile-response\\\"],textarea[name=\\\"cf-turnstile-response\\\"]');return e&&e.value?e.value:'';})()",
            ) { value ->
                val token = runCatching { org.json.JSONTokener(value).nextValue() as? String }.getOrNull()
                if (!token.isNullOrBlank()) finishWith(token)
                else if (!finished) main.postDelayed(this, 400L)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.rgb(12, 13, 16)) }
        val page = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.userAgentString = "${settings.userAgentString} Audify/${com.music.audify.BuildConfig.VERSION_NAME}"
            settings.loadsImagesAutomatically = true
            setBackgroundColor(Color.rgb(12, 13, 16))
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    !request.url.scheme.equals("https", ignoreCase = true)
            }
        }
        webView = page
        root.addView(page, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
        // Load the provider's real challenge document directly. The previous
        // wrapper depended on a private postMessage protocol that the page is
        // not guaranteed to expose, so the WebView could appear successful
        // without ever presenting a usable challenge. This follows the
        // reference WebCheckRunner: let the provider render its own page and
        // read only its standard Turnstile response field.
        page.loadUrl(CHECK_URL)
        main.postDelayed(pollToken, 400L)
    }

    private fun finishWith(token: String?) {
        if (finished) return
        finished = true
        pending?.complete(token)
        pending = null
        launched = false
        finish()
    }

    override fun onDestroy() {
        if (!finished) {
            finished = true
            pending?.complete(null)
            pending = null
            launched = false
        }
        main.removeCallbacks(pollToken)
        webView?.apply {
            (parent as? ViewGroup)?.removeView(this)
            stopLoading()
            destroy()
        }
        webView = null
        super.onDestroy()
    }

    companion object {
        private const val CHECK_URL = "https://monochrome.st/challenge"
        private const val TAG = "AudifyMonochromeCheck"
        private const val TIMEOUT_MS = 90_000L
        @Volatile private var pending: CompletableDeferred<String?>? = null
        @Volatile private var launched = false

        /** Called from a background source request; returns only after the user passes or cancels. */
        suspend fun requestToken(context: android.content.Context): String? {
            val (deferred, shouldLaunch) = synchronized(this) {
                val current = pending?.takeIf { !it.isCompleted }
                if (current != null) current to false
                else CompletableDeferred<String?>().also { pending = it; launched = true } to true
            }
            if (shouldLaunch) {
                runCatching {
                    // The session request runs on IO; launch the visible
                    // verification Activity on Android's main thread so the
                    // user's opt-in reliably produces an immediate prompt.
                    withContext(Dispatchers.Main.immediate) {
                        context.applicationContext.startActivity(
                            android.content.Intent(context, MonochromeCheckActivity::class.java)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }.onFailure {
                    deferred.complete(null)
                    synchronized(this) { if (pending === deferred) { pending = null; launched = false } }
                }
            }
            val result = withTimeoutOrNull(TIMEOUT_MS) { deferred.await() }
            if (result == null) synchronized(this) {
                if (pending === deferred) { pending = null; launched = false }
            }
            return result
        }
    }
}
