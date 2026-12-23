package com.example.ui.components

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.model.LogLevel
import com.example.model.RigLabUiState
import com.example.viewmodel.RigLabViewModel

private const val LOCAL_HOST = "riglab.local"

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun ThreeViewport(
    state: RigLabUiState,
    viewModel: RigLabViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val webView = remember {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.rgb(7, 11, 20))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false

            // Prevent parent Compose scroll containers from stealing orbit/grapple drags
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
                false
            }

            addJavascriptInterface(
                object {
                    @JavascriptInterface
                    fun onReady() {
                        mainHandler.post { viewModel.onEngineReady() }
                    }

                    @JavascriptInterface
                    fun onModelInspected(json: String) {
                        mainHandler.post { viewModel.onModelInspected(json) }
                    }

                    @JavascriptInterface
                    fun onLog(level: String, tag: String, message: String, ts: Double) {
                        mainHandler.post { viewModel.onLog(level, tag, message, ts.toLong()) }
                    }

                    @JavascriptInterface
                    fun onGrappleTargetChanged(x: Double, y: Double, z: Double) {
                        mainHandler.post {
                            viewModel.onGrappleTargetChangedFrom3D(x.toFloat(), y.toFloat(), z.toFloat())
                        }
                    }

                    @JavascriptInterface
                    fun onLoadError(message: String) {
                        mainHandler.post { viewModel.onLoadError(message) }
                    }

                    @JavascriptInterface
                    fun onExportJsonReady(filename: String, json: String) {
                        mainHandler.post { viewModel.onExportJsonReady(filename, json) }
                    }

                    @JavascriptInterface
                    fun onExportGlbReady(filename: String, base64: String, hadSkin: Boolean, warning: String) {
                        mainHandler.post { viewModel.onExportGlbReady(filename, base64, hadSkin, warning) }
                    }
                },
                "RigLabBridge",
            )

            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                    if (msg.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                        mainHandler.post {
                            viewModel.appendLog(LogLevel.ERROR, "JS", msg.message())
                        }
                    }
                    return true
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest,
                ): WebResourceResponse? {
                    val uri = request.url
                    if (uri.scheme == "https" && uri.host == LOCAL_HOST) {
                        val relPath = uri.path?.trimStart('/').orEmpty().ifBlank { "index.html" }
                        val assetPath = "studio/$relPath"
                        return runCatching {
                            val mime = when {
                                relPath.endsWith(".html") -> "text/html"
                                relPath.endsWith(".js") -> "application/javascript"
                                relPath.endsWith(".css") -> "text/css"
                                relPath.endsWith(".json") -> "application/json"
                                else -> "application/octet-stream"
                            }
                            val stream = context.assets.open(assetPath)
                            WebResourceResponse(mime, "UTF-8", stream).apply {
                                responseHeaders = mapOf(
                                    "Access-Control-Allow-Origin" to "https://$LOCAL_HOST",
                                    "Cache-Control" to "no-store",
                                )
                            }
                        }.getOrNull()
                    }
                    return super.shouldInterceptRequest(view, request)
                }
            }

            loadUrl("https://$LOCAL_HOST/index.html")
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.jsCommands.collect { js ->
            webView.evaluateJavascript(js, null)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AndroidView(
            factory = { webView },
            modifier = Modifier
                .fillMaxSize()
                .testTag("three_webgl_viewport"),
        )

        // Compact floating studio overlay toggles docked neatly along viewport bottom edge
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ViewportToggleChip(
                label = stringResource(R.string.action_toggle_skeleton),
                icon = Icons.Rounded.AccountTree,
                active = state.showSkeleton,
                onClick = { viewModel.toggleOverlay("skeleton") },
                testTag = "toggle_skeleton_btn",
            )
            ViewportToggleChip(
                label = stringResource(R.string.action_toggle_bbox),
                icon = Icons.Outlined.ViewInAr,
                active = state.showBBox,
                onClick = { viewModel.toggleOverlay("bbox") },
                testTag = "toggle_bbox_btn",
            )
            ViewportToggleChip(
                label = stringResource(R.string.action_toggle_wireframe),
                icon = Icons.Rounded.Grain,
                active = state.showWireframe,
                onClick = { viewModel.toggleOverlay("wireframe") },
                testTag = "toggle_wireframe_btn",
            )
            ViewportToggleChip(
                label = stringResource(R.string.action_toggle_grid),
                icon = Icons.Outlined.GridOn,
                active = state.showGrid,
                onClick = { viewModel.toggleOverlay("grid") },
                testTag = "toggle_grid_btn",
            )
            ViewportToggleChip(
                label = stringResource(R.string.action_toggle_axes),
                icon = Icons.Outlined.OpenWith,
                active = state.showAxes,
                onClick = { viewModel.toggleOverlay("axes") },
                testTag = "toggle_axes_btn",
            )
            ViewportToggleChip(
                label = stringResource(R.string.action_reset_camera),
                icon = Icons.Outlined.CenterFocusStrong,
                active = false,
                onClick = { viewModel.resetCamera() },
                testTag = "reset_camera_btn",
            )
        }
    }
}

@Composable
private fun ViewportToggleChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bg = if (active) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
    }
    val fg = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val border = if (active) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
            )
        }
    }
}
