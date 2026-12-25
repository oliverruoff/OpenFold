@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.openfold

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*

@Composable
internal fun ChatPanel(vm: Workspace, state: WorkspaceState, shortcuts: Boolean, sessions: () -> Unit, changes: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val current = state.session
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val online = state.connection == Connection.Online
    val activeTab = if (online) tab else 0
    val offlineHistory = !online && current != null && state.cachedHistory
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val rows = remember(state.messages, state.live) {
        val history = state.messages.filter { it.type !in setOf("idle", "agent-switched", "model-switched", "location-switched") }
        val byId = history.mapTo(hashSetOf(), Message::id)
        history.map { message ->
            val parts = state.live[message.id]
            if (parts == null) message
            else {
                val merged = message.content.withIndex().associate { it.index to it.value } + parts
                message.copy(content = merged.toSortedMap().values.toList())
            }
        } + state.live.filterKeys { it !in byId }.map { (id, parts) ->
            Message(id, "assistant", content = parts.toSortedMap().values.toList())
        }
    }
    val follow by remember { derivedStateOf { !list.canScrollForward } }
    var autoScroll by rememberSaveable { mutableStateOf(true) }
    var initialized by rememberSaveable { mutableStateOf(false) }
    var lastSeen by rememberSaveable { mutableStateOf<String?>(null) }
    val dragging by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(list, dragging) {
        if (dragging) autoScroll = false
        else if (initialized) {
            snapshotFlow { list.isScrollInProgress }.first { !it }
            if (follow) autoScroll = true
        }
    }
    LaunchedEffect(list) {
        snapshotFlow {
            val layout = list.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()
            if (autoScroll && !dragging && last != null && last.index == layout.totalItemsCount - 1) {
                last.offset + last.size + layout.afterContentPadding - layout.viewportEndOffset
            } else 0
        }.collectLatest { distance ->
            if (distance > 0) list.scrollBy(distance.toFloat())
        }
    }
    val trailing = state.forms.lastOrNull()?.id ?: state.permissions.lastOrNull()?.id ?: rows.lastOrNull()?.id
    LaunchedEffect(trailing, state.loading) {
        if (!state.loading && trailing != null && (!initialized || (autoScroll && trailing != lastSeen))) {
            val index = rows.size + state.permissions.size + state.forms.size - 1
            if (index >= 0) list.scrollToItem(index)
            initialized = true
        }
        if (trailing != null) lastSeen = trailing
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (shortcuts) FloatingShortcut(Icons.Default.Menu, R.string.sessions, sessions)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Heading(current?.title ?: stringResource(if (current == null) R.string.app_name else R.string.untitled))
                (current?.location?.directory ?: state.project?.canonical)?.let { directory ->
                    Text(directory, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.onSurfaceVariant)
                }
            }
            if (shortcuts) FloatingShortcut(Icons.AutoMirrored.Filled.List, R.string.changes, changes)
        }
        if (current != null) {
            SecondaryTabRow(selectedTabIndex = activeTab, containerColor = Color.Transparent) {
                Tab(selected = activeTab == 0, onClick = { tab = 0 },
                    text = { Text(stringResource(R.string.tab_chat)) })
                Tab(selected = activeTab == 1, enabled = online, onClick = { tab = 1 }, text = { Text("TUI") })
                Tab(selected = activeTab == 2, enabled = online, onClick = { tab = 2 },
                    text = { Text(stringResource(R.string.tab_terminal)) })
            }
        }
        if (current != null && activeTab != 0) {
            key(state.sessionKey, activeTab, current.location) {
                TerminalPanel(vm, current, Modifier.weight(1f).fillMaxWidth(), tui = activeTab == 1)
            }
            return@Column
        }
        if (offlineHistory) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.offline_history), Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                if (state.error == Failure.Network) GlassButton(vm::retry) { Text(stringResource(R.string.retry)) }
            }
        } else when (state.connection) {
            Connection.Connecting -> StatusLine(stringResource(R.string.connecting))
            Connection.Reconnecting -> StatusLine(stringResource(R.string.reconnecting))
            Connection.Online, Connection.Offline -> Unit
        }
        (state.error ?: state.syncError).takeUnless { offlineHistory && it == Failure.Network }?.let { failure ->
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(failure.label), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, color = colors.error)
                GlassButton(vm::retry) { Text(stringResource(R.string.retry)) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading && rows.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.loading))
                }
                current == null -> EmptyChat(R.string.select_session)
                !online && !state.cachedHistory && rows.isEmpty() -> EmptyChat(R.string.offline_no_history)
                rows.isEmpty() && state.permissions.isEmpty() && state.forms.isEmpty() -> EmptyChat(R.string.empty_chat)
                else -> LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(rows, key = Message::id) { MessageCard(it) }
                    items(state.permissions, key = Permission::id) { PermissionCard(vm, it, !state.working && state.connection == Connection.Online) }
                    items(state.forms, key = Form::id) { FormCard(vm, it, !state.working && state.connection == Connection.Online) }
                    if (current.outcome == "failed" && !state.busy) item { StatusLine(stringResource(R.string.execution_failed)) }
                }
            }
            if (!follow && rows.isNotEmpty()) FilledTonalIconButton(
                onClick = { scope.launch { list.scrollToItem((list.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)); autoScroll = true } },
                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).glass(CircleShape),
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color.Transparent)
            ) { Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.recent)) }
        }
        if (current != null && online) {
            if (state.busy) StatusLine(stringResource(R.string.running))
            Composer(vm, state, current)
        }
    }
}

