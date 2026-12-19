// Cloudflare Turnstile interaction for the Monochrome source.
// The user completes the provider's own check; Audify does not solve or bypass it.
package com.music.audify.data.sources

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

/** User-visible host for Monochrome's own Turnstile check. */
class MonochromeCheckActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private var timerText: TextView? = null
    private var remainingMs = TIMEOUT_MS
    private var finished = false
    private val timerTick = object : Runnable {
        override fun run() {
            if (finished) return
            val seconds = (remainingMs / 1_000L).coerceAtLeast(0L)
            timerText?.text = "Time remaining: %02d:%02d".format(seconds / 60, seconds % 60)
            if (remainingMs > 0L) {
                remainingMs = (remainingMs - 1_000L).coerceAtLeast(0L)
                main.postDelayed(this, 1_000L)
            }
        }
    }
    private val pollToken = object : Runnable {
        override fun run() {
            val page = webView ?: return
            if (finished) return
            page.evaluateJavascript(
                "(function(){var f=document.getElementsByName('cf-turnstile-response')[0];return [f?f.value:'',document.body?document.body.scrollHeight:0];})()",
            ) { value ->
                val token = runCatching { org.json.JSONArray(value).optString(0) }.getOrNull()
                if (!token.isNullOrBlank()) finishWith(token)
                else if (!finished) main.postDelayed(this, 400L)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        active = this
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(12, 13, 16))
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(22), 0, dp(22))
            setBackgroundColor(Color.rgb(28, 30, 35))
        }
        card.addView(TextView(this).apply {
            text = "Verify Monochrome"
            textSize = 18f
            setTextColor(Color.WHITE)
            setPadding(dp(20), 0, dp(20), 0)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        card.addView(TextView(this).apply {
            text = "Complete the security check below to enable Monochrome. Keep this screen open while it loads."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(dp(20), dp(8), dp(20), dp(16))
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        timerText = TextView(this).apply {
            text = "Time remaining: 02:00"
            textSize = 13f
            setTextColor(Color.rgb(190, 198, 210))
            setPadding(dp(20), 0, dp(20), dp(12))
        }
        card.addView(timerText, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val page = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            // Monochrome's challenge expects the same client identity used by
            // Mochy's working WebCheckRunner, not the generic Android WebView UA.
            settings.userAgentString = "${settings.userAgentString} Mochy/10.3.1 (Android ${Build.VERSION.RELEASE})"
            settings.loadsImagesAutomatically = true
            setBackgroundColor(Color.rgb(12, 13, 16))
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                // Match Mochy's working WebCheckRunner: keep the challenge in its
                // original document, while allowing its scripts and frames to load.
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.isForMainFrame
            }
        }
        webView = page
        // Keep the challenge fully inside the dialog on narrow devices. The
        // card has 18dp outer margins, leaving screenWidth - 36dp for WebView.
        val webWidth = (resources.displayMetrics.widthPixels - dp(36)).coerceAtLeast(dp(1)).coerceAtMost(dp(300))
        val webHeight = dp(65)
        card.addView(page, LinearLayout.LayoutParams(webWidth, webHeight))
        root.addView(card, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER,
        ).apply { leftMargin = dp(18); rightMargin = dp(18) })
        setContentView(root)
        main.post(timerTick)
        // Mochy lays out its WebView at the challenge's actual card dimensions
        // before loading. Turnstile can fail to render or request interaction
        // when the view is left unmeasured at an arbitrary full-screen size.
        page.measure(
            View.MeasureSpec.makeMeasureSpec(webWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(webHeight, View.MeasureSpec.EXACTLY),
        )
        page.layout(0, 0, webWidth, webHeight)
        page.loadUrl(CHECK_URL)
        main.postDelayed(pollToken, 400L)
    }

    private fun finishWith(token: String?) {
        if (finished) return
        finished = true
        pending?.complete(token)
        pending = null
        launched = false
        if (active === this) active = null
        finish()
    }

    override fun onDestroy() {
        if (!finished) {
            finished = true
            pending?.complete(null)
            pending = null
            launched = false
        }
        if (active === this) active = null
        main.removeCallbacks(pollToken)
        main.removeCallbacks(timerTick)
        timerText = null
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
        private const val TIMEOUT_MS = 120_000L
        @Volatile private var pending: CompletableDeferred<String?>? = null
        @Volatile private var launched = false
        @Volatile private var active: MonochromeCheckActivity? = null

        /** Called from a background source request; returns only after the user passes or cancels. */
        suspend fun requestToken(context: android.content.Context): String? {
            val (deferred, shouldLaunch) = synchronized(this) {
                val current = pending?.takeIf { !it.isCompleted }
                if (current != null) current to false
                else CompletableDeferred<String?>().also { pending = it; launched = true } to true
            }
            try {
                if (shouldLaunch) {
                    try {
                        // The session request runs on IO; launch the visible
                        // verification Activity on Android's main thread so the
                        // user's opt-in reliably produces an immediate prompt.
                        withContext(Dispatchers.Main.immediate) {
                            context.applicationContext.startActivity(
                                android.content.Intent(context, MonochromeCheckActivity::class.java)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        deferred.complete(null)
                    }
                }
                return withTimeoutOrNull(TIMEOUT_MS) { deferred.await() }
            } finally {
                // A cancelled caller must not leave a live Activity or a stale
                // shared Deferred behind for the next opt-in attempt.
                val ownsPending = synchronized(this) {
                    if (pending === deferred) {
                        pending = null
                        launched = false
                        true
                    } else false
                }
                if (ownsPending && !deferred.isCompleted) deferred.complete(null)
                if (ownsPending) Handler(Looper.getMainLooper()).post { active?.finishWith(null) }
            }
        }
    }
}
