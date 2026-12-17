package com.ghostreborn.akira.ui.login

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.ghostreborn.akira.ui.theme.AkiraFocusGlow
import com.ghostreborn.akira.ui.theme.AkiraLogoGradientBrush

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CloudflareVerificationDialog(
    onTokenExtracted: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isLoading by remember { mutableStateOf(true) }
    var isTokenDelivered by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        val outerShape = RoundedCornerShape(28.dp)
        val innerShape = RoundedCornerShape(26.5.dp)

        Box(
            modifier = modifier
                .widthIn(max = 380.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = outerShape,
                    ambientColor = AkiraFocusGlow,
                    spotColor = AkiraFocusGlow,
                )
                .clip(outerShape)
                .background(brush = AkiraLogoGradientBrush)
                .padding(1.5.dp),
        ) {
            Surface(
                shape = innerShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Header Row: Title & Close Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AndroidView(
                            factory = { context ->
                                WebView(context).apply {
                                    setBackgroundColor(AndroidColor.TRANSPARENT)
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        databaseEnabled = true
                                        cacheMode = WebSettings.LOAD_DEFAULT
                                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                        userAgentString =
                                            "Mozilla/5.0 (Linux; Android 14; 2312DRA50I Build/CP2A.260605.016; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/130.0.0.0 Mobile Safari/537.36"
                                    }

                                    addJavascriptInterface(
                                        object {
                                            @JavascriptInterface
                                            fun postMessage(token: String) {
                                                val cleanToken = token.trim()
                                                if (cleanToken.isNotEmpty() && !isTokenDelivered) {
                                                    isTokenDelivered = true
                                                    post { onTokenExtracted(cleanToken) }
                                                }
                                            }
                                        },
                                        "CaptchaChannel",
                                    )

                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            isLoading = false

                                            val jsInjection = """
                                                        (function() {
                                                          var style = document.createElement('style');
                                                          style.textContent = 'html, body { background: transparent !important; margin: 0 !important; padding: 12px 0 !important; width: 100% !important; height: 100% !important; display: flex !important; flex-direction: column !important; justify-content: center !important; align-items: center !important; gap: 16px !important; box-sizing: border-box !important; text-align: center !important; } body > div, form, main { background: transparent !important; height: auto !important; min-height: 0 !important; flex: 0 1 auto !important; display: flex !important; flex-direction: column !important; justify-content: center !important; align-items: center !important; gap: 16px !important; margin: 0 auto !important; }';
                                                          (document.head || document.documentElement).appendChild(style);

                                                          function centerWidget() {
                                                            var topPad = Math.max(12, Math.round(window.innerHeight * 0.65));
                                                            document.body.style.setProperty('padding-top', topPad + 'px', 'important');
                                                            var turnstile = document.querySelector('.cf-turnstile, [id*="turnstile"]');
                                                            if (turnstile) {
                                                              var rect = turnstile.getBoundingClientRect();
                                                              if (rect.width > 0) {
                                                                var targetLeft = (window.innerWidth - rect.width) / 2;
                                                                var deltaX = Math.round(targetLeft - rect.left);
                                                                if (deltaX !== 0) {
                                                                  var currentMarginLeft = parseFloat(getComputedStyle(turnstile).marginLeft) || 0;
                                                                  turnstile.style.setProperty('margin-left', Math.max(0, currentMarginLeft + deltaX) + 'px', 'important');
                                                                }
                                                              }
                                                            }
                                                          }
                                                          centerWidget();
                                                          window.addEventListener('resize', centerWidget);

                                                          function sendToAndroid(token) {
                                                            if (token && window.CaptchaChannel) {
                                                              window.CaptchaChannel.postMessage(token);
                                                            }
                                                          }

                                                          var oldCallback = window.captchaCallback;
                                                          window.captchaCallback = function(token) {
                                                            sendToAndroid(token);
                                                            if (oldCallback) oldCallback(token);
                                                          };

                                                          setInterval(function() {
                                                            var input = document.querySelector('input[name="cf-turnstile-response"]');
                                                            if (input && input.value && !window.__tokenExtracted) {
                                                              window.__tokenExtracted = true;
                                                              sendToAndroid(input.value);
                                                            }
                                                          }, 1000);
                                                        })();
                                                    """.trimIndent()

                                            evaluateJavascript(jsInjection, null)
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                        ): Boolean = false
                                    }

                                    val headers = mapOf(
                                        "Referer" to "https://allmanga.to",
                                        "sec-ch-ua" to """"Not=A?Brand";v="99", "Android WebView";v="130", "Chromium";v="130"""",
                                        "sec-ch-ua-mobile" to "?1",
                                        "sec-ch-ua-platform" to """"Android"""",
                                        "upgrade-insecure-requests" to "1",
                                        "accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8",
                                        "x-requested-with" to "com.allanime.animechicken",
                                        "accept-language" to "en-US,en;q=0.9",
                                    )

                                    loadUrl("https://api.allanime.day/captcha/turnstile", headers)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                        )
                    }
                }
            }
        }
    }
}