@Composable
private fun FloatingShortcut(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) {
    IconAction(icon, label, onClick = onClick)
}

@Composable
private fun StatusLine(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 3.dp).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun EmptyChat(message: Int) {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(message), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Composer(vm: Workspace, state: WorkspaceState, session: Session) {
    val draftFlow = remember(state.sessionKey) { vm.draftState(state.sessionKey) }
    val draft by draftFlow.collectAsStateWithLifecycle()
    var editor by remember(state.sessionKey) { mutableStateOf(TextFieldValue(draft, TextRange(draft.length))) }
    LaunchedEffect(draft) {
        if (editor.text != draft) editor = TextFieldValue(draft, TextRange(draft.length))
    }
    val label = stringResource(R.string.prompt)
    val colors = MaterialTheme.colorScheme
    val canWrite = !state.working && state.connection == Connection.Online
    val slash = slashInput(draft)
    var commands by remember(session.location) { mutableStateOf<List<SlashCommand>>(emptyList()) }
    var commandError by remember { mutableStateOf<Int?>(null) }
    var loadingCommands by remember { mutableStateOf(false) }
    var chooseModel by rememberSaveable { mutableStateOf(false) }
    val completeConnect = stringResource(R.string.provider_connect)
    val chooseModels = stringResource(R.string.slash_models)
    val builtIn = listOf(SlashCommand("connect", completeConnect), SlashCommand("models", chooseModels))
    val suggestions = if (slash != null && !slash.hasSeparator) {
        (builtIn + commands).distinctBy(SlashCommand::name).filter { it.name.startsWith(slash.name, ignoreCase = true) }
    } else emptyList()
    var selected by remember(editor.text, suggestions) { mutableIntStateOf(0) }
    var dismissed by remember(editor.text) { mutableStateOf(false) }
    val browsingCommands = slash != null
    LaunchedEffect(session.location, browsingCommands) {
        if (!browsingCommands) return@LaunchedEffect
        loadingCommands = true
        try { commands = vm.serverApi().commands(session.location.directory) }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { /* Local commands remain usable while the server catalog is unavailable. */ }
        finally { loadingCommands = false }
    }

    fun submit() {
        if (!canWrite) return
        val parsed = slash
        val matched = commands.firstOrNull { it.name.equals(parsed?.name, ignoreCase = true) }
        when {
            parsed == null -> vm.send(draft)
            parsed.name.equals("connect", ignoreCase = true) -> {
                vm.openProviderConnect(session.location.directory, parsed.arguments)
                vm.draft(state.sessionKey, "")
            }
            parsed.name.equals("models", ignoreCase = true) -> {
                chooseModel = true
                vm.draft(state.sessionKey, "")
            }
            matched != null -> vm.send(draft, parsed.copy(name = matched.name))
            parsed.name.isNotEmpty() && !loadingCommands -> commandError = R.string.slash_unknown
        }
    }

    val modelRef = session.model ?: state.defaultModel?.ref
    val activeModel = state.models.firstOrNull { it.id == modelRef?.id && it.providerID == modelRef?.providerID }
        ?: state.defaultModel?.takeIf { it.id == modelRef?.id && it.providerID == modelRef?.providerID }
    val providers = state.models.map(Model::providerID).distinct()
    var providerFilter by rememberSaveable(state.sessionKey, modelRef?.providerID) { mutableStateOf<String?>(null) }
    val provider = providerFilter ?: modelRef?.providerID
    val models = state.models.filter { provider == null || it.providerID == provider }
    val thinking = stringResource(R.string.thinking)
    val standard = stringResource(R.string.thinking_default)
    val variants = activeModel?.variants.orEmpty().map(ModelVariant::id).filter { it != "default" }.distinct()
    val variant = modelRef?.variant?.takeUnless { it == "default" }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(0.9f, fill = false)) {
                Picker(provider ?: stringResource(R.string.provider), providers, { it },
                    canWrite && providers.isNotEmpty(), compact = true) { providerFilter = it }
            }
            Box(Modifier.weight(1.35f, fill = false)) {
                val modelLabel = if (provider == modelRef?.providerID) activeModel?.name ?: modelRef?.id else null
                Picker(modelLabel ?: stringResource(R.string.model), models, Model::name, canWrite && models.isNotEmpty(), compact = true) {
                    if (it.ref.id == modelRef?.id && it.ref.providerID == modelRef?.providerID) providerFilter = null
                    else vm.model(it.ref)
                }
            }
            Box(Modifier.weight(0.8f, fill = false)) {
                Picker(state.agents.firstOrNull { it.id == session.agent }?.name ?: session.agent ?: stringResource(R.string.agent),
                    state.agents, Agent::name, canWrite && state.agents.isNotEmpty(), compact = true, onClick = vm::agent)
            }
            Box(Modifier.weight(1f, fill = false)) {
                fun describe(value: String) = if (value == "default") standard else value
                Picker(
                    if (variant == null) thinking else "$thinking · $variant",
                    listOf("default") + variants, ::describe, canWrite && modelRef != null && variants.isNotEmpty(), compact = true
                ) { choice -> modelRef?.let { vm.model(it.copy(variant = choice)) } }
            }
        }
        fun choose(command: SlashCommand) {
            commandError = null
            when (command.name) {
                "connect" -> { vm.openProviderConnect(session.location.directory); vm.draft(state.sessionKey, "") }
                "models" -> { chooseModel = true; vm.draft(state.sessionKey, "") }
                else -> {
                    val completion = "/${command.name} "
                    editor = TextFieldValue(completion, TextRange(completion.length))
                    vm.draft(state.sessionKey, completion)
                }
            }
        }
        if (!dismissed) SlashSuggestions(suggestions, selected, ::choose)
        commandError?.let {
            Text(stringResource(it), color = colors.error, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedTextField(
            value = editor,
            onValueChange = { value ->
                editor = value
                commandError = null
                vm.draft(state.sessionKey, value.text)
            },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label }.onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.isShiftPressed || editor.composition != null) return@onPreviewKeyEvent false
                val menu = suggestions.isNotEmpty() && !dismissed
                when {
                    menu && event.key == Key.DirectionDown -> selected = (selected + 1) % suggestions.size
                    menu && event.key == Key.DirectionUp -> selected = (selected + suggestions.lastIndex) % suggestions.size
                    menu && event.key == Key.Escape -> dismissed = true
                    menu && (event.key == Key.Tab || (event.key == Key.Enter && !suggestions[selected].name.equals(slash?.name, true))) -> choose(suggestions[selected])
                    event.key == Key.Enter && draft == editor.text -> submit()
                    else -> return@onPreviewKeyEvent false
                }
                true
            },
            shape = RoundedCornerShape(16.dp),
            maxLines = 4,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = Mono),
            placeholder = { Text(label) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.busy) IconAction(Icons.Default.Close, R.string.stop, canWrite, vm::stop)
                    IconButton(onClick = ::submit, enabled = canWrite && draft.isNotBlank() && slash?.name != "") {
                        Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.send))
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent
            )
        )
    }
    if (chooseModel) {
        ModelCommandDialog(state.models, close = { chooseModel = false }) { vm.model(it.ref) }
    }
}

