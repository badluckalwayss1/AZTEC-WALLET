package com.azktek.browser

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch
import java.util.Locale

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

private enum class SearchProvider(val label: String, val logo: Int) {
    GOOGLE("Google", R.drawable.brand_google),
    BING("Bing", R.drawable.brand_bing),
    DUCKDUCKGO("DuckDuckGo", R.drawable.brand_duckduckgo),
    YAHOO("Yahoo!", R.drawable.brand_yahoo);
    fun searchUrl(query: String) = when (this) {
        GOOGLE -> "https://www.google.com/search?q=${Uri.encode(query)}"
        BING -> "https://www.bing.com/search?q=${Uri.encode(query)}"
        DUCKDUCKGO -> "https://duckduckgo.com/?q=${Uri.encode(query)}"
        YAHOO -> "https://search.yahoo.com/search?p=${Uri.encode(query)}"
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
    var homeVisible by remember { mutableStateOf(true) }
    var provider by remember { mutableStateOf(SearchProvider.GOOGLE) }
    var providerMenu by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pendingUrl by remember { mutableStateOf<String?>(null) }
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
    var showYoutubeDownloadInfo by remember { mutableStateOf(false) }
    var browserPanel by remember { mutableStateOf("") }
    val historyItems = remember { mutableStateListOf<Pair<String, String>>() }
    val bookmarkItems = remember { mutableStateListOf<Pair<String, String>>() }
    val recentTabs = remember { mutableStateListOf<Pair<String, String>>() }

    fun updateNavigation(view: WebView?) {
        canGoBack = view?.canGoBack() == true
        canGoForward = view?.canGoForward() == true
    }
    fun navigate(raw: String) {
        try {
            val target = resolveAddress(raw, provider)
            address = target
            val wasHome = homeVisible
            homeVisible = false
            if (isVideoUrl(target)) {
                pendingUrl = null
                videoUrl = target
            } else if (wasHome || webView == null) {
                pendingUrl = target
            } else {
                webView?.loadUrl(target)
                pendingUrl = null
            }
        } catch (e: Exception) {
            pageTitle = e.message ?: "Unable to open address"
        }
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) navigate(spoken)
        }
    }
    fun startVoiceSearch() {
        val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Speak to search AZKTEK")
        }
        try {
            voiceSearchLauncher.launch(intent)
        } catch (_: Exception) {
            android.widget.Toast.makeText(context, "Voice search is not available on this device.", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    BackHandler(enabled = videoUrl != null || canGoBack) {
        if (videoUrl != null) videoUrl = null
        else { webView?.goBack(); updateNavigation(webView) }
    }

    if (browserPanel.isNotBlank()) {
        BrowserToolsPanel(
            page = browserPanel,
            history = historyItems,
            bookmarks = bookmarkItems,
            recentTabs = recentTabs,
            currentUrl = webView?.url.orEmpty(),
            currentTitle = webView?.title ?: "Current page",
            onBack = { browserPanel = "" },
            onNavigate = { target -> browserPanel = ""; navigate(target) },
            onBookmark = {
                val url = webView?.url.orEmpty()
                if (url.isNotBlank() && bookmarkItems.none { it.first == url })
                    bookmarkItems.add(0, url to (webView?.title ?: url))
                browserPanel = "Bookmarks"
            },
            onDownloads = {
                browserPanel = ""
                context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            },
            onClearHistory = { historyItems.clear() }
        )
    } else if (homeVisible && videoUrl == null) {
        AzktekHomeScreen(
            query = address,
            onQueryChange = { address = it },
            onSearch = { navigate(it) },
            onOpen = { navigate(it) },
            onAi = { showAi = true },
            onProvider = { provider = it },
            onVoiceSearch = { startVoiceSearch() },
            onMenu = { browserPanel = "Menu" }
        )
    } else {
    Column(Modifier.fillMaxSize().background(Ink).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("AZKTEK", color = Gold, fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            Text("BROWSER", color = Paper, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showAi = true }) { Text("✦ AI", color = Gold) }
            TextButton(onClick = { browserPanel = "Menu" }) { Text("⋮", color = Gold, style = MaterialTheme.typography.headlineSmall) }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = address, onValueChange = { address = it }, modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Paper),
            singleLine = true, shape = RoundedCornerShape(16.dp),
            placeholder = { Text("Search or enter website", color = Muted) },
            trailingIcon = {
                TextButton(onClick = { startVoiceSearch() }) { Text("🎙", color = Gold) }
            },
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
            TextButton(onClick = {
                val current = webView?.url.orEmpty()
                val host = Uri.parse(current).host.orEmpty().lowercase()
                if (host == "youtube.com" || host.endsWith(".youtube.com") ||
                    host == "youtu.be" || host.endsWith(".youtu.be")) {
                    showYoutubeDownloadInfo = true
                } else if (isVideoUrl(current)) {
                    try {
                        enqueueDownload(context, current, webView?.settings?.userAgentString, null, null)
                        android.widget.Toast.makeText(context, "Download started", android.widget.Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(context, "Unable to start download", android.widget.Toast.LENGTH_LONG).show()
                    }
                } else {
                    android.widget.Toast.makeText(context, "Use the website's own download link, or open a direct video file.", android.widget.Toast.LENGTH_LONG).show()
                }
            }) { Text("↓ Download", color = Gold) }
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
                                homeVisible = false
                                loading = true
                                if (!url.isNullOrBlank()) address = url
                            }
                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                                pageTitle = view.title ?: "AZKTEK Browser"
                                val visited = url.orEmpty()
                                if (visited.startsWith("http")) {
                                    val entry = visited to (view.title ?: visited)
                                    historyItems.removeAll { it.first == visited }
                                    historyItems.add(0, entry)
                                    while (historyItems.size > 100) historyItems.removeAt(historyItems.lastIndex)
                                    recentTabs.removeAll { it.first == visited }
                                    recentTabs.add(0, entry)
                                    while (recentTabs.size > 20) recentTabs.removeAt(recentTabs.lastIndex)
                                }
                                updateNavigation(view)
                            }
                        }
                        webView = this
                        val destination = pendingUrl ?: "https://www.google.com"
                        pendingUrl = null
                        loadUrl(destination)
                    }
                },
                update = {
                    if (webView !== it) webView = it
                    // If a navigation was requested while the WebView was being
                    // recreated, deliver it here rather than falling back to Google.
                    pendingUrl?.let { target ->
                        if (it.url != target) it.loadUrl(target)
                        pendingUrl = null
                    }
                },
                onRelease = {
                    if (webView === it) webView = null
                }
            )
        }
        Text(pageTitle, color = Muted, style = MaterialTheme.typography.labelSmall,
            maxLines = 1, modifier = Modifier.padding(top = 5.dp))
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF171717), RoundedCornerShape(16.dp))
                .padding(vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { homeVisible = true; videoUrl = null }) {
                Text("⌂  Home", color = Gold)
            }
            TextButton(onClick = {
                context.startActivity(android.content.Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            }) { Text("↓  Downloads", color = Paper) }
        }
    }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply { stopLoading(); webChromeClient = null; destroy() }
            webView = null
        }
    }

    if (showYoutubeDownloadInfo) {
        AlertDialog(
            onDismissRequest = { showYoutubeDownloadInfo = false },
            containerColor = Panel,
            title = { Text("YouTube downloads", color = Gold) },
            text = {
                Text(
                    "For YouTube videos, use YouTube's official Download / offline feature when it is available for that video and account (some downloads require YouTube Premium). AZKTEK cannot extract or save arbitrary YouTube streams. You can still download direct video files and website-provided downloads when permitted.",
                    color = Paper
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showYoutubeDownloadInfo = false
                    val current = webView?.url ?: "https://www.youtube.com"
                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(current)))
                }) { Text("Open YouTube", color = Gold) }
            },
            dismissButton = {
                TextButton(onClick = { showYoutubeDownloadInfo = false }) { Text("Close", color = Muted) }
            }
        )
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
private fun AzktekHomeScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onOpen: (String) -> Unit,
    onAi: () -> Unit,
    onProvider: (SearchProvider) -> Unit,
    onVoiceSearch: () -> Unit,
    onMenu: () -> Unit
) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().background(Ink).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = R.drawable.azktek_logo),
                contentDescription = "AZKTEK Browser logo",
                modifier = Modifier.height(48.dp)
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onMenu() }) { Text("⋮", color = Gold, style = MaterialTheme.typography.headlineSmall) }
        }
        Spacer(Modifier.height(22.dp))
        Text("Browse Faster.", color = Paper, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineMedium)
        Text("Explore More.", color = Gold, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(
            value = query, onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Paper),
            singleLine = true, shape = RoundedCornerShape(28.dp),
            placeholder = { Text("Search or enter address…", color = Muted) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onVoiceSearch) { Text("🎙", color = Gold) }
                    TextButton(onClick = { if (query.isNotBlank()) onSearch(query) }) {
                        Text("GO  →", color = Gold, fontWeight = FontWeight.Bold)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { if (query.isNotBlank()) onSearch(query) })
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(SearchProvider.GOOGLE, SearchProvider.BING, SearchProvider.DUCKDUCKGO, SearchProvider.YAHOO)
                .forEach { engine ->
                    TextButton(onClick = { onProvider(engine); if (query.isNotBlank()) onSearch(query) }) {
                        Image(
                            painter = painterResource(engine.logo),
                            contentDescription = engine.label,
                            modifier = Modifier.height(30.dp)
                        )
                    }
                }
        }
        Spacer(Modifier.height(12.dp))
        Text("QUICK ACCESS", color = Gold, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        val shortcuts = listOf(
            Triple("YouTube", R.drawable.brand_youtube, "https://www.youtube.com"),
            Triple("Facebook", R.drawable.brand_facebook, "https://www.facebook.com"),
            Triple("X", R.drawable.brand_x, "https://x.com"),
            Triple("Instagram", R.drawable.brand_instagram, "https://www.instagram.com"),
            Triple("TikTok", R.drawable.brand_tiktok, "https://www.tiktok.com"),
            Triple("Amazon", R.drawable.brand_amazon, "https://www.amazon.com"),
            Triple("Wikipedia", R.drawable.brand_wikipedia, "https://www.wikipedia.org"),
            Triple("ChatGPT", R.drawable.brand_chatgpt, "https://chatgpt.com"),
            Triple("Binance", R.drawable.brand_binance, "https://www.binance.com")
        )
        shortcuts.chunked(3).forEach { group ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                group.forEach { (label, logo, url) ->
                    Box(Modifier.weight(1f).background(Panel, RoundedCornerShape(14.dp))
                        .padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { onOpen(url) }) {
                            Image(
                                painter = painterResource(logo),
                                contentDescription = label,
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
                repeat(3 - group.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(7.dp))
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().background(
            Color(0xFF292113), RoundedCornerShape(18.dp)).padding(16.dp)) {
            Column {
                Text("✦  AZKTEK AI ASSISTANT", color = Gold, fontWeight = FontWeight.Bold)
                Text("Ask anything. Get instant answers.", color = Paper,
                    style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onAi) { Text("CHAT NOW  →", color = Gold, fontWeight = FontWeight.Bold) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔥  Trending Now", color = Paper, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        listOf("Bitcoin Price", "Crypto News", "Tech News", "AI Tools", "Live Football", "Movie News")
            .chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { term ->
                        Box(Modifier.weight(1f).background(Panel, RoundedCornerShape(24.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)) {
                            TextButton(onClick = { onSearch(term) }) {
                                Text("⌕  $term", color = Paper, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        Spacer(Modifier.height(18.dp))
        Text("◷  Recent History", color = Paper, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(14.dp)) {
            TextButton(onClick = { onOpen("https://www.google.com") }) {
                Column {
                    Text("Google", color = Paper, fontWeight = FontWeight.SemiBold)
                    Text("https://www.google.com", color = Muted,
                        style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().background(Color(0xFF171717), RoundedCornerShape(16.dp))
            .padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = {}) { Text("⌂  Home", color = Gold) }
            TextButton(onClick = {
                context.startActivity(android.content.Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            }) { Text("↓  Downloads", color = Paper) }
            TextButton(onClick = {}) { Text("▣  Bookmarks", color = Paper) }
            TextButton(onClick = {}) { Text("⚙  Settings", color = Paper) }
        }
    }
}


@Composable
private fun BrowserToolsPanel(
    page: String,
    history: List<Pair<String, String>>,
    bookmarks: List<Pair<String, String>>,
    recentTabs: List<Pair<String, String>>,
    currentUrl: String,
    currentTitle: String,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onBookmark: () -> Unit,
    onDownloads: () -> Unit,
    onClearHistory: () -> Unit
) {
    var selected by remember(page) { mutableStateOf(page) }
    Column(
        Modifier.fillMaxSize().background(Ink).padding(18.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (selected == "Menu") onBack() else selected = "Menu" }) {
                Text("‹ Back", color = Gold)
            }
            Spacer(Modifier.weight(1f))
            Text("AZKTEK", color = Gold, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(18.dp))
        Text(if (selected == "Menu") "Browser menu" else selected,
            color = Paper, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        if (selected == "Menu") {
            listOf("History", "Bookmarks", "Downloads", "Recent tabs", "Settings").forEach { item ->
                TextButton(onClick = {
                    when (item) {
                        "Downloads" -> onDownloads()
                        else -> selected = item
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("  $item                                      ›", color = Paper,
                        style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
            }
            TextButton(onClick = onBookmark, enabled = currentUrl.startsWith("http")) {
                Text("☆  Bookmark current page", color = Gold)
            }
        } else when (selected) {
            "History" -> {
                TextButton(onClick = onClearHistory) { Text("Clear browsing history", color = Gold) }
                if (history.isEmpty()) Text("No browsing history yet.", color = Muted)
                history.forEach { (url, title) ->
                    TextButton(onClick = { onNavigate(url) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(title, color = Paper, maxLines = 1)
                            Text(url, color = Muted, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            "Bookmarks" -> {
                if (bookmarks.isEmpty()) Text("No bookmarks yet. Use 'Bookmark current page' from the menu.", color = Muted)
                bookmarks.forEach { (url, title) ->
                    TextButton(onClick = { onNavigate(url) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(title, color = Paper, maxLines = 1)
                            Text(url, color = Muted, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            "Recent tabs" -> {
                if (recentTabs.isEmpty()) Text("No recent tabs yet.", color = Muted)
                recentTabs.forEach { (url, title) ->
                    TextButton(onClick = { onNavigate(url) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(title, color = Paper, maxLines = 1)
                            Text(url, color = Muted, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            "Settings" -> {
                Text("Search engine and browser preferences", color = Muted)
                Text("Current page: $currentTitle", color = Paper)
                Text("Homepage: AZKTEK Browser", color = Paper)
                Text("Downloads are saved using Android Download Manager.", color = Muted)
            }
        }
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
