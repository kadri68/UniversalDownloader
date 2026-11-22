package com.kadri.universaldownloader.ui.screens.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kadri.universaldownloader.data.model.MediaType
import com.kadri.universaldownloader.data.model.SniffedMedia
import com.kadri.universaldownloader.engine.StorageHelper
import com.kadri.universaldownloader.ui.MainViewModel
import com.kadri.universaldownloader.ui.components.SniffedMediaItemRow
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    viewModel: MainViewModel,
    onDownloadTriggered: () -> Unit
) {
    val context = LocalContext.current
    val sniffedMediaList by viewModel.sniffedMediaList.collectAsState()

    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var urlBarText by remember { mutableStateOf("https://www.google.com") }
    var currentWebUrl by remember { mutableStateOf("https://www.google.com") }
    var webProgress by remember { mutableFloatStateOf(0f) }
    var isPageLoading by remember { mutableStateOf(false) }

    var showBottomSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    // Handle back button for webView navigation
    BackHandler(enabled = webViewInstance?.canGoBack() == true) {
        webViewInstance?.goBack()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Browser Address Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { webViewInstance?.goBack() },
                    enabled = webViewInstance?.canGoBack() == true,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(imageVector = Icons.Default.ArrowForward, contentDescription = "الرجوع")
                }

                IconButton(
                    onClick = { webViewInstance?.goForward() },
                    enabled = webViewInstance?.canGoForward() == true,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "التقدم")
                }

                IconButton(
                    onClick = {
                        if (isPageLoading) webViewInstance?.stopLoading() else webViewInstance?.reload()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isPageLoading) Icons.Default.Close else Icons.Default.Refresh,
                        contentDescription = "تحديث"
                    )
                }

                // URL Input Field with LTR
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = urlBarText,
                        onValueChange = { urlBarText = it },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        placeholder = { Text("بحث أو إدخال عنوان URL…", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            IconButton(onClick = {
                                val destination = formatUrlOrQuery(urlBarText)
                                webViewInstance?.loadUrl(destination)
                            }) {
                                Icon(imageVector = Icons.Default.Search, contentDescription = "انتقال", modifier = Modifier.size(18.dp))
                            }
                        }
                    )
                }
            }

            // Page Loading Progress
            if (isPageLoading && webProgress < 1f) {
                LinearProgressIndicator(
                    progress = { webProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // WebView
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            builtInZoomControls = true
                            displayZoomControls = false
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            userAgentString = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                        }

                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                webProgress = newProgress / 100f
                                isPageLoading = (newProgress < 100)
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isPageLoading = true
                                url?.let {
                                    currentWebUrl = it
                                    urlBarText = it
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isPageLoading = false
                                url?.let {
                                    currentWebUrl = it
                                    urlBarText = it
                                }
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                request?.url?.toString()?.let { reqUrl ->
                                    inspectAndSniffUrl(reqUrl, viewModel)
                                }
                                return super.shouldInterceptRequest(view, request)
                            }
                        }

                        // Catch direct file downloads triggered by user clicks
                        setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
                            val cleanName = guessFilenameFromDownload(url, contentDisposition)
                            val mediaType = MediaType.fromMimeOrUrl(mimetype, cleanName)
                            val sniffed = SniffedMedia(
                                url = url,
                                fileName = cleanName,
                                mimeType = mimetype ?: "*/*",
                                contentLength = contentLength,
                                mediaType = mediaType
                            )
                            viewModel.addSniffedMedia(sniffed)
                            Toast.makeText(ctx, "تم التقاط ملف للتحميل: $cleanName", Toast.LENGTH_SHORT).show()
                            showBottomSheet = true
                        }

                        loadUrl("https://www.google.com")
                        webViewInstance = this
                    }
                },
                update = { webView ->
                    webViewInstance = webView
                }
            )
        }

        // Floating Action Button with Sniffed Media Badge
        if (sniffedMediaList.isNotEmpty()) {
            FloatingActionButton(
                onClick = { showBottomSheet = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                BadgedBox(
                    badge = {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ) {
                            Text(
                                text = "${sniffedMediaList.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "الوسائط المكتشفة",
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Modal Bottom Sheet for Sniffed Media
        if (showBottomSheet) {
            ModalBottomSheet(
                onDismissRequest = { showBottomSheet = false },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الوسائط المكتشفة (${sniffedMediaList.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { viewModel.clearSniffedMedia() }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "مسح القائمة")
                        }
                    }

                    if (sniffedMediaList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "لم يتم اكتشاف أي ملفات بعد",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(sniffedMediaList, key = { it.id }) { item ->
                                SniffedMediaItemRow(
                                    media = item,
                                    onDownloadClick = { media ->
                                        viewModel.startDownload(
                                            url = media.url,
                                            customFileName = media.fileName,
                                            mimeType = media.mimeType
                                        )
                                        Toast.makeText(context, "بدأ تحميل: ${media.fileName}", Toast.LENGTH_SHORT).show()
                                        scope.launch {
                                            sheetState.hide()
                                            showBottomSheet = false
                                            onDownloadTriggered()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatUrlOrQuery(input: String): String {
    val trimmed = input.trim()
    return when {
        trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
        trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
        else -> "https://www.google.com/search?q=" + java.net.URLEncoder.encode(trimmed, "UTF-8")
    }
}

private fun inspectAndSniffUrl(url: String, viewModel: MainViewModel) {
    val clean = url.substringBefore('?').lowercase(Locale.ROOT)
    val isMedia = clean.endsWith(".mp4") || clean.endsWith(".mkv") || clean.endsWith(".webm") ||
            clean.endsWith(".m3u8") || clean.endsWith(".avi") || clean.endsWith(".mp3") ||
            clean.endsWith(".m4a") || clean.endsWith(".pdf") || clean.endsWith(".apk") ||
            clean.endsWith(".zip") || clean.endsWith(".rar") || clean.endsWith(".iso") ||
            url.contains(".m3u8")

    if (isMedia) {
        val fileName = StorageHelper.sanitizeFileName(url.substringBefore('?').substringAfterLast('/'))
        val mimeType = StorageHelper.getMimeType(fileName)
        val mediaType = MediaType.fromMimeOrUrl(mimeType, url)

        val sniffed = SniffedMedia(
            url = url,
            fileName = fileName,
            mimeType = mimeType,
            mediaType = mediaType
        )
        viewModel.addSniffedMedia(sniffed)
    }
}

private fun guessFilenameFromDownload(url: String, contentDisposition: String?): String {
    if (!contentDisposition.isNullOrBlank()) {
        val pattern = Regex("filename\\s*=\\s*\"?([^\"]+)\"?", RegexOption.IGNORE_CASE)
        val match = pattern.find(contentDisposition)
        if (match != null) {
            val name = match.groupValues[1]
            return try {
                URLDecoder.decode(name, "UTF-8")
            } catch (_: Exception) {
                name
            }
        }
    }
    val cleanUrl = url.substringBefore('?').substringBefore('#')
    val lastSegment = cleanUrl.substringAfterLast('/', "")
    return if (lastSegment.isNotBlank()) {
        try {
            URLDecoder.decode(lastSegment, "UTF-8")
        } catch (_: Exception) {
            lastSegment
        }
    } else {
        "file_${System.currentTimeMillis()}.bin"
    }
}
