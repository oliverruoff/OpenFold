package dev.openfold

import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import okio.Path
import okio.Path.Companion.toPath

internal val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
internal fun body(vararg entries: Pair<String, JsonElement>) = JsonObject(mapOf(*entries))
internal fun textBody(key: String, value: String) = body(key to JsonPrimitive(value))

@Serializable internal data class Profile(val id: String, val name: String, val address: String) {
    val label get() = name.ifBlank { address }
}
@Serializable internal data class ServerInfo(val version: String, val pid: Long, val urls: List<String>, val paths: ServerPaths)
@Serializable internal data class ServerPaths(val tmp: String)
@Serializable internal data class SlashCommand(val name: String, val description: String? = null)
@Serializable internal data class ProviderIntegration(
    val id: String, val name: String, val methods: List<ProviderMethod>,
    val connections: List<JsonObject> = emptyList()
)
@Serializable internal data class ProviderMethod(
    val type: String, val id: String? = null, val label: String? = null,
    val form: List<FormField> = emptyList()
)
@Serializable internal data class ProviderAttempt(
    val attemptID: String, val url: String? = null, val instructions: String? = null, val mode: String? = null
)
@Serializable internal data class ProviderAttemptStatus(val status: String)
@Serializable internal data class RemoteTerminal(val id: String, val title: String, val cwd: String, val status: String)
@Serializable internal data class Location(val directory: String)
@Serializable private data class FileSystemEntry(val path: String, val type: String)
internal data class ServerFolder(val name: String, val path: String)
@Serializable internal data class Project(val id: String, val canonical: String, val name: String? = null, val sandboxes: List<String> = emptyList()) {
    val label get() = name ?: canonical.substringAfterLast('/').ifBlank { canonical }
}
@Serializable internal data class ServerLocation(val directory: String, val project: LocationProject)
@Serializable internal data class LocationProject(val id: String, val canonical: String)
@Serializable internal data class Session(val id: String, val title: String? = null, val location: Location, val agent: String? = null, val model: ModelRef? = null, val outcome: String? = null,
    val projectID: String? = null, val parentID: String? = null, val time: SessionTime? = null)
@Serializable internal data class SessionTime(val archived: Double? = null)
@Serializable internal data class ModelRef(val id: String, val providerID: String, val variant: String? = null)
@Serializable internal data class Model(val id: String, val providerID: String, val name: String, val enabled: Boolean = true,
    val variants: List<ModelVariant> = emptyList()
) {
    val ref get() = ModelRef(id, providerID)
}
@Serializable internal data class ModelVariant(val id: String)
@Serializable internal data class Agent(val id: String, val name: String, val mode: String, val hidden: Boolean = false)
@Serializable internal data class Message(val id: String, val type: String, val text: String? = null, val command: String? = null, val content: List<MessagePart> = emptyList(), val error: JsonObject? = null, val output: JsonObject? = null, val time: MessageTime? = null,
    val agent: String? = null, val model: ModelRef? = null, val summary: String? = null,
    val description: String? = null, val name: String? = null, val files: List<Attachment> = emptyList()) {
    val completed get() = time?.completed != null
}
@Serializable internal data class Attachment(val name: String? = null, val mime: String? = null)
@Serializable internal data class MessageTime(val completed: Double? = null)
@Serializable internal data class MessagePart(val type: String, val text: String? = null, val name: String? = null, val state: ToolState? = null)
@Serializable internal data class ToolState(val status: String, val input: JsonElement? = null,
    val content: List<JsonObject> = emptyList(), val error: JsonObject? = null, val metadata: JsonObject? = null
)
@Serializable internal data class FileDiff(val file: String, val patch: String, val status: String, val additions: Long, val deletions: Long,
    val fromToolLog: Boolean = false
)
@Serializable internal data class Permission(val id: String, val sessionID: String, val action: String, val resources: List<String>, val message: String? = null)
@Serializable internal data class Form(val id: String, val sessionID: String, val title: String, val fields: List<FormField>)
@Serializable internal data class FormField(
    val key: String, val type: String, val title: String? = null, val description: String? = null,
    val required: Boolean = false, val hidden: Boolean = false, val options: List<FormOption> = emptyList(),
    val custom: Boolean = false, val default: JsonElement? = null, val url: String? = null,
    val placeholder: String? = null, val format: String? = null, val minItems: Int? = null, val maxItems: Int? = null,
    val minLength: Int? = null, val maxLength: Int? = null, val pattern: String? = null,
    val minimum: JsonPrimitive? = null, val maximum: JsonPrimitive? = null,
    @kotlinx.serialization.SerialName("when") val whenVisible: List<FormCondition> = emptyList()
)
@Serializable internal data class FormCondition(val key: String, val op: String, val value: JsonPrimitive)
@Serializable internal data class FormOption(val value: String, val label: String, val description: String? = null)
@Serializable internal data class ServerEvent(val id: String, val type: String, val location: Location? = null, val data: JsonObject) {
    fun field(key: String) = (data[key] as? JsonPrimitive)?.contentOrNull
}
@Serializable internal data class Cursor(val next: String? = null)
@Serializable internal data class Page<T>(val data: List<T>, val cursor: Cursor)
@Serializable internal data class Envelope<T>(val data: T)

