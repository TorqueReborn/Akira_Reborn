package com.ghostreborn.akira.features.playground

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Log
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private const val DEFAULT_CAPTCHA_URL = "https://api.allanime.day/captcha/turnstile"

data class ApiEndpoint(
    val id: String,
    val name: String,
    val url: String,
    val description: String
)

private val registeredApis = listOf(
    ApiEndpoint(
        id = "anime_catalog_shows",
        name = "Anime Catalog · Shows",
        url = "https://api.mkissa.net/api",
        description = "Anime catalog query. The shows field is anime-specific; pagination uses limit and page."
    ),
    ApiEndpoint(
        id = "anime_details_show",
        name = "Anime Details · Show",
        url = "https://api.mkissa.net/api",
        description = "Fetch an anime by its Mkissa show _id."
    ),
    ApiEndpoint(
        id = "anime_airing_schedule",
        name = "Airing Schedule",
        url = "https://api.mkissa.net/api",
        description = "Anime airing entries for the selected week offset."
    ),
    ApiEndpoint(
        id = "anime_episode_streams",
        name = "Anime Episode Streams",
        url = "https://api.mkissa.net/api",
        description = "Fetch an episode and decrypt its provider source records using the Mkissa content-crypto flow."
    ),
    ApiEndpoint(
        id = "cloudflare_turnstile",
        name = "Cloudflare Turnstile Verification",
        url = DEFAULT_CAPTCHA_URL,
        description = "Loads Turnstile challenge and extracts verification token."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiPlaygroundScreen(modifier: Modifier = Modifier) {
    var testingApiId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "API Playground",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        items(registeredApis, key = { it.id }) { api ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = api.name,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = api.url,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = api.description,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { testingApiId = api.id }
                    ) {
                        Text("Test")
                    }
                }
            }
        }
    }

    val activeApi = registeredApis.find { it.id == testingApiId }
    if (activeApi != null) {
        ModalBottomSheet(
            onDismissRequest = { testingApiId = null }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = activeApi.name,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = activeApi.url,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(12.dp))

                when (activeApi.id) {
                    "anime_catalog_shows" -> AnimeGraphQlTester(presetIndex = 0)
                    "anime_details_show" -> AnimeGraphQlTester(presetIndex = 1)
                    "anime_airing_schedule" -> AnimeGraphQlTester(presetIndex = 2)
                    "anime_episode_streams" -> AnimeGraphQlTester(presetIndex = 3)
                    "cloudflare_turnstile" -> CloudflareTurnstileTester(activeApi.url)
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun CloudflareTurnstileTester(captchaUrl: String) {
    var isLoading by remember { mutableStateOf(true) }
    var extractedToken by remember { mutableStateOf<String?>(null) }
    var runKey by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (extractedToken != null) {
            Text(
                text = "Token: $extractedToken",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    extractedToken = null
                    isLoading = true
                    runKey++
                }
            ) {
                Text("Retest")
            }
        } else {
            if (isLoading) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(8.dp))
            }
            androidx.compose.runtime.key(runKey) {
                TurnstileWebView(
                    onTokenExtracted = { token ->
                        extractedToken = token
                    },
                    onPageFinishedLoading = {
                        isLoading = false
                    },
                    captchaUrl = captchaUrl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                )
            }
        }
    }
}

private class CaptchaJsInterface(private val onTokenReceived: (String) -> Unit) {
    @JavascriptInterface
    fun postMessage(token: String) {
        val trimmed = token.trim()
        if (trimmed.isNotEmpty()) {
            onTokenReceived(trimmed)
        }
    }
}

