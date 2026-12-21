package com.buylist.app.data.ffi

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.ByteArrayInputStream

data class RenderedPageSnapshot(
    val finalUrl: String,
    val html: String,
)

fun interface PageHtmlFallbackFetcher {
    suspend fun fetchRenderedPage(url: String): RenderedPageSnapshot?
}

/**
 * Off-screen Android WebView fallback used when Layer 1 HTTP fetching returns only
 * a generic SPA shell (such as Shopee or AliExpress).
 *
 * Strictly respects login walls and CAPTCHA/anti-bot gates: if a challenge or login
 * screen is detected, extraction aborts cleanly without attempting to bypass it.
 */
class WebViewProductExtractor(
    context: Context,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val maxWaitMs: Long = 8_000L,
    private val pollIntervalMs: Long = 450L,
) : PageHtmlFallbackFetcher {

    private val appContext = context.applicationContext

    @SuppressLint("SetJavaScriptEnabled")
    override suspend fun fetchRenderedPage(url: String): RenderedPageSnapshot? =
        withContext(mainDispatcher) {
            var webView: WebView? = null
            try {
                val pageFinished = CompletableDeferred<Unit>()
                var latestUrl = url

                val wv = WebView(appContext).also { webView = it }
                wv.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    loadsImagesAutomatically = false
                    blockNetworkImage = true
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    // Present standard Android Chrome UA instead of "; wv" token
                    userAgentString = userAgentString.replace("; wv", "")
                }

                wv.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val target = request?.url ?: return false
                        val scheme = target.scheme?.lowercase().orEmpty()
                        // Block app deep links (shopee://, intent://, aliexpress://, market://)
                        // so the WebView stays on the web page instead of launching external apps.
                        if (scheme != "http" && scheme != "https") {
                            return true
                        }
                        latestUrl = target.toString()
                        return false
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val uri = request?.url ?: return null
                        if (shouldBlockAssetRequest(uri)) {
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                        if (!finishedUrl.isNullOrBlank() && finishedUrl.startsWith("http")) {
                            latestUrl = finishedUrl
                        }
                        if (!pageFinished.isCompleted) {
                            pageFinished.complete(Unit)
                        }
                    }
                }

                wv.loadUrl(url)

                // Wait briefly for initial page load, then poll until hydrated product DOM appears
                withTimeoutOrNull(maxWaitMs) {
                    withTimeoutOrNull(4_000L) { pageFinished.await() }
                    val deadline = System.currentTimeMillis() + maxWaitMs
                    var lastSnapshot: RenderedPageSnapshot? = null

                    while (System.currentTimeMillis() < deadline) {
                        val probe = evaluateProbe(wv)
                        if (probe != null) {
                            val currentUrl = probe.url.ifBlank { wv.url ?: latestUrl }
                            if (probe.isBlockedOrLogin) {
                                // Respect login wall / CAPTCHA: stop immediately, keep resolved URL if helpful
                                return@withTimeoutOrNull if (currentUrl != url && currentUrl.startsWith("http")) {
                                    RenderedPageSnapshot(finalUrl = currentUrl, html = "")
                                } else {
                                    lastSnapshot
                                }
                            }
                            if (probe.html.isNotBlank()) {
                                lastSnapshot = RenderedPageSnapshot(finalUrl = currentUrl, html = probe.html)
                            }
                            if (probe.looksHydrated) {
                                return@withTimeoutOrNull lastSnapshot
                            }
                        }
                        delay(pollIntervalMs)
                    }

                    lastSnapshot ?: captureFinalSnapshot(wv, latestUrl)
                }
            } catch (_: Throwable) {
                null
            } finally {
                webView?.let { wv ->
                    runCatching {
                        wv.stopLoading()
                        wv.webViewClient = WebViewClient()
                        wv.loadUrl("about:blank")
                        wv.clearHistory()
                        wv.removeAllViews()
                        wv.destroy()
                    }
                }
            }
        }

    private suspend fun evaluateProbe(webView: WebView): DomProbe? {
        val raw = evaluateJsString(webView, DOM_PROBE_SCRIPT) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            DomProbe(
                url = json.optString("url", ""),
                isBlockedOrLogin = json.optBoolean("blocked", false),
                looksHydrated = json.optBoolean("hydrated", false),
                html = json.optString("html", ""),
            )
        }.getOrNull()
    }

    private suspend fun captureFinalSnapshot(webView: WebView, fallbackUrl: String): RenderedPageSnapshot? {
        val probe = evaluateProbe(webView) ?: return null
        val currentUrl = probe.url.ifBlank { webView.url ?: fallbackUrl }
        if (probe.isBlockedOrLogin) {
            return if (currentUrl.startsWith("http")) {
                RenderedPageSnapshot(finalUrl = currentUrl, html = "")
            } else {
                null
            }
        }
        return RenderedPageSnapshot(finalUrl = currentUrl, html = probe.html)
    }

    private suspend fun evaluateJsString(webView: WebView, script: String): String? {
        val deferred = CompletableDeferred<String?>()
        webView.evaluateJavascript(script) { value ->
            if (value == null || value == "null") {
                deferred.complete(null)
            } else {
                // WebView returns a JSON-encoded string literal; decode via JSONObject wrapper
                val decoded = runCatching {
                    JSONObject("""{"v":$value}""").getString("v")
                }.getOrNull()
                deferred.complete(decoded)
            }
        }
        return withTimeoutOrNull(2_000L) { deferred.await() }
    }

    private data class DomProbe(
        val url: String,
        val isBlockedOrLogin: Boolean,
        val looksHydrated: Boolean,
        val html: String,
    )

    companion object {
        private val blockedExtensions = listOf(
            ".mp4", ".webm", ".m3u8", ".mp3", ".wav", ".ogg",
            ".woff", ".woff2", ".ttf", ".otf", ".eot",
        )
        private val blockedHostFragments = listOf(
            "doubleclick.net",
            "google-analytics.com",
            "googletagmanager.com",
            "connect.facebook.net",
            "analytics.tiktok.com",
        )

        internal fun shouldBlockAssetRequest(uri: Uri): Boolean {
            val host = uri.host?.lowercase().orEmpty()
            if (blockedHostFragments.any { host.contains(it) }) return true
            val path = uri.path?.lowercase().orEmpty()
            return blockedExtensions.any { path.endsWith(it) }
        }

        private const val DOM_PROBE_SCRIPT = """
            (function() {
              try {
                var href = (window.location && window.location.href) ? window.location.href : '';
                var lowerHref = href.toLowerCase();
                var title = (document.title || '').trim();
                var lowerTitle = title.toLowerCase();
                var bodyText = document.body ? (document.body.innerText || '') : '';
                var sampleText = bodyText.slice(0, 1500).toLowerCase();

                var blocked =
                  lowerHref.indexOf('/buyer/login') !== -1 ||
                  lowerHref.indexOf('/verify/') !== -1 ||
                  lowerHref.indexOf('sec.aliexpress') !== -1 ||
                  lowerHref.indexOf('punish') !== -1 ||
                  lowerTitle.indexOf('captcha') !== -1 ||
                  lowerTitle.indexOf('verify') !== -1 ||
                  lowerTitle.indexOf('just a moment') !== -1 ||
                  sampleText.indexOf('slide to verify') !== -1 ||
                  sampleText.indexOf('verifique que você é humano') !== -1 ||
                  sampleText.indexOf('faça login para continuar') !== -1;

                var h1El = document.querySelector('h1');
                var h1Text = h1El ? (h1El.innerText || '').trim() : '';
                var hasNonGenericTitle =
                  (h1Text.length >= 8 && h1Text.toLowerCase().indexOf('shopee') !== 0 && h1Text.toLowerCase().indexOf('aliexpress') !== 0) ||
                  (title.length >= 12 && lowerTitle.indexOf('shopee brasil') !== 0 && lowerTitle.indexOf('aliexpress') !== 0 && lowerTitle !== 'shopee');
                var hasPrice = /(?:R\$|US\$|€|£)\s*\d/.test(bodyText.slice(0, 6000));
                var bestImage = '';
                try {
                  var ogImg = document.querySelector('meta[property="og:image:secure_url"], meta[property="og:image"], meta[name="twitter:image"]');
                  var ogContent = ogImg ? (ogImg.getAttribute('content') || '').trim() : '';
                  if (ogContent && ogContent.indexOf('logo') === -1 && ogContent.indexOf('deo.shopeemobile.com') === -1 && ogContent.indexOf('alicdn.com/tfs/') === -1) {
                    bestImage = ogContent;
                  }
                  if (!bestImage) {
                    var imgs = document.querySelectorAll('img, picture source');
                    for (var i = 0; i < imgs.length; i++) {
                      var el = imgs[i];
                      var candidate = (el.currentSrc || el.getAttribute('src') || el.getAttribute('data-src') || el.getAttribute('data-original') || '').trim();
                      if (!candidate) {
                        var ss = (el.getAttribute('srcset') || '').trim();
                        if (ss) candidate = ss.split(',')[0].trim().split(/\s+/)[0];
                      }
                      if (!candidate || candidate.indexOf('data:') === 0) continue;
                      var lc = candidate.toLowerCase();
                      if (lc.indexOf('logo') !== -1 || lc.indexOf('_50x50') !== -1) continue;
                      if (lc.indexOf('susercontent.com/file/') !== -1 || lc.indexOf('cf.shopee') !== -1 || lc.indexOf('alicdn.com/kf/') !== -1 || lc.indexOf('aliexpress-media.com/kf/') !== -1) {
                        bestImage = candidate;
                        break;
                      }
                    }
                  }
                } catch (imgErr) {}

                var hasProductImg = !!bestImage || !!document.querySelector(
                  'img[src*="susercontent.com/file/"], img[data-src*="susercontent.com/file/"], img[src*="cf.shopee"], img[src*="alicdn.com/kf/"], img[data-src*="alicdn.com/kf/"], img[src*="aliexpress-media.com/kf/"]'
                );

                var hydrated = !blocked && hasNonGenericTitle && (hasPrice || hasProductImg);
                var html = (!blocked && document.documentElement) ? document.documentElement.outerHTML : '';
                if (bestImage && html && html.indexOf('name="buylist:image"') === -1) {
                  var safeImg = bestImage.replace(/"/g, '&quot;');
                  html = '<meta name="buylist:image" content="' + safeImg + '">' + html;
                }
                if (html.length > 800000) {
                  html = html.slice(0, 800000);
                }

                return JSON.stringify({
                  url: href,
                  blocked: blocked,
                  hydrated: hydrated,
                  html: html
                });
              } catch (e) {
                return JSON.stringify({ url: '', blocked: false, hydrated: false, html: '' });
              }
            })();
        """
    }
}
