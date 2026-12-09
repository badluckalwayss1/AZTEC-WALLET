package com.azktek.browser

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch

private val Ink = Color(0xFF101010)
private val Panel = Color(0xFF1D1D1D)
private val Gold = Color(0xFFD6B46A)
private val Paper = Color(0xFFF4F0E7)
private val Muted = Color(0xFFB9B4A9)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize(), color = Ink) { AzktekBrowser() }
            }
        }
    }
}

private enum class SearchProvider(val label: String) {
    GOOGLE("Google"), BING("Bing"), DUCKDUCKGO("DuckDuckGo");
    fun searchUrl(query: String) = when (this) {
        GOOGLE -> "https://www.google.com/search?q=${Uri.encode(query)}"
        BING -> "https://www.bing.com/search?q=${Uri.encode(query)}"
        DUCKDUCKGO -> "https://duckduckgo.com/?q=${Uri.encode(query)}"
    }
}

private fun resolveAddress(input: String, provider: SearchProvider): String {
    val value = input.trim()
    require(value.isNotEmpty()) { "Enter a website or search term." }
    val lower = value.lowercase()
    require(listOf("javascript:", "file:", "content:", "data:").none(lower::startsWith)) {
        "This address type is blocked."
    }
    val hasScheme = Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(value)
    val looksLikeHost = !value.contains(' ') &&
        (value == "localhost" || value.contains('.') || value.startsWith("www."))
    return when {
        hasScheme -> {
            val uri = Uri.parse(value)
            require(uri.scheme.equals("https", true) || uri.scheme.equals("http", true))
            value
        }
        looksLikeHost -> "https://$value"
        else -> provider.searchUrl(value)
    }
}

private fun isVideoUrl(url: String): Boolean {
    val path = Uri.parse(url).path?.lowercase().orEmpty()
    return listOf(".mp4", ".m4v", ".webm", ".mp3", ".m3u8", ".mpd").any(path::endsWith)
}

