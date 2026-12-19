package com.example.intelligence

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.local.CodeProjectFiles
import com.example.core.local.codeStudioHash
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONTokener

internal fun previewLocalPath(scheme: String?, host: String?, port: Int, encodedPath: String?, expectedHost: String): String? {
    if (scheme != "https" || host != expectedHost || (port != -1 && port != 443)) return null
    val path = encodedPath?.removePrefix("/")?.ifEmpty { CodeProjectFiles.ENTRY } ?: return null
    return runCatching { CodeProjectFiles.validatePath(path) }.getOrNull()
}

private const val CSP = "default-src 'none'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; media-src 'self' data: blob:; connect-src 'self'; object-src 'none'; frame-src 'none'; form-action 'none'; base-uri 'none'; worker-src 'none'"

internal fun sandboxHtml(html: String, width: Int): String {
    val result = codeStudioViewportHtml(html, width)
    val csp = "<meta http-equiv=\"Content-Security-Policy\" content=\"$CSP\">"
    val head = Regex("(?is)<head(?:\\s[^>]*)?>").find(result)
    return if (head != null) result.substring(0, head.range.last + 1) + csp + result.substring(head.range.last + 1)
    else Regex("(?is)<html(?:\\s[^>]*)?>").find(result)?.let {
        result.substring(0, it.range.last + 1) + "<head>$csp</head>" + result.substring(it.range.last + 1)
    } ?: result
}