internal enum class Failure(val label: Int) {
    Qr(R.string.error_qr), Camera(R.string.error_camera), Gateway(R.string.error_gateway),
    Address(R.string.error_address), Auth(R.string.error_auth), Network(R.string.error_network),
    Tls(R.string.error_tls), Version(R.string.error_version), Response(R.string.error_response),
    Http(R.string.error_http), Storage(R.string.error_storage), Uncertain(R.string.error_uncertain)
}
internal class ApiFailure(val kind: Failure) : IOException()
internal class HttpFailure(val status: Int) : IOException()

internal fun address(raw: String): HttpUrl {
    val trimmed = raw.trim()
    val candidate = if ("://" in trimmed) trimmed else "https://$trimmed"
    val result = candidate.toHttpUrlOrNull()?.takeIf {
        it.username.isEmpty() && it.password.isEmpty() && it.query == null && it.fragment == null &&
            '@' !in candidate.substringAfter("://").substringBefore('/') &&
            candidate.none(Char::isWhitespace) && '\\' !in candidate
    } ?: throw ApiFailure(Failure.Address)
    return result.newBuilder().encodedPath(result.encodedPath.trimEnd('/') + "/").build()
}

@Serializable private data class PairingQr(val code: String, val urls: List<String>)
private val pairingCode = Regex("[A-Za-z0-9_-]+")

internal fun scannedPairing(text: String): HttpUrl? = runCatching {
    val input = text.trim()
    if (!input.startsWith("{")) {
        return@runCatching address(input).takeIf { it.isHttps && pairingBase(it) != null }
    }
    // The CLI prints a link, but encodes the code and candidate servers separately.
    val qr = json.decodeFromString<PairingQr>(input)
    if (!pairingCode.matches(qr.code)) return null
    val base = qr.urls.firstNotNullOfOrNull { url ->
        if (!url.startsWith("https://", ignoreCase = true)) null
        else runCatching { address(url).takeIf { pairingBase(it) == null } }.getOrNull()
    } ?: return null
    base.newBuilder().addPathSegments("auth/connect").addPathSegment(qr.code).addPathSegment("").build()
}.getOrNull()

internal fun pairingBase(link: HttpUrl): HttpUrl? {
    val parts = link.pathSegments.dropLastWhile(String::isEmpty)
    if ("/auth/connect/" !in link.encodedPath) return null
    if (parts.size < 3 || parts.takeLast(3).take(2) != listOf("auth", "connect") ||
        !parts.last().matches(pairingCode)) throw ApiFailure(Failure.Address)
    return link.newBuilder().encodedPath(link.encodedPath.substringBeforeLast("/auth/connect/") + "/").build()
}

private fun InetAddress.isPrivate(): Boolean {
    val bytes = address
    val first = bytes[0].toInt() and 255
    val second = bytes[1].toInt() and 255
    return isLoopbackAddress || isSiteLocalAddress || isLinkLocalAddress ||
        (bytes.size == 4 && first == 100 && second in 64..127) ||
        (bytes.size == 16 && first and 254 == 252)
}

