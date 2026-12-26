package dev.openfold

import okio.Path

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*
import java.util.UUID
import java.io.File
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal fun sessionGroups(sessions: List<Session>, query: String) = sessions.filter {
    it.location.directory.contains(query.trim(), true) || it.title.orEmpty().contains(query.trim(), true)
}.groupBy { it.location.directory }

internal data class ServerHealth(val reachable: Boolean?, val cacheBytes: Long)

internal enum class Connection { Connecting, Online, Reconnecting, Offline }

internal data class WorkspaceState(
    val profiles: List<Profile> = emptyList(),
    val profile: Profile? = null,
    val projects: List<Project> = emptyList(),
    val project: Project? = null,
    val sessions: List<Session> = emptyList(),
    val session: Session? = null,
    val messages: List<Message> = emptyList(),
    val live: Map<String, Map<Int, MessagePart>> = emptyMap(),
    val diffs: List<FileDiff> = emptyList(),
    val agents: List<Agent> = emptyList(),
    val models: List<Model> = emptyList(),
    val defaultModel: Model? = null,
    val permissions: List<Permission> = emptyList(),
    val forms: List<Form> = emptyList(),
    val activeSessions: Set<String> = emptySet(),
    val busy: Boolean = false,
    val working: Boolean = false,
    val loading: Boolean = false,
    val connection: Connection = Connection.Connecting,
    val error: Failure? = null,
    val diffError: Failure? = null,
    val syncError: Failure? = null,
    val cachedHistory: Boolean = false,
    val theme: String = "system",
    val accent: Boolean = false,
    val animateAscii: Boolean = true,
    val defaultDirectory: String? = null
) {
    val sessionKey get() = "${profile?.id}/${profile?.address}/${session?.id}"
}