private fun enqueueDownload(context: Context, url: String, userAgent: String?, contentDisposition: String?, mimeType: String?) {
    val request = DownloadManager.Request(Uri.parse(url)).apply {
        setTitle(URLUtil.guessFileName(url, contentDisposition, mimeType))
        setDescription("Downloading with AZKTEK Browser")
        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
            URLUtil.guessFileName(url, contentDisposition, mimeType))
        setAllowedOverMetered(true)
        setAllowedOverRoaming(false)
        setMimeType(mimeType)
        if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
        val cookie = CookieManager.getInstance().getCookie(url)
        if (!cookie.isNullOrBlank()) addRequestHeader("Cookie", cookie)
    }
    (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun AzktekBrowser() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf(SearchProvider.GOOGLE) }
    var providerMenu by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageTitle by remember { mutableStateOf("Browse the web") }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var showAi by remember { mutableStateOf(false) }
    var aiPrompt by remember { mutableStateOf("") }
    var aiAnswer by remember { mutableStateOf("") }
    var aiBusy by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf<String?>(null) }

    fun updateNavigation(view: WebView?) {
        canGoBack = view?.canGoBack() == true
        canGoForward = view?.canGoForward() == true
    }
    fun navigate(raw: String) {
        try {
            val target = resolveAddress(raw, provider)
            address = target
            if (isVideoUrl(target)) videoUrl = target else webView?.loadUrl(target)
        } catch (e: Exception) {
            pageTitle = e.message ?: "Unable to open address"
        }
    }

    BackHandler(enabled = videoUrl != null || canGoBack) {
        if (videoUrl != null) videoUrl = null
        else { webView?.goBack(); updateNavigation(webView) }
    }

    Column(Modifier.fillMaxSize().background(Ink).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("AZKTEK", color = Gold, fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            Text("BROWSER", color = Paper, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showAi = true }) { Text("✦ AI", color = Gold) }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = address, onValueChange = { address = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, shape = RoundedCornerShape(16.dp),
            placeholder = { Text("Search or enter website", color = Muted) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { navigate(address) })
        )
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(onClick = { webView?.goBack(); updateNavigation(webView) }, enabled = canGoBack) { Text("‹", color = Gold) }
            TextButton(onClick = { webView?.goForward(); updateNavigation(webView) }, enabled = canGoForward) { Text("›", color = Gold) }
            TextButton(onClick = { webView?.reload() }) { Text("↻", color = Gold) }
            Box {
                TextButton(onClick = { providerMenu = true }) { Text(provider.label, color = Gold) }
                DropdownMenu(expanded = providerMenu, onDismissRequest = { providerMenu = false }) {
                    SearchProvider.values().forEach { item ->
                        DropdownMenuItem(text = { Text(item.label) },
                            onClick = { provider = item; providerMenu = false })
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { videoUrl = webView?.url }) {
                Text("Video", color = Gold)
            }
            if (loading) Text("Loading…", color = Muted)
        }

        if (videoUrl != null) {
            Column(Modifier.fillMaxSize().weight(1f), verticalArrangement = Arrangement.Center) {
                Text("AZKTEK VIDEO PLAYER", color = Gold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                EmbeddedVideoPlayer(videoUrl!!) { videoUrl = null }
                TextButton(onClick = { videoUrl = null }) { Text("Close player", color = Gold) }
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize().weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                        settings.loadsImagesAutomatically = true
                        settings.blockNetworkImage = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)
                        settings.mediaPlaybackRequiresUserGesture = true
                        settings.safeBrowsingEnabled = true
                        webChromeClient = WebChromeClient()
                        setDownloadListener { url, userAgent, disposition, mime, _ ->
                            enqueueDownload(ctx, url, userAgent, disposition, mime)
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val scheme = request.url.scheme?.lowercase()
                                return scheme != "https" && scheme != "http"
                            }
                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                loading = true
                                if (!url.isNullOrBlank()) address = url
                            }
                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                                pageTitle = view.title ?: "AZKTEK Browser"
                                updateNavigation(view)
                            }
                        }
                        webView = this
                        loadUrl("https://www.google.com")
                    }
                },
                update = { webView = it }
            )
        }
        Text(pageTitle, color = Muted, style = MaterialTheme.typography.labelSmall,
            maxLines = 1, modifier = Modifier.padding(top = 5.dp))
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply { stopLoading(); webChromeClient = null; destroy() }
            webView = null
        }
    }

    if (showAi) {
        AlertDialog(
            onDismissRequest = { if (!aiBusy) showAi = false },
            containerColor = Panel,
            title = { Text("AZKTEK AI", color = Gold) },
            text = {
                Column {
                    OutlinedTextField(value = aiPrompt, onValueChange = { aiPrompt = it },
                        modifier = Modifier.fillMaxWidth(), label = { Text("Ask a question") })
                    if (aiBusy) Text("Thinking…", color = Muted, modifier = Modifier.padding(top = 8.dp))
                    if (aiError.isNotBlank()) Text(aiError, color = Color(0xFFFF8A80))
                    if (aiAnswer.isNotBlank()) Text(aiAnswer, color = Paper)
                }
            },
            confirmButton = {
                TextButton(enabled = aiPrompt.isNotBlank() && !aiBusy, onClick = {
                    aiBusy = true; aiError = ""; aiAnswer = ""
                    scope.launch {
                        try { aiAnswer = AiAssistantClient.ask(aiPrompt) }
                        catch (e: Exception) { aiError = e.message ?: "AI request failed" }
                        finally { aiBusy = false }
                    }
                }) { Text("Ask", color = Gold) }
            },
            dismissButton = { TextButton(onClick = { showAi = false }) { Text("Close", color = Muted) } }
        )
    }
}

@Composable
private fun EmbeddedVideoPlayer(url: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(230.dp),
        factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
        update = { it.player = player }
    )
}
