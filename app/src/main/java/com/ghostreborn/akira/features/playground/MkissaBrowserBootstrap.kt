package com.ghostreborn.akira.features.playground

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.ViewGroup
import android.widget.FrameLayout
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

internal class MkissaCloudflareBlockException(val rayId: String?) : IOException(
    "Cloudflare denied the Mkissa bootstrap request (HTTP 403)." +
        (rayId?.let { " Ray ID: $it." } ?: "") +
        " The site owner must inspect this request in Cloudflare Security Events."
)

/**
 * Runs the Mkissa bootstrap request through Android Chromium.
 * The website performs this request with window.fetch() from its page origin.
 */
internal object MkissaBrowserBootstrap {
    data class HttpResult(val status: Int, val body: String)

    fun fetch(
        context: Context,
        pageOrigin: String,
        referer: String,
        requestUrl: String,
        buildId: String,
        signature: String
    ): HttpResult {
        val activity = findActivity(context)
            ?: throw IOException("An Activity context is required for the browser-backed Mkissa bootstrap")

        val latch = CountDownLatch(1)
        val completed = AtomicBoolean(false)
        val fetchStarted = AtomicBoolean(false)
        val fallbackStarted = AtomicBoolean(false)
        val navigationInspectionStarted = AtomicBoolean(false)
        val navigationStatus = AtomicInteger(200)
        val webViewRef = AtomicReference<WebView?>()
        val resultRef = AtomicReference<HttpResult?>()
        val errorRef = AtomicReference<String?>()
        val mainHandler = Handler(Looper.getMainLooper())
        val endpointPrefix = requestUrl.substringBefore('?')

        fun complete(result: HttpResult?, error: String?) {
            if (completed.compareAndSet(false, true)) {
                resultRef.set(result)
                errorRef.set(error)
                latch.countDown()
            }
        }

        fun bodyContainsPartB(body: String): Boolean {
            return try {
                JSONObject(body).optString("partB").isNotBlank()
            } catch (_: Exception) {
                false
            }
        }

        fun isCloudflareHardBlock(body: String): Boolean {
            return body.contains("Sorry, you have been blocked", ignoreCase = true) &&
                body.contains("Cloudflare", ignoreCase = true)
        }

        fun inspectNavigationPage(view: WebView, attempt: Int) {
            if (completed.get()) return
            val script = "(function(){return JSON.stringify({" +
                "title:document.title||'',body:document.body?document.body.innerText:''" +
                "});})()"
            view.evaluateJavascript(script) { encoded ->
                if (completed.get()) return@evaluateJavascript
                val pageJson = try {
                    JSONTokener(encoded ?: "null").nextValue() as? String
                } catch (_: Exception) {
                    null
                }
                val page = try {
                    pageJson?.let { JSONObject(it) }
                } catch (_: Exception) {
                    null
                }
                val body = page?.optString("body").orEmpty()
                val title = page?.optString("title").orEmpty()

                if (bodyContainsPartB(body) || isCloudflareHardBlock(body)) {
                    complete(HttpResult(navigationStatus.get(), body), null)
                } else if (attempt < 24) {
                    mainHandler.postDelayed(
                        { inspectNavigationPage(view, attempt + 1) },
                        750L
                    )
                } else {
                    val preview = body.ifBlank { title }.take(900)
                    complete(
                        null,
                        "Cloudflare/browser bootstrap navigation did not return partB " +
                            "(HTTP ${navigationStatus.get()}). $preview"
                    )
                }
            }
        }

        fun startNavigationFallback() {
            if (!fallbackStarted.compareAndSet(false, true) || completed.get()) return
            mainHandler.post {
                val view = webViewRef.get()
                if (view == null || completed.get()) {
                    complete(null, "Browser bootstrap view was unavailable")
                    return@post
                }
                navigationStatus.set(200)
                val headers = mapOf(
                    "x-build-id" to buildId,
                    "x-aa-boot" to signature,
                    "Origin" to pageOrigin,
                    "Referer" to referer
                )
                view.loadUrl(requestUrl, headers)
            }
        }

        val bridge = BootstrapBridge(
            onFetchResult = { status, body ->
                if (status in 200..299 && bodyContainsPartB(body)) {
                    complete(HttpResult(status, body), null)
                } else if (status == 403 && isCloudflareHardBlock(body)) {
                    // A hard WAF block is not an interactive challenge; do not retry via navigation.
                    complete(HttpResult(status, body), null)
                } else {
                    startNavigationFallback()
                }
            },
            onFetchFailure = {
                startNavigationFallback()
            }
        )

        mainHandler.post {
            if (completed.get()) return@post
            try {
                if (activity.isFinishing || activity.isDestroyed) {
                    complete(null, "Activity is not available for browser bootstrap")
                    return@post
                }

                val webView = WebView(activity)
                webViewRef.set(webView)
                webView.alpha = 0f

                val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content)
                contentRoot?.addView(webView, FrameLayout.LayoutParams(1, 1))

                CookieManager.getInstance().setAcceptCookie(true)
                webView.settings.javaScriptEnabled = true
                webView.settings.domStorageEnabled = true
                webView.settings.cacheMode = WebView.LOAD_NO_CACHE
                webView.addJavascriptInterface(bridge, "MkissaBridge")

                webView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        val activeView = view ?: return
                        val currentUrl = url.orEmpty()
                        if (currentUrl.startsWith(pageOrigin) && fetchStarted.compareAndSet(false, true)) {
                            val config = JSONObject()
                                .put("url", requestUrl)
                                .put("buildId", buildId)
                                .put("signature", signature)
                                .put("referer", referer)
                            val encodedConfig = Base64.encodeToString(
                                config.toString().toByteArray(StandardCharsets.UTF_8),
                                Base64.NO_WRAP
                            )
                            val fetchScript = """
                                (function() {
                                  try {
                                    const cfg = JSON.parse(atob('$encodedConfig'));
                                    fetch(cfg.url, {
                                      method: 'GET',
                                      credentials: 'omit',
                                      cache: 'no-store',
                                      referrer: cfg.referer,
                                      headers: {
                                        'x-build-id': cfg.buildId,
                                        'x-aa-boot': cfg.signature
                                      }
                                    }).then(async function(response) {
                                      const body = await response.text();
                                      window.MkissaBridge.onFetchResult(response.status, body);
                                    }).catch(function(error) {
                                      window.MkissaBridge.onFetchFailure(String(error));
                                    });
                                  } catch (error) {
                                    window.MkissaBridge.onFetchFailure(String(error));
                                  }
                                })();
                            """.trimIndent()
                            activeView.evaluateJavascript(fetchScript, null)
                        } else if (
                            currentUrl.startsWith(endpointPrefix) &&
                            navigationInspectionStarted.compareAndSet(false, true)
                        ) {
                            mainHandler.postDelayed(
                                { inspectNavigationPage(activeView, 0) },
                                500L
                            )
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?
                    ) {
                        super.onReceivedHttpError(view, request, errorResponse)
                        if (
                            request?.isForMainFrame == true &&
                            request.url.toString().startsWith(endpointPrefix)
                        ) {
                            navigationStatus.set(errorResponse?.statusCode ?: 0)
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (
                            request?.isForMainFrame == true &&
                            request.url.toString().startsWith(pageOrigin)
                        ) {
                            startNavigationFallback()
                        }
                    }
                }

                webView.loadDataWithBaseURL(
                    pageOrigin.trimEnd('/') + "/",
                    "<!doctype html><html><head><meta charset=\"utf-8\"></head><body></body></html>",
                    "text/html",
                    "UTF-8",
                    null
                )
            } catch (error: Exception) {
                complete(null, "Unable to initialize Chromium bootstrap: ${error.message}")
            }
        }