internal class Workspace(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val store = ProfileStore(app)
    private val cache = OfflineCache(File(app.noBackupFilesDir, "offline"))
    private var cacheTicket: OfflineCache.Ticket? = null
    private var prefetchJob: Job? = null
    private val mutable = MutableStateFlow(WorkspaceState(profiles = store.profiles(), theme = store.theme, accent = store.accent,
        animateAscii = store.animateAscii))
    val state = mutable.asStateFlow()
    var providerConnect by mutableStateOf<ProviderConnectState?>(null)
        private set
    private var client: OpenCode? = null
    private var connectionJob: Job? = null
    private var catalogJob: Job? = null
    private var catalogRequests: Channel<Unit>? = null
    private var sessionJob: Job? = null
    private var actionJob: Job? = null
    private var refresh: Channel<Unit>? = null
    private var profileEpoch = 0L
    private var selectionEpoch = 0L
    private var statusEpoch = 0L
    private val seen = LinkedHashSet<String>()

    init {
        mutable.value.profiles.firstOrNull { it.id == store.active }?.let(::activate)
        restoreProviderConnect()
    }

    fun draft(key: String) = saved.get<String>("draft/$key").orEmpty()
    fun draftState(key: String) = saved.getStateFlow("draft/$key", "")
    fun draft(key: String, text: String) { saved["draft/$key"] = text }
    fun file(key: String) = saved.get<String>("file/$key")
    fun file(key: String, path: String) { saved["file/$key"] = path }
    fun password(profile: Profile) = runCatching { store.password(profile) }.getOrDefault("")

    suspend fun test(raw: String, password: String): ServerInfo = OpenCode(address(raw), password).info()

    fun saveProfile(old: Profile?, name: String, raw: String, password: String): Failure? {
        val canonical = try { address(raw).toString() } catch (e: ApiFailure) { return e.kind }
        val profile = Profile(old?.id ?: UUID.randomUUID().toString(), name.trim(), canonical)
        val current = mutable.value.profiles
        val updated = if (old == null) current + profile else current.map { if (it.id == old.id) profile else it }
        val reset = old != null && canonical != old.address
        return try {
            store.save(updated, profile, password, reset)
            if (reset && old != null) clearCache(old)
            mutable.update { it.copy(profiles = updated) }
            activate(profile)
            null
        } catch (_: Exception) {
            Failure.Storage
        }
    }

    fun remove(profile: Profile) {
        val current = mutable.value
        val updated = current.profiles.filterNot { it.id == profile.id }
        val active = if (current.profile?.id == profile.id) updated.firstOrNull() else current.profile
        try {
            store.remove(updated, profile.id, active?.id)
            clearCache(profile)
            mutable.update { it.copy(profiles = updated) }
            if (current.profile != active) activate(active)
        } catch (_: Exception) { mutable.update { it.copy(error = Failure.Storage) } }
    }

    suspend fun serverHealth(profiles: List<Profile>): Map<String, ServerHealth> = coroutineScope {
        val limit = Semaphore(4)
        profiles.map { profile ->
            async {
                val reachable = limit.withPermit {
                    if (mutable.value.profile == profile) null else withTimeoutOrNull(4_000) {
                        try {
                            val password = withContext(Dispatchers.IO) { store.password(profile) }
                            OpenCode(address(profile.address), password).info()
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                    } ?: false
                }
                profile.id to ServerHealth(reachable, cache.bytes(profile))
            }
        }.awaitAll().toMap()
    }

    fun clearCache(profile: Profile, finished: (Boolean) -> Unit = {}) {
        val invalidated = cache.invalidate(profile)
        val active = mutable.value.profile == profile
        if (active) {
            prefetchJob?.cancel()
            cacheTicket = null
        }
        viewModelScope.launch {
            val cleared = cacheWrite { cache.clear(invalidated) } ?: false
            if (cleared && active && mutable.value.profile == profile && cacheTicket == null) {
                if (mutable.value.connection != Connection.Online) {
                    resetSelection()
                    mutable.update { it.withSession(null).copy(projects = emptyList(), project = null, sessions = emptyList(), loading = false) }
                } else mutable.update { it.copy(cachedHistory = false) }
            }
            finished(cleared)
        }
    }

    private suspend fun <T> cacheWrite(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    fun theme(value: String) { store.theme = value; mutable.update { it.copy(theme = value) } }
    fun accent(value: Boolean) { store.accent = value; mutable.update { it.copy(accent = value) } }

    fun animateAscii(value: Boolean) {
        store.animateAscii = value
        mutable.update { it.copy(animateAscii = value) }
    }

    fun defaultDirectory(path: String?) {
        val profile = mutable.value.profile ?: return
        store.select(profile.id, "default-folder", path)
        mutable.update { it.copy(defaultDirectory = path) }
    }

    fun activate(profile: Profile?) {
        connectionJob?.cancel()
        catalogJob?.cancel()
        prefetchJob?.cancel()
        prefetchJob = null
        cacheTicket = profile?.let(cache::ticket)
        catalogRequests?.close()
        catalogRequests = null
        resetSelection()
        profileEpoch++
        seen.clear()
        client = null
        store.active = profile?.id
        mutable.update { WorkspaceState(profiles = it.profiles, profile = profile, theme = it.theme, accent = it.accent,
            animateAscii = it.animateAscii,
            defaultDirectory = profile?.let { active -> store.selection(active.id, "default-folder") },
            loading = profile != null) }
        if (profile == null) return
        val epoch = profileEpoch
        val ticket = cacheTicket
        if (ticket != null) viewModelScope.launch {
            val savedCatalog = cache.catalog(ticket)
            if (epoch != profileEpoch || mutable.value.projects.isNotEmpty() || savedCatalog.projects.isEmpty()) return@launch
            applyCatalog(profile, savedCatalog.projects, savedCatalog.sessions.values.flatten().distinctBy(Session::id))
        }
        val api = try { OpenCode(address(profile.address), store.password(profile)) } catch (_: Exception) {
            mutable.update { it.copy(error = Failure.Storage, loading = false) }
            return
        }
        client = api
        val catalog = Channel<Unit>(Channel.CONFLATED)
        catalogRequests = catalog
        catalogJob = viewModelScope.launch {
            for (request in catalog) {
                try {
                    reloadProjects(api, profile, epoch)
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    if (epoch == profileEpoch) mutable.update { it.copy(error = OpenCode.failure(e), loading = false) }
                }
            }
        }
        connect(api, catalog, epoch)
    }

    fun resumeConnection() {
        val api = client ?: return
        val catalog = catalogRequests ?: return
        if (mutable.value.connection == Connection.Offline) return
        // Android may leave a stale socket looking online after sleep.
        connectionJob?.cancel()
        connect(api, catalog, profileEpoch)
    }

    private fun connect(api: OpenCode, catalog: Channel<Unit>, epoch: Long) {
        connectionJob = viewModelScope.launch {
            var backoff = 1_000L
            var verified = false
            while (isActive) {
                try {
                    if (!verified) {
                        api.info()
                        verified = true
                    }
                    api.events().collect { event ->
                        if (epoch != profileEpoch) return@collect
                        if (event.type != "server.connected" && !seen.add(event.id)) return@collect
                        if (seen.size > 4096) seen.remove(seen.first())
                        if (event.type == "server.connected") {
                            backoff = 1_000
                            mutable.update { it.copy(connection = Connection.Online, error = if (it.error == Failure.Network) null else it.error) }
                            mutable.update { it.copy(live = emptyMap()) }
                            catalog.trySend(Unit)
                            refresh?.trySend(Unit)
                        } else onEvent(event)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (epoch != profileEpoch) break
                    val failure = OpenCode.failure(e)
                    val terminal = failure in setOf(Failure.Address, Failure.Auth, Failure.Tls, Failure.Version, Failure.Response)
                    mutable.update {
                        it.copy(connection = if (terminal) Connection.Offline else Connection.Reconnecting,
                            loading = false, error = when {
                                terminal -> failure
                                backoff >= 4_000 -> it.error ?: Failure.Network
                                else -> it.error
                            })
                    }
                    if (terminal) break
                }
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(15_000)
            }
        }
    }

    private suspend fun reloadProjects(api: OpenCode, profile: Profile, epoch: Long) {
        val selectedBeforeLoad = mutable.value.session?.id
        val sessions = api.sessions()
        val active = cacheWrite { api.activeSessions() }
        val location = cacheWrite { api.location() }
        val projects = buildList {
            addAll(cacheWrite { api.projects() }.orEmpty())
            location?.project?.let { add(Project(it.id, it.canonical)) }
            sessions.forEach { add(Project(it.projectID ?: it.location.directory, it.location.directory)) }
        }.distinctBy(Project::id)
        if (epoch != profileEpoch) return
        val selectedNow = mutable.value.session?.id
        if (selectedNow != null && selectedBeforeLoad != selectedNow && sessions.none { it.id == selectedNow }) {
            catalogRequests?.trySend(Unit)
            return
        }
        if (active != null) mutable.update { it.copy(activeSessions = active) }
        applyCatalog(profile, projects, sessions, location?.project?.id)
        val ticket = cacheTicket ?: return
        cacheWrite { cache.saveCatalog(ticket, projects, sessions) }
        if (epoch != profileEpoch || ticket != cacheTicket || prefetchJob?.isActive == true) return
        prefetchJob = viewModelScope.launch {
            for (session in sessions) {
                if (epoch != profileEpoch || mutable.value.connection != Connection.Online) return@launch
                if (session.id == mutable.value.session?.id || cache.hasSession(ticket, session.id)) continue
                val messages = cacheWrite { api.messages(session.id).distinctBy(Message::id) } ?: continue
                val diffs = cacheWrite { api.diffs(session.id, messages) }.orEmpty()
                cacheWrite { cache.history(ticket, session.id, OfflineSession(messages, diffs), replace = false) }
                delay(120)
            }
        }
    }

    private fun applyCatalog(profile: Profile, projects: List<Project>, sessions: List<Session>, defaultID: String? = null) {
        val current = mutable.value
        val preferred = current.session?.id ?: store.selection(profile.id, "session")
        val selected = sessions.find { it.id == preferred } ?: sessions.firstOrNull { it.time?.archived == null && it.parentID == null }
            ?: sessions.firstOrNull()
        val projectID = selected?.projectID ?: current.project?.id ?: store.selection(profile.id, "project")
        val project = projects.find { it.id == projectID } ?: projects.find { it.id == defaultID } ?: projects.firstOrNull()
        mutable.update { it.copy(projects = projects, project = project, sessions = sessions, loading = false) }
        if (selected?.id == current.session?.id) {
            if (selected?.location != current.session?.location || selected?.title != current.session?.title) refresh?.trySend(Unit)
            return
        }
        if (current.working && current.session == null) return
        if (selected != null) selectSession(selected) else {
            resetSelection()
            mutable.update { it.withSession(null) }
        }
    }

    private fun resetSelection() {
        sessionJob?.cancel()
        actionJob?.cancel()
        refresh?.close()
        refresh = null
        selectionEpoch++
    }

    private fun WorkspaceState.withSession(value: Session?) = copy(
        session = value, messages = emptyList(), live = emptyMap(), diffs = emptyList(),
        permissions = emptyList(), forms = emptyList(), agents = emptyList(), models = emptyList(), defaultModel = null,
        busy = false, working = false, error = null, diffError = null, syncError = null, cachedHistory = false, loading = value != null
    )

    fun selectSession(session: Session) {
        val api = client
        val ticket = cacheTicket
        val profile = mutable.value.profile ?: return
        sessionJob?.cancel()
        actionJob?.cancel()
        refresh?.close()
        val epoch = ++selectionEpoch
        store.select(profile.id, "session", session.id)
        val project = mutable.value.projects.find { it.id == session.projectID || it.canonical == session.location.directory }
        store.select(profile.id, "project", project?.id)
        mutable.update { it.withSession(session).copy(project = project ?: it.project) }
        val requests = Channel<Unit>(Channel.CONFLATED)
        refresh = requests
        if (mutable.value.connection == Connection.Online) requests.trySend(Unit)
        sessionJob = viewModelScope.launch {
            val offline = ticket?.let { cache.session(it, session.id) }
            if (epoch != selectionEpoch) return@launch
            if (offline != null) {
                mutable.update { it.copy(messages = offline.messages, diffs = offline.diffs, cachedHistory = true, loading = false) }
            } else if (mutable.value.connection != Connection.Online) {
                mutable.update { it.copy(loading = false) }
            }
            for (request in requests) {
                if (api == null || mutable.value.connection != Connection.Online) continue
                try {
                    synchronize(api, session.id, epoch)
                    if (epoch == selectionEpoch) mutable.update { it.copy(syncError = null) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (epoch == selectionEpoch) mutable.update { it.copy(syncError = OpenCode.failure(e), loading = false) }
                }
                delay(120)
            }
        }
    }

    private suspend fun synchronize(api: OpenCode, id: String, epoch: Long) = coroutineScope {
        val status = statusEpoch
        val ticket = cacheTicket
        val detail = async { api.session(id) }
        val history = async { api.messages(id).distinctBy(Message::id) }
        val active = async { api.active(id) }
        val permissions = async { api.permissions(id) }
        val forms = async { api.forms(id) }
        val session = detail.await()
        val messages = history.await()
        val busy = active.await()
        val pending = permissions.await()
        val questions = forms.await()
        if (epoch != selectionEpoch) return@coroutineScope
        val initial = mutable.value.loading
        val locationChanged = session.location != mutable.value.session?.location
        val prior = mutable.value
        val completed = messages.filter { it.type == "assistant" && it.completed }.mapTo(mutableSetOf(), Message::id)
        mutable.update {
            it.copy(session = session, messages = messages, live = it.live - completed,
                busy = if (status == statusEpoch) busy else it.busy,
                permissions = pending, forms = questions, loading = false)
        }
        launch {
            val previousDiffs = mutable.value.diffs
            if (messages != prior.messages || !prior.cachedHistory) ticket?.let {
                val stored = cacheWrite { cache.history(it, id, OfflineSession(messages, previousDiffs)); true }
                if (stored == true && cacheTicket == it && epoch == selectionEpoch) {
                    mutable.update { state -> state.copy(cachedHistory = true) }
                }
            }
            try {
                val diffs = api.diffs(id, messages)
                if (epoch == selectionEpoch) mutable.update { it.copy(diffs = diffs, diffError = null) }
                if (diffs != previousDiffs) ticket?.let { cacheWrite { cache.history(it, id, OfflineSession(messages, diffs)) } }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (epoch == selectionEpoch) mutable.update { it.copy(diffError = OpenCode.failure(e)) }
            }
        }
        if (initial || locationChanged || mutable.value.agents.isEmpty() || mutable.value.models.isEmpty()) {
            val agents = async { api.agents(session.location.directory) }
            val models = async { api.models(session.location.directory) }
            val defaultModel = async { api.defaultModel(session.location.directory) }
            val choices = agents.await() to models.await()
            val fallback = defaultModel.await()
            if (epoch == selectionEpoch) mutable.update { it.copy(agents = choices.first, models = choices.second, defaultModel = fallback) }
        }
    }

    private fun onEvent(event: ServerEvent) {
        val state = mutable.value
        val id = event.field("sessionID")
            ?: ((event.data["form"] as? JsonObject)?.get("sessionID") as? JsonPrimitive)?.contentOrNull
        val type = event.type
        if (type in setOf("session.created", "session.renamed", "session.archived", "session.unarchived", "session.forked", "session.execution.started", "session.deleted", "session.moved", "project.updated")) {
            catalogRequests?.trySend(Unit)
        }
        if (id != null) when (type) {
            "session.execution.started" -> mutable.update { it.copy(activeSessions = it.activeSessions + id) }
            "session.execution.succeeded", "session.execution.failed", "session.execution.interrupted", "session.idle", "session.deleted" ->
                mutable.update { it.copy(activeSessions = it.activeSessions - id) }
        }
        if (type.startsWith("form.") && id == null) refresh?.trySend(Unit)
        if (id == null || id != state.session?.id) {
            if (type == "filesystem.changed" && event.location == state.session?.location) refresh?.trySend(Unit)
            return
        }
        when (type) {
            "session.execution.started", "session.status" -> {
                if (type == "session.execution.started") {
                    statusEpoch++
                    mutable.update { it.copy(busy = true) }
                }
                refresh?.trySend(Unit)
            }
            "session.execution.succeeded", "session.execution.failed", "session.execution.interrupted", "session.idle" -> {
                statusEpoch++
                mutable.update { it.copy(busy = false) }
                refresh?.trySend(Unit)
            }
            "session.text.started", "session.text.delta", "session.text.ended",
            "session.reasoning.started", "session.reasoning.delta", "session.reasoning.ended" -> {
                mutable.update { it.withStreamPart(event) }
                if (type.endsWith(".ended")) refresh?.trySend(Unit)
            }
            else -> if (
                type !in setOf("session.tool.input.delta", "session.compaction.delta") &&
                (type.startsWith("session.") || type.startsWith("permission.") || type.startsWith("form."))
            ) refresh?.trySend(Unit)
        }
    }

    fun openProviderConnect(directory: String, filter: String = "", fromSettings: Boolean = false) {
        val profile = mutable.value.profile ?: return
        val api = client ?: return
        providerConnect = ProviderConnectState(api, profile, directory, filter, fromSettings, viewModelScope)
        saveProviderAttempt()
    }

    private fun restoreProviderConnect() {
        val encoded = saved.get<String>("provider-attempt") ?: return
        val pending = runCatching { json.decodeFromString<PendingProviderLogin>(encoded) }.getOrNull() ?: return
        val profile = mutable.value.profile ?: return
        val api = client ?: return
        if (pending.profile.id != profile.id || pending.profile.address != profile.address) return
        providerConnect = ProviderConnectState(api, profile, pending.directory, "", pending.fromSettings, viewModelScope).apply {
            provider = ProviderIntegration(pending.providerId, pending.providerName, emptyList())
            method = ProviderMethod(pending.methodType)
            attempt = ProviderAttempt(pending.attemptId, mode = pending.mode)
            completed = pending.completed
        }
    }

    fun saveProviderAttempt() {
        saved["provider-attempt"] = providerConnect?.resume()?.let { json.encodeToString(it) }
    }

    fun finishProviderConnect(flow: ProviderConnectState) {
        if (providerConnect !== flow || flow.completed) return
        flow.completed = true
        flow.error = null
        flow.secret = ""
        flow.code = ""
        flow.answers = emptyMap()
        saveProviderAttempt()
        if (mutable.value.profile?.id == flow.profile.id) refreshModels()
    }

    fun closeProviderConnect() {
        providerConnect = null
        saveProviderAttempt()
    }

    fun serverApi(): OpenCode = client ?: throw ApiFailure(Failure.Network)

    fun refreshModels() {
        mutable.update { it.copy(agents = emptyList(), models = emptyList(), defaultModel = null) }
        refresh?.trySend(Unit)
    }

    suspend fun folders(root: Path, directory: Path): List<ServerFolder> {
        val api = client ?: throw ApiFailure(Failure.Network)
        return api.folders(root, directory)
    }

    fun createSession(directory: String, onCreated: () -> Unit, onFailure: (Failure) -> Unit) {
        val current = mutable.value
        val profile = current.profile ?: return
        val project = current.project ?: return
        val api = client ?: return
        val epoch = selectionEpoch
        if (current.working) return
        mutable.update { it.copy(working = true, error = null) }
        actionJob = viewModelScope.launch {
            try {
                val target = if (directory == project.canonical) project else {
                    val location = api.location(directory)
                    current.projects.firstOrNull { it.id == location.project.id }
                        ?: Project(location.project.id, location.project.canonical)
                }
                val session = api.create(directory)
                if (epoch != selectionEpoch) return@launch
                store.select(profile.id, "project", target.id)
                mutable.update {
                    val sessions = it.sessions
                    it.copy(
                        project = target,
                        projects = (it.projects + target).distinctBy(Project::id),
                        sessions = (listOf(session) + sessions).distinctBy(Session::id)
                    )
                }
                selectSession(session)
                catalogRequests?.trySend(Unit)
                onCreated()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (epoch == selectionEpoch) {
                    mutable.update { it.copy(working = false) }
                    onFailure(OpenCode.failure(e))
                }
            }
        }
    }

    private fun action(prompt: Boolean = false, block: suspend (OpenCode, String) -> Unit) {
        val api = client ?: return
        val session = mutable.value.session ?: return
        if (mutable.value.working || mutable.value.connection != Connection.Online) return
        val epoch = selectionEpoch
        mutable.update { it.copy(working = true, error = null) }
        actionJob = viewModelScope.launch {
            guarded(epoch, prompt) { block(api, session.id) }
            if (epoch == selectionEpoch) {
                mutable.update { it.copy(working = false) }
                refresh?.trySend(Unit)
            }
        }
    }

    fun send(message: String, command: SlashInput? = null) {
        val key = mutable.value.sessionKey
        if (message.isBlank()) return
        action(prompt = true) { api, id ->
            if (command == null) api.prompt(id, message)
            else api.command(id, command.name, command.arguments)
            if (draft(key) == message) draft(key, "")
        }
    }
    fun stop() = action { api, id -> api.interrupt(id) }
    fun agent(agent: Agent) = action { api, id -> api.selectAgent(id, agent.id) }
    fun model(model: ModelRef) = action { api, id -> api.selectModel(id, model) }
    fun permission(permission: Permission, decision: String) = action { api, id -> api.permission(id, permission.id, decision) }
    fun answer(form: Form, answer: JsonObject) = action { api, id -> api.answer(id, form.id, answer) }
    fun dismiss(form: Form) = action { api, id -> api.dismiss(id, form.id) }

    fun retry() {
        val current = mutable.value
        mutable.update { it.copy(error = null, diffError = null, syncError = null) }
        if (current.connection == Connection.Online && current.session != null) {
            catalogRequests?.trySend(Unit)
            refresh?.trySend(Unit)
        }
        else activate(current.profile)
    }

    private suspend fun guarded(epoch: Long, prompt: Boolean = false, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            val failure = OpenCode.failure(e)
            val shown = if (prompt && (e !is HttpFailure || e.status >= 500)) Failure.Uncertain else failure
            if (epoch == selectionEpoch) mutable.update { it.copy(error = shown, loading = false) }
        }
    }
}

internal fun WorkspaceState.withStreamPart(event: ServerEvent): WorkspaceState {
    if (session == null || event.field("sessionID") != session.id) return this
    val mid = event.field("assistantMessageID") ?: return this
    val ordinal = event.field("ordinal")?.toIntOrNull() ?: return this
    val type = if (event.type.startsWith("session.reasoning.")) "reasoning" else "text"
    val message = messages.lastOrNull { it.id == mid }
    if (message?.completed == true) return this
    val parts = live[mid].orEmpty()
    val prior = parts[ordinal]?.text ?: message?.content?.getOrNull(ordinal)?.takeIf { it.type == type }?.text.orEmpty()
    if (event.type.endsWith(".started") && prior.isNotEmpty()) return this
    val value = event.field("text") ?: (prior + event.field("delta").orEmpty())
    return copy(live = live + (mid to (parts + (ordinal to MessagePart(type, value)))))
}
