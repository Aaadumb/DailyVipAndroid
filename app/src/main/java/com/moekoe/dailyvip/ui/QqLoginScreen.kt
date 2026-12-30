package com.moekoe.dailyvip.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.moekoe.dailyvip.protocol.QqCallbackParser
import com.moekoe.dailyvip.protocol.QqTokens

private const val QQ_MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/120.0.0.0 Mobile Safari/537.36"

/**
 * The QQ mobile page is served with html/body height 0 in this WebView. The
 * submit control exists and is wired to QQ's own handler, but is not painted,
 * which makes the page look as if it has no login button. Restore the height
 * and paint order so QQ's own button remains the single submit control.
 *
 * The same page also resets the caret to offset 0 after an Android IME commits
 * a character. Text then gets inserted in reverse order. beforeinput/input
 * listeners remember the old caret and restore the expected position after
 * QQ's own input handler has finished, without changing QQ's login logic.
 */
private val QQ_PAGE_FIX_JS = """
    (function () {
      if (!document.getElementById('dailyvip-qq-fix')) {
        var style = document.createElement('style');
        style.id = 'dailyvip-qq-fix';
        style.textContent =
          'html,body{min-height:100%!important;}' +
          'body{overflow:auto!important;}' +
          '.page_content{padding-bottom:24px!important;}' +
          '#go{position:relative!important;z-index:2!important;display:block!important;visibility:visible!important;}';
        (document.head || document.documentElement).appendChild(style);
      }
      var root = document.documentElement;
      var body = document.body;
      root.style.setProperty('height', '100%', 'important');
      body.style.setProperty('height', '100%', 'important');
      root.style.setProperty('background-color', '#ffffff', 'important');
      body.style.setProperty('background-color', '#ffffff', 'important');
      ['u', 'p'].forEach(function (id) {
        var field = document.getElementById(id);
        if (!field || field.getAttribute('data-dailyvip-caret') === '1') return;
        field.setAttribute('data-dailyvip-caret', '1');
        var before = null;
        field.addEventListener('beforeinput', function (event) {
          before = {
            start: field.selectionStart,
            end: field.selectionEnd,
            type: event.inputType,
            data: event.data
          };
        }, true);
        field.addEventListener('input', function (event) {
          if (event.isComposing) return;
          var target = event.target;
          window.setTimeout(function () {
            if (document.activeElement !== target) {
              before = null;
              return;
            }
            var position;
            if (before) {
              var insertedLength = before.data != null ? before.data.length : 0;
              if (before.type && before.type.indexOf('insert') === 0) {
                position = before.start + insertedLength;
              } else if (before.type === 'deleteContentBackward') {
                position = Math.max(0, before.start - 1);
              } else if (before.type === 'deleteContentForward') {
                position = before.start;
              } else {
                position = target.value.length;
              }
            } else {
              position = target.value.length;
            }
            position = Math.max(0, Math.min(target.value.length, position));
            if (target.selectionStart !== position || target.selectionEnd !== position) {
              target.setSelectionRange(position, position);
            }
            before = null;
          }, 0);
        });
      });
    })();
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun QqLoginScreen(
    url: String,
    busy: Boolean,
    onBack: () -> Unit,
    onTokens: (QqTokens) -> Unit,
    onError: (String) -> Unit,
) {
    var pageLoading by remember { mutableStateOf(true) }
    var callbackHandled by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .navigationBarsPadding(),
    ) {
        AppTopBar(
            title = "QQ 登录",
            onBack = onBack,
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                text = "请在腾讯页面输入 QQ 账号和密码，然后点击蓝色“登录”按钮。",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        val webView = this
                        setBackgroundColor(android.graphics.Color.WHITE)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            javaScriptCanOpenWindowsAutomatically = false
                            setSupportMultipleWindows(false)
                            allowFileAccess = false
                            allowContentAccess = false
                            builtInZoomControls = false
                            displayZoomControls = false
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            userAgentString = QQ_MOBILE_UA
                        }
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(webView, true)
                        }

                        fun handleTarget(target: String): Boolean {
                            if (callbackHandled) return true
                            if (target.isBlank() || target.startsWith("about:")) return false
                            val tokens = QqCallbackParser.parse(target)
                            if (tokens != null) {
                                callbackHandled = true
                                stopLoading()
                                onTokens(tokens)
                                return true
                            }

                            val uri = Uri.parse(target)
                            val scheme = uri.scheme?.lowercase()
                            if (scheme == "http" || scheme == "https") {
                                if (QqCallbackParser.isAllowedQqHost(uri.host)) return false
                                callbackHandled = true
                                onError("已阻止打开非腾讯登录页面")
                                return true
                            }
                            if (scheme == "auth") {
                                callbackHandled = true
                                onError("未获取到 QQ 授权信息，请返回后重试")
                                return true
                            }
                            if (scheme == "mqq" || scheme == "mqqapi" ||
                                scheme == "mqqopensdkapi" || scheme == "qq"
                            ) {
                                callbackHandled = true
                                onError("请在当前页面使用 QQ 账号或扫码登录，不要跳转 QQ 客户端")
                                return true
                            }
                            callbackHandled = true
                            onError("QQ 授权被中断，请返回后重试")
                            return true
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean = handleTarget(request?.url?.toString().orEmpty())

                            @Deprecated("Deprecated in Java")
                            override fun shouldOverrideUrlLoading(view: WebView?, targetUrl: String?): Boolean =
                                handleTarget(targetUrl.orEmpty())

                            override fun onPageStarted(view: WebView?, targetUrl: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, targetUrl, favicon)
                                pageLoading = true
                                if (!callbackHandled) {
                                    handleTarget(targetUrl.orEmpty())
                                }
                            }

                            override fun onPageFinished(view: WebView?, targetUrl: String?) {
                                super.onPageFinished(view, targetUrl)
                                pageLoading = false
                                view?.evaluateJavascript(QQ_PAGE_FIX_JS, null)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true && !callbackHandled) {
                                    callbackHandled = true
                                    pageLoading = false
                                    onError("QQ 授权页面加载失败，请检查网络后重试")
                                }
                            }
                        }
                        loadUrl(url)
                    }
                },
                // Recomposition must not reload the page and lose partially
                // entered QQ credentials, so update intentionally does nothing.
                update = {},
                onRelease = { view ->
                    view.stopLoading()
                    view.webChromeClient = null
                    view.destroy()
                },
            )

            if (pageLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                )
            }

            if (busy) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    color = Color.Black.copy(alpha = 0.28f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(36.dp),
                                    strokeWidth = 4.dp,
                                )
                                Text(
                                    text = "正在完成登录…",
                                    modifier = Modifier.padding(top = 14.dp),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