private val prettyJson = Json { prettyPrint = true }

@Composable
private fun MessageCard(message: Message) {
    val user = message.type == "user"
    val colors = MaterialTheme.colorScheme
    val label = when (message.type) {
        "user" -> "❯ " + stringResource(R.string.you)
        "assistant" -> listOfNotNull(message.agent ?: stringResource(R.string.assistant), message.model?.id).joinToString(" · ")
        "shell" -> "$ Shell"
        else -> message.name ?: message.type
    }
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontFamily = Mono,
            color = if (user) colors.primary else colors.onSurfaceVariant, modifier = Modifier.padding(vertical = 3.dp))
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = if (user) colors.surfaceContainerHigh else Color.Transparent,
            contentColor = colors.onSurface
        ) {
            SelectionContainer {
                Column(Modifier.fillMaxWidth().padding(if (user) 10.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (message.description ?: message.text ?: message.summary)?.takeIf(String::isNotBlank)?.let {
                        if (user) Text(it, fontFamily = Mono, style = MaterialTheme.typography.bodyMedium) else Markdown(it)
                    }
                    message.files.forEach { file -> Text("• " + (file.name ?: file.mime ?: "file"), fontFamily = Mono) }
                    message.command?.let { Code(it) }
                    (message.output?.get("output") as? JsonPrimitive)?.contentOrNull?.let { Code(it) }
                    for (part in message.content) when (part.type) {
                        "text" -> part.text?.takeIf(String::isNotBlank)?.let { Markdown(it) }
                        "reasoning" -> part.text?.takeIf(String::isNotBlank)?.let { reasoning ->
                            Disclosure(stringResource(R.string.reasoning)) { Markdown(reasoning) }
                        }
                        "tool" -> ToolCard(part)
                    }
                    message.error?.let { error ->
                        val detail = (error["message"] as? JsonPrimitive)?.contentOrNull ?: error.toString()
                        Text(detail, color = colors.error)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Disclosure(title: String, content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        GlassButton({ expanded = !expanded }, contentPadding = PaddingValues(horizontal = 3.dp)) {
            Text(title, Modifier.weight(1f, fill = false))
            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null)
        }
        if (expanded) content()
    }
}

@Composable
private fun ToolCard(part: MessagePart) {
    val state = part.state
    val name = part.name ?: stringResource(R.string.tool)
    val status = when (state?.status) {
        "completed" -> R.string.tool_completed
        "error" -> R.string.tool_error
        else -> R.string.tool_running
    }
    Disclosure(stringResource(R.string.choice, name, stringResource(status))) {
        state?.input?.let {
            Text(stringResource(R.string.input), style = MaterialTheme.typography.labelMedium)
            val streamingInput = (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)
            if (streamingInput != null) Code(streamingInput.content)
            else Code(prettyJson.encodeToString(it), "json")
        }
        state?.content?.forEach { content ->
            val text = (content["text"] as? JsonPrimitive)?.contentOrNull
            Text(stringResource(R.string.result), style = MaterialTheme.typography.labelMedium)
            if (text == null) Code(content.toString(), "json") else Markdown(text)
        }
        state?.error?.let { Text((it["message"] as? JsonPrimitive)?.contentOrNull ?: it.toString(), color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun PermissionCard(vm: Workspace, permission: Permission, enabled: Boolean) {
    GlassSurface(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Heading(stringResource(R.string.permission))
            Text(permission.action, fontFamily = Mono)
            permission.message?.let { Text(it) }
            permission.resources.forEach { Text(it, fontFamily = Mono) }
            GlassButton({ vm.permission(permission, "once") }, enabled = enabled) { Text(stringResource(R.string.allow_once)) }
            GlassButton({ vm.permission(permission, "always") }, enabled = enabled) { Text(stringResource(R.string.allow_always)) }
            GlassButton({ vm.permission(permission, "reject") }, enabled = enabled) { Text(stringResource(R.string.deny)) }
        }
    }
}
