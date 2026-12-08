package com.quantapex.os.feature.videostudio

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.apexBorderBeam
import com.quantapex.os.core.memory.HeavySubsystem
import com.quantapex.os.core.memory.HeavySubsystemCoordinator

/**
 * Hardened Native Android YouTube Player fixing Error 153:
 * 1. NEVER loads via file:///android_asset/... (which omits HTTP Referer and triggers Error 153).
 * 2. Loads via loadDataWithBaseURL("https://www.youtube-nocookie.com", ...) providing a valid HTTPS Referer & Origin.
 * 3. Includes referrerpolicy="strict-origin-when-cross-origin", mediaPlaybackRequiresUserGesture = false,
 *    and full-screen WebChromeClient custom view dialog support.
 * 4. Explicitly resets to about:blank and destroys WebView native buffers on tab exit.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeEmbedViewport(
    youtubeId: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val cleanId = remember(youtubeId) { UrlSanitizer.cleanYouTubeId(youtubeId) }
    val currentCleanId by rememberUpdatedState(cleanId)

    var fullscreenCustomView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            android.webkit.CookieManager.getInstance().setAcceptCookie(true)
            android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadsImagesAutomatically = true
                blockNetworkImage = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = settings.userAgentString.replace("; wv", "")
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url?.toString().orEmpty()
                    return if (
                        url.contains("youtube.com/embed") ||
                        url.contains("youtube-nocookie.com/embed")
                    ) {
                        false
                    } else {
                        openExternalYouTube(context, currentCleanId)
                        true
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    fullscreenCustomView = view
                    customViewCallback = callback
                }

                override fun onHideCustomView() {
                    fullscreenCustomView = null
                    customViewCallback?.onCustomViewHidden()
                    customViewCallback = null
                }
            }
        }
    }

    LaunchedEffect(cleanId) {
        HeavySubsystemCoordinator.activateSubsystem(HeavySubsystem.VIDEO_STUDIO, context.applicationContext)
        val html = buildZeroError153Html(cleanId)
        webView.loadDataWithBaseURL(
            "https://www.youtube-nocookie.com",
            html,
            "text/html",
            "utf-8",
            null
        )
    }

    DisposableEffect(Unit) {
        HeavySubsystemCoordinator.registerCleanupHook(HeavySubsystem.VIDEO_STUDIO) {
            runCatching {
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.clearHistory()
            }
        }
        onDispose {
            HeavySubsystemCoordinator.unregisterCleanupHook(HeavySubsystem.VIDEO_STUDIO)
            runCatching {
                customViewCallback?.onCustomViewHidden()
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.onPause()
                webView.clearHistory()
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView.removeAllViews()
                webView.destroy()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.codeBackground)
            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
            .apexBorderBeam(enabled = true, beamColor = palette.signalCyan)
    ) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )
    }

    fullscreenCustomView?.let { customView ->
        Dialog(
            onDismissRequest = {
                fullscreenCustomView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true
            )
        ) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        (customView.parent as? ViewGroup)?.removeView(customView)
                        addView(
                            customView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

fun openExternalYouTube(context: Context, youtubeId: String) {
    val cleanId = UrlSanitizer.cleanYouTubeId(youtubeId)
    val uri = Uri.parse("https://www.youtube.com/watch?v=$cleanId")
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun buildZeroError153Html(videoId: String): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<meta name="referrer" content="strict-origin-when-cross-origin" />
<style>
  html, body {
    margin: 0;
    padding: 0;
    width: 100%;
    height: 100%;
    background-color: #05080C;
    overflow: hidden;
  }
  iframe {
    position: absolute;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
    border: 0;
  }
</style>
</head>
<body>
  <iframe
    src="https://www.youtube-nocookie.com/embed/$videoId?playsinline=1&rel=0&modestbranding=1&iv_load_policy=3&origin=https://www.youtube-nocookie.com"
    title="QuantApex Institutional Lecture Player"
    referrerpolicy="strict-origin-when-cross-origin"
    allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
    allowfullscreen>
  </iframe>
</body>
</html>
""".trimIndent()
