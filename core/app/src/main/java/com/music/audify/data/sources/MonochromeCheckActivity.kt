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
import android.webkit.WebResourceError
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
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
    private var statusText: TextView? = null
    private var retryText: TextView? = null
    private var loadingIndicator: ProgressBar? = null
    private var pageLoadFailed = false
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
        statusText = TextView(this).apply {
            text = "Loading security check…"
            textSize = 12f
            setTextColor(Color.rgb(190, 198, 210))
            setPadding(dp(20), 0, dp(20), dp(8))
        }
        card.addView(statusText, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        loadingIndicator = ProgressBar(this).apply {
            isIndeterminate = true
            visibility = View.VISIBLE
            contentDescription = "Loading Cloudflare verification"
        }
        card.addView(loadingIndicator, LinearLayout.LayoutParams(dp(28), dp(28)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(8)
        })
        retryText = TextView(this).apply {
            text = "Retry loading"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            visibility = View.GONE
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setOnClickListener {
                visibility = View.GONE
                pageLoadFailed = false
                loadingIndicator?.visibility = View.VISIBLE
                statusText?.text = "Loading security check…"
                webView?.reload()
            }
        }
        card.addView(retryText, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        // Draw the native verification shell first. WebView provider startup can
        // block the main thread on a cold launch; delaying construction by one
        // frame lets the user see an intentional loading state immediately.
        val webWidth = (resources.displayMetrics.widthPixels - dp(36)).coerceAtLeast(dp(1)).coerceAtMost(dp(300))
        val webHeight = dp(65)
        val webPlaceholder = View(this)
        card.addView(webPlaceholder, LinearLayout.LayoutParams(webWidth, webHeight))
        root.addView(card, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER,
        ).apply { leftMargin = dp(18); rightMargin = dp(18) })
        setContentView(root)
        main.postDelayed({
        if (isFinishing || isDestroyed) return@postDelayed
        val page = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.blockNetworkImage = false
            settings.setSupportMultipleWindows(false)
            // Monochrome's challenge expects the same client identity used by
            // Mochy's working WebCheckRunner, not the generic Android WebView UA.
            settings.userAgentString = "${settings.userAgentString} Mochy/10.3.1 (Android ${Build.VERSION.RELEASE})"
            setBackgroundColor(Color.rgb(12, 13, 16))
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                // Returning true cancels the navigation. In particular, the
                // challenge's own top-level redirects must be allowed to run;
                // blocking them leaves a blank WebView that looks like a stalled
                // Turnstile widget. Keep navigation inside the provider and its
                // Cloudflare challenge origin rather than opening arbitrary sites.
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val uri = request.url
                    val host = uri.host.orEmpty().lowercase()
                    val allowedHost = host == "monochrome.st" ||
                        host.endsWith(".monochrome.st") ||
                        host == "challenges.cloudflare.com"
                    return uri.scheme != "https" || !allowedHost
                }

                override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                    pageLoadFailed = false
                    loadingIndicator?.visibility = View.VISIBLE
                    statusText?.text = "Loading security check…"
                    retryText?.visibility = View.GONE
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    if (!pageLoadFailed) {
                        loadingIndicator?.visibility = View.GONE
                        statusText?.text = "Complete the security check above to continue."
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView,
                    request: WebResourceRequest,
                    errorResponse: android.webkit.WebResourceResponse,
                ) {
                    val host = request.url.host.orEmpty().lowercase()
                    val isChallengeResource = host == "monochrome.st" ||
                        host.endsWith(".monochrome.st") ||
                        host == "challenges.cloudflare.com"
                    if ((request.isForMainFrame || isChallengeResource) && errorResponse.statusCode >= 400) {
                        pageLoadFailed = true
                        loadingIndicator?.visibility = View.GONE
                        statusText?.text = "The security check returned an error (${errorResponse.statusCode}). Retry when your connection is stable."
                        retryText?.visibility = View.VISIBLE
                    }
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    val host = request.url.host.orEmpty().lowercase()
                    val isChallengeResource = host == "monochrome.st" ||
                        host.endsWith(".monochrome.st") ||
                        host == "challenges.cloudflare.com"
                    if (request.isForMainFrame || isChallengeResource) {
                        pageLoadFailed = true
                        loadingIndicator?.visibility = View.GONE
                        statusText?.text = if (request.isForMainFrame) {
                            "The security check could not load. Check your connection and retry."
                        } else {
                            "A Cloudflare verification resource failed to load. Check your connection and retry."
                        }
                        retryText?.visibility = View.VISIBLE
                    }
                }
            }
        }
        webView = page
        card.removeView(webPlaceholder)
        card.addView(page, LinearLayout.LayoutParams(webWidth, webHeight))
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
        }, 32L)
        main.post(timerTick)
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
        statusText = null
        retryText = null
        loadingIndicator = null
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
