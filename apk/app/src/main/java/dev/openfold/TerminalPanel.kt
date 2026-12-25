package dev.openfold

import android.annotation.SuppressLint
import android.net.Uri
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

@Composable
internal fun TerminalPanel(vm: Workspace, session: Session, modifier: Modifier, tui: Boolean) {
    val directory = session.location.directory
    val scope = rememberCoroutineScope()
    var webView by remember(directory) { mutableStateOf<WebView?>(null) }
    var ready by remember(directory) { mutableStateOf(false) }
    var size by remember(directory) { mutableStateOf<Pair<Int, Int>?>(null) }
    var socket by remember(directory) { mutableStateOf<WebSocket?>(null) }
    var terminal by remember(directory) { mutableStateOf<RemoteTerminal?>(null) }
    var connected by remember(directory) { mutableStateOf(false) }
    var opening by remember(directory) { mutableStateOf(true) }
    var stopping by remember(directory) { mutableStateOf(false) }
    var error by remember(directory) { mutableStateOf<Int?>(null) }
    var wantsConnection by remember(directory) { mutableStateOf(true) }
    var attempt by remember(directory) { mutableIntStateOf(0) }

    LaunchedEffect(webView, ready, wantsConnection, attempt) {
        val viewer = webView ?: return@LaunchedEffect
        if (!ready || !wantsConnection) return@LaunchedEffect
        var opened: WebSocket? = null
        val output = Channel<String>(capacity = 64)
        val api = vm.serverApi()
        var owned: RemoteTerminal? = null
        try {
            opening = true
            connected = false
            error = null
            val active = api.openTerminal(session, tui)
            if (tui) owned = active
            terminal = active
            viewer.evaluateJavascript("window.openFoldReset()", null)
            launch {
                for (text in output) {
                    viewer.evaluateJavascript("window.openFoldWrite(${JSONObject.quote(text)})", null)
                }
            }
            fun disconnected(source: WebSocket, reason: Int?) {
                scope.launch {
                    if (socket !== source) return@launch
                    socket = null
                    connected = false
                    opening = false
                    error = reason
                }
            }
            opened = api.connectTerminal(active.id, directory, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    scope.launch {
                        if (socket === webSocket) {
                            connected = true
                            opening = false
                        }
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (output.trySend(text).isFailure) {
                        webSocket.cancel()
                        disconnected(webSocket, R.string.terminal_disconnected)
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) =
                    disconnected(webSocket, null)

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) =
                    disconnected(webSocket, response?.let { OpenCode.failure(HttpFailure(it.code)).label }
                        ?: OpenCode.failure(t).label)
            })
            socket = opened
            awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            opening = false
            error = OpenCode.failure(e).label
        } finally {
            opened?.cancel()
            if (socket === opened) socket = null
            output.close()
            owned?.let { active ->
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    runCatching { api.stopTerminal(active.id, directory) }
                }
            }
        }
    }

    LaunchedEffect(terminal, connected, size) {
        val active = terminal ?: return@LaunchedEffect
        val (columns, rows) = size ?: return@LaunchedEffect
        if (!connected) return@LaunchedEffect
        try {
            vm.serverApi().resizeTerminal(active.id, directory, columns, rows)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Terminal input stays available if the server rejects an optional size update.
        }
    }

    Column(modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (connected) {
                    val padding = PaddingValues(horizontal = 8.dp)
                    if (tui) {
                        for ((label, input) in listOf("/" to "/", "@" to "@", "Ctrl+P" to "\u0010", "Enter" to "\r")) {
                            TextButton({ socket?.send(input) }, contentPadding = padding) { Text(label) }
                        }
                    }
                    TextButton({ socket?.send("\u0003") }, contentPadding = padding) { Text("Ctrl+C") }
                    TextButton({ socket?.send("\t") }, contentPadding = padding) { Text("Tab") }
                    TextButton({ socket?.send("\u001b") }, contentPadding = padding) { Text("Esc") }
                    TextButton({ socket?.send("\u001b[A") }, contentPadding = padding) { Text("↑") }
                    TextButton({ socket?.send("\u001b[B") }, contentPadding = padding) { Text("↓") }
                } else {
                    TextButton(
                        onClick = { wantsConnection = true; attempt++ },
                        enabled = !opening && !stopping
                    ) { Text(stringResource(if (terminal == null) R.string.terminal_connect else R.string.terminal_reconnect)) }
                }
            }
            if (!tui) terminal?.let { active ->
                IconButton(
                    onClick = {
                        stopping = true
                        scope.launch {
                            try {
                                vm.serverApi().stopTerminal(active.id, directory)
                                wantsConnection = false
                                socket?.close(1000, null)
                                socket = null
                                terminal = null
                                connected = false
                                opening = false
                                error = null
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = OpenCode.failure(e).label
                            } finally {
                                stopping = false
                            }
                        }
                    },
                    enabled = !opening && !stopping
                ) { Icon(Icons.Default.Close, stringResource(R.string.terminal_stop)) }
            }
        }
        if (opening || error != null || !connected) {
            Text(
                stringResource(error ?: if (opening) R.string.terminal_connecting else R.string.terminal_disconnected),
                Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                color = if (error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { context ->
                WebView(context).also { viewer ->
                    viewer.configureTerminal(
                        onReady = { ready = true },
                        onInput = { socket?.send(it) },
                        onResize = { columns, rows ->
                            size = columns.coerceIn(2, 400) to rows.coerceIn(2, 160)
                        }
                    )
                    webView = viewer
                }
            },
            onRelease = { viewer ->
                viewer.removeJavascriptInterface("OpenFoldTerminal")
                viewer.stopLoading()
                viewer.destroy()
            }
        )
    }
}

private const val terminalHost = "openfold-terminal.invalid"
private val terminalAssets = mapOf(
    "/index.html" to "text/html",
    "/terminal.css" to "text/css",
    "/terminal.js" to "application/javascript",
    "/xterm.js" to "application/javascript",
    "/xterm.css" to "text/css",
    "/addon-fit.js" to "application/javascript"
)

@SuppressLint("SetJavaScriptEnabled")
private fun WebView.configureTerminal(
    onReady: () -> Unit,
    onInput: (String) -> Unit,
    onResize: (Int, Int) -> Unit
) {
    setBackgroundColor(android.graphics.Color.rgb(16, 16, 16))
    settings.javaScriptEnabled = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
            val url: Uri = request.url
            val path = url.path
            val mimeType = terminalAssets[path]
            if (url.scheme == "https" && url.host == terminalHost && mimeType != null && path != null) {
                return WebResourceResponse(mimeType, "UTF-8", context.assets.open("terminal$path"))
            }
            return WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", emptyMap(), ByteArrayInputStream(ByteArray(0)))
        }
    }
    addJavascriptInterface(TerminalBridge(this, onReady, onInput, onResize), "OpenFoldTerminal")
    loadUrl("https://$terminalHost/index.html")
}

internal class TerminalBridge(
    private val viewer: WebView,
    private val onReady: () -> Unit,
    private val onInput: (String) -> Unit,
    private val onResize: (Int, Int) -> Unit
) {
    @JavascriptInterface
    fun ready() { viewer.post { onReady() } }

    @JavascriptInterface
    fun input(text: String) { viewer.post { onInput(text) } }

    @JavascriptInterface
    fun resize(columns: Int, rows: Int) { viewer.post { onResize(columns, rows) } }
}