        mainHandler.postDelayed(
            { complete(null, "Timed out waiting for the Mkissa browser bootstrap response") },
            60_000L
        )

        try {
            if (!latch.await(65, TimeUnit.SECONDS)) {
                complete(null, "Timed out waiting for the Mkissa browser bootstrap response")
            }
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            complete(null, "Interrupted while waiting for the Mkissa browser bootstrap")
        } finally {
            mainHandler.post {
                webViewRef.getAndSet(null)?.let { view ->
                    view.stopLoading()
                    view.removeJavascriptInterface("MkissaBridge")
                    (view.parent as? ViewGroup)?.removeView(view)
                    view.destroy()
                }
            }
        }

        resultRef.get()?.let { return it }
        throw IOException(errorRef.get() ?: "Mkissa browser bootstrap failed")
    }

    private fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current != null) {
            if (current is Activity) return current
            current = (current as? ContextWrapper)?.baseContext
        }
        return null
    }

    private class BootstrapBridge(
        private val onFetchResult: (Int, String) -> Unit,
        private val onFetchFailure: (String) -> Unit
    ) {
        @JavascriptInterface
        fun onFetchResult(status: Int, body: String) {
            onFetchResult.invoke(status, body)
        }

        @JavascriptInterface
        fun onFetchFailure(message: String) {
            onFetchFailure.invoke(message)
        }
    }
}
