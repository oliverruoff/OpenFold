package dev.openfold

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.Serializable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@Serializable
internal data class PendingProviderLogin(
    val profile: Profile,
    val directory: String,
    val providerId: String,
    val providerName: String,
    val methodType: String,
    val attemptId: String,
    val mode: String?,
    val fromSettings: Boolean,
    val completed: Boolean
)

internal class ProviderConnectState(
    val api: OpenCode,
    val profile: Profile,
    val directory: String,
    initialFilter: String,
    val fromSettings: Boolean,
    val scope: CoroutineScope
) {
    var providers by mutableStateOf<List<ProviderIntegration>?>(null)
    var provider by mutableStateOf<ProviderIntegration?>(null)
    var method by mutableStateOf<ProviderMethod?>(null)
    var attempt by mutableStateOf<ProviderAttempt?>(null)
    var query by mutableStateOf(initialFilter)
    var answers by mutableStateOf<Map<String, JsonElement>>(emptyMap())
    var secret by mutableStateOf("")
    var code by mutableStateOf("")
    var error by mutableStateOf<Int?>(null)
    var busy by mutableStateOf(false)
    var completed by mutableStateOf(false)
    var reload by mutableIntStateOf(0)

    fun resume(): PendingProviderLogin? {
        val selected = provider ?: return null
        val auth = method ?: return null
        val active = attempt ?: return null
        // Keep only the attempt reference. Keys, pasted codes and sign-in URLs stay in memory.
        return PendingProviderLogin(profile, directory, selected.id, selected.name, auth.type,
            active.attemptID, active.mode, fromSettings, completed)
    }
}