private val INSPECT_SCRIPT = """
(function () {
  if (window.__orbitInspectHandler) document.removeEventListener('click',window.__orbitInspectHandler,true);
  window.__orbitSelection = null;
  window.__orbitInspectHandler = function(e) {
    e.preventDefault(); e.stopImmediatePropagation();
    var node=e.target;
    if (!node || node.nodeType!==1) return;
    var parts=[], el=node;
    while(el && el.nodeType===1 && parts.length<20) {
      var n=1, sib=el.previousElementSibling;
      while(sib){if(sib.tagName===el.tagName)n++;sib=sib.previousElementSibling;}
      parts.unshift(el.tagName.toLowerCase()+':nth-of-type('+n+')');
      el=el.parentElement;
    }
    var previous=window.__orbitHighlighted;
    if(previous) previous.el.style.outline=previous.outline;
    window.__orbitHighlighted={el:node,outline:node.style.outline};
    node.style.outline='3px solid #38BDF8';
    window.__orbitSelection=JSON.stringify({selector:parts.join(' > '),tag:node.tagName.toLowerCase(),id:(node.id||'').slice(0,100),classes:(typeof node.className==='string'?node.className:'').slice(0,150)});
    document.removeEventListener('click',window.__orbitInspectHandler,true);
  };
  document.addEventListener('click',window.__orbitInspectHandler,true);
})();
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun CodeStudioPreviewPanel(
    appId: String,
    files: Map<String, String>,
    reloadNonce: Int,
    consoleErrors: List<String>,
    isGenerating: Boolean,
    accent: Color,
    onReload: () -> Unit,
    onConsoleError: (String) -> Unit,
    onFixErrorsWithAi: () -> Unit,
    onInspectCode: () -> Unit,
    onVisualSelection: (String) -> Unit,
    readOnly: Boolean = false
) {
    var width by remember(appId) { mutableStateOf(390) }
    var full by remember { mutableStateOf(false) }
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                listOf(390 to "Móvil", 768 to "Tablet", 1280 to "Escritorio").forEach { (pixels, label) ->
                    FilterChip(selected = width == pixels, onClick = { width = pixels }, label = { Text("$label · $pixels") }, modifier = Modifier.padding(end = 4.dp))
                }
            }
            PreviewSandbox(appId, files, width, reloadNonce, full, accent, onReload, { full = !full }, onConsoleError, onVisualSelection, readOnly,
                modifier = Modifier.weight(1f).fillMaxWidth())
            if (!full && !readOnly) {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    TextButton(onClick = onInspectCode) { Text("Archivos") }
                    if (consoleErrors.isNotEmpty()) TextButton(onClick = onFixErrorsWithAi, enabled = !isGenerating) { Text("Proponer reparación") }
                }
                if (consoleErrors.isNotEmpty()) Text(consoleErrors.last(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall, maxLines = 2)
            }
        }
    }
    if (full) {
        Dialog(onDismissRequest = { full = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) { body() }
        }
    } else body()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PreviewSandbox(
    appId: String, files: Map<String, String>, width: Int, reloadNonce: Int, full: Boolean,
    accent: Color, onReload: () -> Unit, onToggleFull: () -> Unit,
    onConsole: (String) -> Unit, onPick: (String) -> Unit, readOnly: Boolean, modifier: Modifier
) {
    val host = remember(appId) { "app-" + codeStudioHash(appId).take(32) + ".orbit.invalid" }
    val origin = "https://$host/"
    val latest = remember(host) { AtomicReference(files to width) }
    val consoleCallback by rememberUpdatedState(onConsole)
    var webView by remember(host) { mutableStateOf<WebView?>(null) }
    var actualWidth by remember { mutableStateOf("") }
    var inspectHint by remember { mutableStateOf("") }
    val signature = remember(files, width, reloadNonce) { CodeProjectFiles.snapshotHash(files) + ":$width:$reloadNonce" }

    Column(modifier) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton(onClick = onReload) { Text("Recargar") }
            if (!readOnly) TextButton(onClick = onToggleFull) { Text(if (full) "Salir pantalla completa" else "Pantalla completa") }
            if (!readOnly) TextButton(onClick = {
                webView?.evaluateJavascript(INSPECT_SCRIPT, null)
                inspectHint = "Toca un elemento de la vista y luego Usar selección."
            }, enabled = webView != null) { Text("Seleccionar elemento") }
            if (!readOnly) TextButton(onClick = {
                webView?.evaluateJavascript("window.__orbitSelection || null") { raw ->
                    val value = runCatching { JSONTokener(raw ?: "null").nextValue() as? String }.getOrNull()
                    if (value.isNullOrBlank()) inspectHint = "Selecciona un elemento primero."
                    else { inspectHint = ""; onPick(value.take(1200)) }
                }
            }, enabled = webView != null && inspectHint.isNotBlank()) { Text("Usar selección") }
        }
        if (inspectHint.isNotEmpty()) Text(inspectHint, color = accent, style = MaterialTheme.typography.labelSmall)
        Text("Viewport solicitado: $width px${actualWidth.takeIf { it.isNotEmpty() }?.let { " · CSS real: $it px" }.orEmpty()} · Pellizca para zoom", style = MaterialTheme.typography.labelSmall)
        key(host) {
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.blockNetworkLoads = true
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)
                        settings.mediaPlaybackRequiresUserGesture = true
                        @Suppress("DEPRECATION")
                        settings.allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        settings.allowUniversalAccessFromFileURLs = false
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        setDownloadListener { _, _, _, _, _ -> }
                        fun path(request: WebResourceRequest?): String? {
                            val url = request?.url ?: return null
                            return previewLocalPath(url.scheme, url.host, url.port, url.encodedPath, host)
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val local = path(request) ?: return true
                                return request?.method != "GET" || !local.endsWith(".html", true) || local !in latest.get().first
                            }

                            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                val scheme = request?.url?.scheme
                                if (scheme == "data" || scheme == "blob" || scheme == "about") return null
                                val local = path(request)
                                val snapshot = latest.get()
                                val content = if (request?.method == "GET" && local != null) snapshot.first[local] else null
                                if (local == null || content == null) return WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(byteArrayOf()))
                                val mime = CodeProjectFiles.mime(local)
                                val body = if (mime == "text/html") sandboxHtml(content, snapshot.second) else content
                                val bytes = runCatching { CodeProjectFiles.bytesFor(local, body) }.getOrElse {
                                    return WebResourceResponse("text/plain", "UTF-8", 403, "Invalid asset", emptyMap(), ByteArrayInputStream(byteArrayOf()))
                                }
                                return WebResourceResponse(mime, if (CodeProjectFiles.isBinary(local)) null else "UTF-8", 200, "OK",
                                    mapOf("Cache-Control" to "no-store", "Content-Security-Policy" to CSP, "X-Content-Type-Options" to "nosniff"),
                                    ByteArrayInputStream(bytes))
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                inspectHint = ""
                                view?.evaluateJavascript("window.innerWidth") { result -> actualWidth = result?.filter { it.isDigit() }.orEmpty().take(6) }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onPermissionRequest(request: android.webkit.PermissionRequest?) { request?.deny() }
                            override fun onConsoleMessage(message: ConsoleMessage?): Boolean {
                                if (message != null && message.messageLevel() in setOf(ConsoleMessage.MessageLevel.ERROR, ConsoleMessage.MessageLevel.WARNING)) {
                                    val source = message.sourceId().orEmpty().removePrefix(origin).take(180)
                                    consoleCallback("${message.messageLevel()} · $source:${message.lineNumber()} · ${message.message().orEmpty().take(700)}")
                                }
                                return true
                            }
                        }
                    }.also { webView = it }
                },
                update = { view ->
                    latest.set(files to width)
                    if (view.tag != signature) {
                        view.tag = signature
                        actualWidth = ""
                        inspectHint = ""
                        view.loadDataWithBaseURL(origin + CodeProjectFiles.ENTRY, sandboxHtml(files.getValue(CodeProjectFiles.ENTRY), width), "text/html", "UTF-8", null)
                    }
                },
                onReset = null,
                onRelease = { view ->
                    if (webView === view) webView = null
                    view.stopLoading()
                    view.webChromeClient = null
                    view.removeAllViews()
                    view.destroy()
                }
            )
        }
    }
}