internal class OpenCode(private val base: HttpUrl, password: String) {
    private val auth = password.takeIf(String::isNotEmpty)?.let { Credentials.basic("opencode", it, Charsets.UTF_8) }
    private val http = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .apply {
            if (!base.isHttps) {
                proxy(java.net.Proxy.NO_PROXY)
                addNetworkInterceptor { chain ->
                    val peer = chain.connection()?.socket()?.inetAddress
                    if (peer?.isPrivate() != true) throw ApiFailure(Failure.Address)
                    chain.proceed(chain.request())
                }
                dns(object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> =
                        Dns.SYSTEM.lookup(hostname).filter { it.isPrivate() }.ifEmpty {
                            throw UnknownHostException(hostname)
                        }
                })
            }
        }
        .build()
    private val freshHttp = http.newBuilder()
        .connectionPool(ConnectionPool(0, 1, TimeUnit.MINUTES))
        .build()
    private val lookupHttp = freshHttp.newBuilder().retryOnConnectionFailure(true).build()
    private val stream = EventSources.createFactory(http.newBuilder().readTimeout(45, TimeUnit.SECONDS).build())

    private fun request(route: String, query: List<Pair<String, String>>, method: String, payload: JsonObject?): Request {
        val url = base.newBuilder().addPathSegments("api/$route").apply {
            query.forEach { (key, value) -> addQueryParameter(key, value) }
        }.build()
        return Request.Builder().url(url).apply {
            auth?.let { header("Authorization", it) }
            val content = payload?.toString()?.toRequestBody("application/json".toMediaType())
            method(method, content)
        }.build()
    }

    private suspend fun call(
        route: String, query: List<Pair<String, String>>, method: String, payload: JsonObject?,
        client: OkHttpClient = http
    ): String = execute(request(route, query, method, payload), client)

    private suspend fun execute(request: Request, client: OkHttpClient): String =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)
                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use {
                            if (!it.isSuccessful) throw HttpFailure(it.code)
                            it.body?.string().orEmpty()
                        }
                    }
                    continuation.resumeWith(result)
                }
            })
        }

    private suspend inline fun <reified T> get(route: String, vararg query: Pair<String, String>): T =
        json.decodeFromString(call(route, query.toList(), "GET", null))
    private suspend fun post(route: String, payload: JsonObject = body()) =
        call(route, emptyList(), "POST", payload)

    suspend fun pair(link: HttpUrl): String {
        if (pairingBase(link) != base) throw ApiFailure(Failure.Address)
        val url = link.newBuilder().encodedPath(link.encodedPath.trimEnd('/')).build()
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        val result = execute(request, http)
        return json.parseToJsonElement(result).jsonObject["token"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() } ?: throw ApiFailure(Failure.Response)
    }

    suspend fun info(): ServerInfo {
        val response = try {
            call("info", emptyList(), "GET", null)
        } catch (e: HttpFailure) {
            if (e.status != 404) throw e
            // The earliest V2 releases and V1 publish version information on different health routes.
            for (route in listOf("api/health", "global/health")) {
                val url = base.newBuilder().addPathSegments(route).build()
                val isOpenCode = probeLegacy(url)
                if (isOpenCode) throw ApiFailure(Failure.Version)
            }
            throw ApiFailure(Failure.Response)
        }
        val info = try {
            val result = json.parseToJsonElement(response) as? JsonObject ?: throw ApiFailure(Failure.Response)
            val version = (result["version"] as? JsonPrimitive)?.contentOrNull
            if (version?.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+.*")) != true) throw ApiFailure(Failure.Response)
            if (!version.startsWith("2.") && ("healthy" in result || "paths" in result)) throw ApiFailure(Failure.Version)
            json.decodeFromJsonElement<ServerInfo>(result)
        } catch (_: kotlinx.serialization.SerializationException) {
            throw ApiFailure(Failure.Response)
        }
        if (!info.version.startsWith("2.")) throw ApiFailure(Failure.Version)
        return info
    }

    private suspend fun probeLegacy(url: HttpUrl): Boolean = suspendCancellableCoroutine { continuation ->
        val call = http.newCall(Request.Builder().url(url).apply {
            auth?.let { header("Authorization", it) }
        }.build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resume(false)
            override fun onResponse(call: Call, response: Response) {
                val matches = response.use {
                    if (!it.isSuccessful) false else runCatching {
                        val value = json.parseToJsonElement(it.body?.string().orEmpty()).jsonObject
                        val version = value["version"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        version.matches(Regex("[12]\\.\\d+\\.\\d+.*")) &&
                            (value["healthy"]?.jsonPrimitive?.booleanOrNull == true || value.containsKey("pid"))
                    }.getOrDefault(false)
                }
                continuation.resume(matches)
            }
        })
    }

    suspend fun projects() = get<List<Project>>("project")
    suspend fun location(directory: String? = null) = if (directory == null) get<ServerLocation>("location")
        else get<ServerLocation>("location", "location[directory]" to directory)
    private suspend fun lookup(route: String, query: List<Pair<String, String>>): String = try {
        call(route, query, "GET", null, client = lookupHttp)
    } catch (e: IOException) {
        if (failure(e) != Failure.Network) throw e
        call(route, query, "GET", null, client = lookupHttp)
    }

    suspend fun folders(root: Path, directory: Path): List<ServerFolder> {
        val query = buildList {
            add("location[directory]" to root.toString())
            if (directory != root) add("path" to directory.toString())
        }
        val payload = lookup("fs/list", query)
        return json.decodeFromString<Envelope<List<FileSystemEntry>>>(payload).data.asSequence()
            .filter { it.type == "directory" }.mapNotNull { entry ->
                val path = root.resolve(entry.path.toPath(), normalize = true)
                if (path == directory || path.parent != directory) null else ServerFolder(path.name, path.toString())
            }.distinctBy(ServerFolder::path).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }).toList()
    }
    suspend fun sessions(): List<Session> = pages<Session>("session").distinctBy(Session::id)
    suspend fun sessions(project: String): List<Session> = pages("session", "project" to project)
    suspend fun create(directory: String): Session =
        json.decodeFromString<Envelope<Session>>(post("session", body("location" to body("directory" to JsonPrimitive(directory))))).data
    suspend fun session(id: String) = get<Envelope<Session>>("session/$id").data
    suspend fun activeSessions() = get<Envelope<Map<String, JsonObject>>>("session/active").data.keys
    suspend fun active(id: String) = id in activeSessions()
    suspend fun messages(id: String): List<Message> = pages("session/$id/message", "order" to "asc")
    suspend fun diffs(id: String, messages: List<Message>): List<FileDiff> {
        val first = messages.firstOrNull { it.type == "user" }?.id ?: return emptyList()
        val last = messages.last { it.type == "user" }.id
        val snapshot = try {
            get<Envelope<List<FileDiff>>>("session/$id/diff", "from" to first, "to" to last, "context" to "3").data
        } catch (e: HttpFailure) {
            // A session that moved directories cannot diff across that boundary.
            if (e.status != 400 && e.status != 409 && e.status != 422) throw e
            get<Envelope<List<FileDiff>>>("session/$id/diff", "context" to "3").data
        }
        return snapshot.ifEmpty { recordedPatches(messages) }
    }

    private fun recordedPatches(messages: List<Message>): List<FileDiff> =
        messages.asSequence().filter { it.type == "assistant" }.flatMap { it.content.asSequence() }
            .filter { it.type == "tool" && it.name == "patch" && it.state?.status == "completed" }
            .flatMap { (it.state?.metadata?.get("files") as? JsonArray).orEmpty().asSequence() }
            .mapNotNull { runCatching { json.decodeFromJsonElement<FileDiff>(it) }.getOrNull() }
            .groupBy(FileDiff::file)
            .map { (_, edits) ->
                edits.last().copy(
                    status = edits.map(FileDiff::status).distinct().singleOrNull() ?: "modified",
                    patch = edits.joinToString("\n") { edit ->
                        val patch = edit.patch.trimEnd('\n')
                        patch.lineSequence().dropWhile { !it.startsWith("@@ ") }.joinToString("\n").ifBlank { patch }
                    },
                    additions = edits.sumOf(FileDiff::additions),
                    deletions = edits.sumOf(FileDiff::deletions),
                    fromToolLog = true
                )
            }
    suspend fun agents(directory: String) = get<Envelope<List<Agent>>>("agent", "location[directory]" to directory)
        .data.filter { !it.hidden && it.mode != "subagent" }
    suspend fun models(directory: String) = get<Envelope<List<Model>>>("model", "location[directory]" to directory)
        .data.filter(Model::enabled)
    suspend fun defaultModel(directory: String) =
        get<Envelope<Model?>>("model/default", "location[directory]" to directory).data
    suspend fun permissions(id: String) = get<Envelope<List<Permission>>>("session/$id/permission").data
    suspend fun forms(id: String) = get<Envelope<List<Form>>>("session/$id/form").data
    suspend fun commands(directory: String) =
        json.decodeFromString<Envelope<List<SlashCommand>>>(
            lookup("command", listOf("location[directory]" to directory))
        ).data
    suspend fun command(id: String, name: String, arguments: String) {
        post("session/$id/command", body("name" to JsonPrimitive(name), "text" to JsonPrimitive(arguments)))
    }

    suspend fun integrations(directory: String) =
        json.decodeFromString<Envelope<List<ProviderIntegration>>>(
            lookup("integration", listOf("location[directory]" to directory))
        ).data

    suspend fun connectProvider(
        directory: String, provider: String, method: ProviderMethod, answer: JsonObject, key: String
    ): ProviderAttempt? {
        val route = providerRoute(provider, method.type)
        val payload = when (method.type) {
            "key" -> body("key" to JsonPrimitive(key), "answer" to answer)
            "oauth", "external" -> body("methodID" to JsonPrimitive(requireNotNull(method.id)), "answer" to answer)
            "command" -> body("methodID" to JsonPrimitive(requireNotNull(method.id)))
            else -> throw ApiFailure(Failure.Response)
        }
        val reply = call(route, listOf("location[directory]" to directory), "POST", payload, client = freshHttp)
        return if (method.type == "oauth" || method.type == "command")
            json.decodeFromString<Envelope<ProviderAttempt>>(reply).data else null
    }

    suspend fun providerAttempt(directory: String, provider: String, type: String, id: String): String =
        get<Envelope<ProviderAttemptStatus>>("${providerRoute(provider, type)}/${identifier(id)}",
            "location[directory]" to directory).data.status

    suspend fun completeProvider(directory: String, provider: String, id: String, code: String) {
        call("${providerRoute(provider, "oauth")}/${identifier(id)}/complete",
            listOf("location[directory]" to directory), "POST", textBody("code", code), client = freshHttp)
    }

    suspend fun cancelProvider(directory: String, provider: String, type: String, id: String) {
        call("${providerRoute(provider, type)}/${identifier(id)}", listOf("location[directory]" to directory),
            "DELETE", null, client = freshHttp)
    }

    private fun providerRoute(provider: String, method: String) =
        "integration/${identifier(provider)}/connect/${identifier(method)}"

    private fun identifier(value: String): String = value.takeIf {
        it.matches(Regex("[A-Za-z0-9_:.@-]+")) && it != "." && it != ".."
    } ?: throw ApiFailure(Failure.Response)

    suspend fun prompt(id: String, message: String) { post("session/$id/prompt", textBody("text", message)) }
    suspend fun interrupt(id: String) { post("session/$id/interrupt") }
    suspend fun selectAgent(id: String, agent: String) { post("session/$id/agent", textBody("agent", agent)) }
    suspend fun selectModel(id: String, model: ModelRef) { post("session/$id/model", body("model" to json.encodeToJsonElement(model))) }
    suspend fun permission(id: String, request: String, decision: String) { post("session/$id/permission/$request/reply", textBody("decision", decision)) }
    suspend fun answer(id: String, form: String, answer: JsonObject) { post("session/$id/form/$form/reply", body("answer" to answer)) }
    suspend fun dismiss(id: String, form: String) { call("session/$id/form/$form", emptyList(), "DELETE", null) }

    suspend fun openTerminal(session: Session, tui: Boolean = false): RemoteTerminal {
        val directory = session.location.directory
        val title = if (tui) "OpenFold TUI ${session.id}" else "OpenFold ${session.id}"
        val query = "location[directory]" to directory
        val running = if (tui) null else json.decodeFromString<Envelope<List<RemoteTerminal>>>(lookup("pty", listOf(query))).data.firstOrNull {
            it.status == "running" && it.title == title &&
                it.cwd.toPath(normalize = true) == directory.toPath(normalize = true)
        }
        val payload = buildJsonObject {
            put("cwd", directory)
            put("title", title)
            if (tui && (directory.matches(Regex("""[A-Za-z]:[\\/].*""")) || directory.startsWith("\\\\"))) {
                // npm installs a .cmd shim. Let the CLI discover the authenticated local service.
                if (!session.id.matches(Regex("ses[A-Za-z0-9_-]+"))) throw ApiFailure(Failure.Response)
                put("command", "cmd.exe")
                put("args", json.encodeToJsonElement(listOf("/d", "/c", "opencode", "--session", session.id)))
                put("env", body("TERM" to JsonPrimitive("xterm-256color"), "NoDefaultCurrentDirectoryInExePath" to JsonPrimitive("1")))
            } else if (tui) {
                // The CLI runs on the host. Never forward the Android profile password or proxy URL.
                val urls = info().urls.mapNotNull { it.toHttpUrlOrNull() }
                val url = urls.firstOrNull { it.host in setOf("127.0.0.1", "localhost", "::1") }
                    ?: urls.firstOrNull()?.let { it.newBuilder().host("127.0.0.1").build() }
                    ?: throw ApiFailure(Failure.Response)
                put("command", "opencode")
                put("args", json.encodeToJsonElement(listOf("--server", url.newBuilder().username("").password("")
                    .query(null).fragment(null).build().toString().trimEnd('/'), "--session", session.id)))
                put("env", textBody("TERM", "xterm-256color"))
            }
        }
        val terminal = running ?: json.decodeFromString<Envelope<RemoteTerminal>>(
            call("pty", listOf(query), "POST", payload, client = freshHttp)
        ).data
        if (!terminal.id.matches(Regex("pty[A-Za-z0-9_-]+"))) throw ApiFailure(Failure.Response)
        return terminal
    }

    fun connectTerminal(id: String, directory: String, listener: WebSocketListener): WebSocket =
        freshHttp.newWebSocket(
            request("pty/$id/connect", listOf("location[directory]" to directory, "cursor" to "0"), "GET", null),
            listener
        )

    suspend fun resizeTerminal(id: String, directory: String, columns: Int, rows: Int) {
        call("pty/$id", listOf("location[directory]" to directory), "PUT",
            body("size" to body("cols" to JsonPrimitive(columns), "rows" to JsonPrimitive(rows))), client = freshHttp)
    }

    suspend fun stopTerminal(id: String, directory: String) {
        try {
            call("pty/$id", listOf("location[directory]" to directory), "DELETE", null, client = freshHttp)
        } catch (e: HttpFailure) {
            if (e.status != 404) throw e
        }
    }

    private suspend inline fun <reified T> pages(route: String, vararg query: Pair<String, String>): List<T> {
        val rows = mutableListOf<T>()
        val seen = mutableSetOf<String>()
        var cursor: String? = null
        do {
            val page = cursor?.let { get<Page<T>>(route, "cursor" to it) } ?: get<Page<T>>(route, *query)
            rows.addAll(page.data)
            cursor = page.cursor.next?.takeIf { page.data.isNotEmpty() && seen.add(it) }
        } while (cursor != null)
        return rows
    }

    fun events() = callbackFlow {
        val source = stream.newEventSource(request("event", emptyList(), "GET", null), object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                val event = runCatching { json.decodeFromString<ServerEvent>(data) }.getOrNull() ?: return
                if (trySend(event).isFailure) close(IOException())
            }
            override fun onClosed(eventSource: EventSource) { close(IOException()) }
            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                // A stream can break after the initial HTTP 200 handshake.
                close(response?.takeUnless { it.isSuccessful }?.let { HttpFailure(it.code) } ?: t ?: IOException())
            }
        })
        awaitClose { source.cancel() }
    }

    companion object {
        fun failure(e: Throwable): Failure = when (e) {
            is ApiFailure -> e.kind
            is HttpFailure -> when (e.status) {
                401, 403 -> Failure.Auth
                502, 504 -> Failure.Gateway
                else -> Failure.Http
            }
            is javax.net.ssl.SSLException -> Failure.Tls
            is kotlinx.serialization.SerializationException -> Failure.Response
            is IOException -> Failure.Network
            else -> Failure.Response
        }
    }
}