@Composable
internal fun ProviderConnectDialog(
    flow: ProviderConnectState,
    close: () -> Unit,
    saveAttempt: () -> Unit,
    connected: () -> Unit
) = with(flow) {
    val uriHandler = LocalUriHandler.current

    fun perform(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = OpenCode.failure(e).label }
            finally { busy = false }
        }
    }

    LaunchedEffect(flow, reload) {
        if (providers != null || attempt != null || completed) return@LaunchedEffect
        error = null
        try {
            providers = api.integrations(directory).filter { integration ->
                integration.methods.any { it.type in providerMethodTypes }
            }.sortedWith(compareByDescending<ProviderIntegration> { it.connections.isNotEmpty() }.thenBy { it.name.lowercase() })
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = OpenCode.failure(e).label }
    }

    val selected = provider
    val auth = method
    val active = attempt
    LaunchedEffect(active, selected, auth, completed) {
        if (selected == null || auth == null || active == null || completed) return@LaunchedEffect
        while (true) {
            delay(1800)
            if (busy) continue
            try {
                when (api.providerAttempt(directory, selected.id, auth.type, active.attemptID)) {
                    "pending" -> { error = null; continue }
                    "complete" -> connected()
                    else -> {
                        attempt = null
                        code = ""
                        saveAttempt()
                        if (auth.id == null) {
                            provider = null
                            method = null
                            reload++
                        }
                        error = R.string.provider_attempt_failed
                    }
                }
                break
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                error = OpenCode.failure(e).label
                // A browser login can temporarily interrupt the current network.
            }
        }
    }

    fun cancelOrBack() {
        if (busy) return
        error = null
        when {
            completed -> close()
            active != null && selected != null && auth != null -> {
                attempt = null
                code = ""
                saveAttempt()
                if (auth.id == null) {
                    provider = null
                    method = null
                    reload++
                }
                scope.launch {
                    try { api.cancelProvider(directory, selected.id, auth.type, active.attemptID) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { /* The server expires abandoned attempts. */ }
                }
            }
            auth != null -> {
                method = null
                answers = emptyMap()
                secret = ""
            }
            selected != null -> provider = null
            else -> close()
        }
    }

    val fields = auth?.form.orEmpty()
    val values = fields.mapNotNull { field -> field.default?.let { field.key to it } }.toMap() + answers
    val visible = fields.filter { field ->
        !field.hidden && field.whenVisible.all { condition ->
            val same = values[condition.key] == condition.value
            if (condition.op == "neq") !same else same
        }
    }
    AlertDialog(
        onDismissRequest = { if (active == null || completed) cancelOrBack() },
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = active == null || completed,
            dismissOnClickOutside = active == null || completed
        ),
        title = { Text(selected?.name ?: stringResource(R.string.provider_connect)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    completed -> Text(stringResource(R.string.provider_connected))
                    active != null -> {
                        val url = active.url?.toHttpUrlOrNull()?.takeIf {
                            it.isHttps && it.username.isEmpty() && it.password.isEmpty()
                        }
                        Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                            active.instructions?.takeIf(String::isNotBlank)?.let { instructions ->
                                SelectionContainer { Text(instructions) }
                            }
                            if (url != null) {
                                TextButton({
                                    try { uriHandler.openUri(url.toString()) }
                                    catch (_: Exception) { error = R.string.provider_browser_failed }
                                }) { Text(stringResource(R.string.provider_open_browser)) }
                            }
                            if (active.mode == "code") {
                                OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), singleLine = true,
                                    label = { Text(stringResource(R.string.provider_code)) })
                            } else {
                                Text(stringResource(R.string.provider_waiting))
                            }
                        }
                    }
                    auth != null -> {
                        Column(Modifier.heightIn(max = 310.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (auth.type == "key") {
                                OutlinedTextField(secret, { secret = it }, Modifier.fillMaxWidth(),
                                    visualTransformation = PasswordVisualTransformation(), singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    label = { Text(stringResource(R.string.provider_key)) })
                            }
                            visible.forEach { field ->
                                key(field.key) {
                                    FormInput(field, values[field.key]) { answers = answers + (field.key to it) }
                                }
                            }
                        }
                    }
                    selected != null -> {
                        LazyColumn(Modifier.heightIn(max = 300.dp)) {
                            items(selected.methods.filter { it.type in providerMethodTypes }) { option ->
                                DropdownMenuItem(text = {
                                    Text(option.label ?: stringResource(
                                        if (option.type == "key") R.string.provider_key else R.string.provider_connect))
                                }, onClick = {
                                    error = null
                                    answers = emptyMap()
                                    secret = ""
                                    method = option
                                })
                            }
                        }
                    }
                    providers != null -> {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                            label = { Text(stringResource(R.string.filter_options)) })
                        val filtered = providers.orEmpty().filter {
                            "${it.name} ${it.id}".contains(query.trim(), ignoreCase = true)
                        }
                        if (filtered.isEmpty()) Text(stringResource(R.string.provider_no_results))
                        LazyColumn(Modifier.heightIn(max = 270.dp)) {
                            items(filtered, key = ProviderIntegration::id) { item ->
                                DropdownMenuItem(text = {
                                    Column {
                                        Text(item.name)
                                        if (item.connections.isNotEmpty()) Text(stringResource(R.string.provider_connected),
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                }, onClick = { error = null; provider = item })
                            }
                        }
                    }
                    error == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            when {
                completed -> TextButton(close) { Text(stringResource(R.string.provider_done)) }
                providers == null && active == null && error != null -> TextButton({ reload++ }) { Text(stringResource(R.string.retry)) }
                active?.mode == "code" && selected != null -> TextButton(
                    onClick = { perform { api.completeProvider(directory, selected.id, active.attemptID, code.trim()); connected() } },
                    enabled = code.isNotBlank() && !busy
                ) { Text(stringResource(R.string.provider_connect_action)) }
                active == null && selected != null && auth != null -> TextButton(
                    onClick = {
                        val fieldAnswers = mutableMapOf<String, JsonElement>()
                        fields.filter { it.hidden }.forEach { field -> field.default?.let { fieldAnswers[field.key] = it } }
                        for (field in visible.filter { it.type != "external" }) {
                            val raw = values[field.key]
                            val value = field.validated(raw)
                            if (value != null) fieldAnswers[field.key] = value
                            else if (field.required || !raw.emptyValue()) {
                                error = R.string.form_invalid
                                return@TextButton
                            }
                        }
                        perform {
                            val next = api.connectProvider(directory, selected.id, auth, JsonObject(fieldAnswers), secret.trim())
                            if (next == null) connected() else {
                                attempt = next
                                code = ""
                                saveAttempt()
                            }
                        }
                    },
                    enabled = !busy && (auth.type != "key" || secret.isNotBlank())
                ) { Text(stringResource(R.string.provider_connect_action)) }
            }
        },
        dismissButton = {
            if (!completed) TextButton(::cancelOrBack, enabled = !busy) {
                Text(stringResource(if (active != null || selected == null) R.string.cancel else R.string.back))
            }
        }
    )
}

private val providerMethodTypes = setOf("key", "oauth", "external", "command")