private const val TURNSTILE_SETUP_JS = """
(function() {
  function sendToken(t) {
    if (t && window.CaptchaChannel) {
      window.CaptchaChannel.postMessage(t);
    }
  }

  var oldCb = window.captchaCallback;
  window.captchaCallback = function(t) {
    sendToken(t);
    if (oldCb) oldCb(t);
  };

  if (!window.flutter_inappwebview) {
    window.flutter_inappwebview = {
      callHandler: function(handlerName, payload) {
        if (payload && payload.token) {
          sendToken(payload.token);
        }
      }
    };
  }

  function checkToken() {
    if (window.__tokenExtracted) return;
    try {
      if (window.turnstile && typeof window.turnstile.getResponse === 'function') {
        var resp = window.turnstile.getResponse();
        if (resp) {
          window.__tokenExtracted = true;
          sendToken(resp);
          return;
        }
      }
    } catch (e) {}

    var input = document.querySelector('input[name="cf-turnstile-response"]') || 
                document.querySelector('textarea[name="g-recaptcha-response"]') ||
                document.querySelector('input[name="g-recaptcha-response"]');
    if (input && input.value) {
      window.__tokenExtracted = true;
      sendToken(input.value);
    }
  }

  try {
    var observer = new MutationObserver(function() { checkToken(); });
    observer.observe(document.body || document.documentElement, { childList: true, subtree: true, attributes: true });
  } catch (e) {}

  var pollInterval = setInterval(function() {
    checkToken();
    if (window.__tokenExtracted) {
      clearInterval(pollInterval);
    }
  }, 50);
})();
"""

private const val TURNSTILE_STYLE_JS = """
(function() {
  try {
    var style = document.createElement('style');
    style.innerHTML = `
      html, body {
        margin: 0 !important;
        padding: 0 !important;
        width: 100% !important;
        height: 100% !important;
      }
      .cf-turnstile {
        position: fixed !important;
        top: 50% !important;
        left: 50% !important;
        transform: translate(-50%, -50%) scale(0.9) !important;
        min-width: 300px !important;
        width: auto !important;
        overflow: visible !important;
        margin: 0 !important;
      }
    `;
    document.head.appendChild(style);
  } catch (e) {}
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TurnstileWebView(
    onTokenExtracted: (String) -> Unit,
    modifier: Modifier = Modifier,
    onPageFinishedLoading: () -> Unit = {},
    captchaUrl: String = DEFAULT_CAPTCHA_URL
) {
    var tokenDelivered by remember { mutableStateOf(false) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                setLayerType(View.LAYER_TYPE_HARDWARE, null)

                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    javaScriptCanOpenWindowsAutomatically = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    useWideViewPort = false
                    loadWithOverviewMode = false
                    cacheMode = WebSettings.LOAD_DEFAULT

                    userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; 2312DRA50I Build/CP2A.260605.016; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/130.0.0.0 Mobile Safari/537.36"
                }

                addJavascriptInterface(
                    CaptchaJsInterface { token ->
                        if (!tokenDelivered) {
                            tokenDelivered = true
                            post { onTokenExtracted(token) }
                        }
                    },
                    "CaptchaChannel"
                )

                webChromeClient = WebChromeClient()

                val targetHeaders = mapOf(
                    "Referer" to "https://allmanga.to",
                    "Origin" to "https://allmanga.to",
                    "sec-ch-ua" to "\"Not=A?Brand\";v=\"99\", \"Android WebView\";v=\"130\", \"Chromium\";v=\"130\"",
                    "sec-ch-ua-mobile" to "?1",
                    "sec-ch-ua-platform" to "\"Android\"",
                    "upgrade-insecure-requests" to "1",
                    "accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8",
                    "x-requested-with" to "com.allanime.animechicken",
                    "accept-language" to "en-US,en;q=0.9"
                )

                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        view?.evaluateJavascript(TURNSTILE_SETUP_JS, null)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        onPageFinishedLoading()
                        view?.evaluateJavascript(TURNSTILE_STYLE_JS, null)
                        view?.evaluateJavascript(TURNSTILE_SETUP_JS, null)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        Log.e("Turnstile", "Error loading captcha: ${error?.description}")
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?
                    ) {
                        Log.e("Turnstile", "HttpError: ${errorResponse?.statusCode}")
                    }
                }

                loadUrl(captchaUrl, targetHeaders)
            }
        }
    )
}
