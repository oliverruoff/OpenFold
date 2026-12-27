@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.openfold

import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

import android.os.Bundle
import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.DisplayFeature
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

internal val Mono = FontFamily(Font(R.font.plex_mono))
internal val Sans = FontFamily(Font(R.font.plex_sans))
internal data class Tones(val added: Color, val removed: Color, val dark: Boolean)
internal val LocalTones = staticCompositionLocalOf { Tones(Color(0xff326236), Color(0xff982f35), false) }

class MainActivity : ComponentActivity() {
    private var returning = false

    override fun onStop() {
        returning = true
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (returning) {
            returning = false
            androidx.lifecycle.ViewModelProvider(this)[Workspace::class.java].resumeConnection()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(navigationBarStyle = SystemBarStyle.auto(transparent, transparent))
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
        val windowFeatures = WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this).map { it.displayFeatures }
        setContent {
            val info by windowFeatures.collectAsStateWithLifecycle(emptyList())
            val workspace: Workspace = viewModel()
            val state by workspace.state.collectAsStateWithLifecycle()
            OpenFoldTheme(state) {
                val light = !LocalTones.current.dark
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = light
                        isAppearanceLightNavigationBars = light
                    }
                }
                OpenFold(workspace, state, info)
            }
        }
    }
}

@Composable
private fun OpenFoldTheme(state: WorkspaceState, content: @Composable () -> Unit) {
    val dark = when (state.theme) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) darkColorScheme(
        background = Color.Black, onBackground = Color(0xffebebeb), surface = Color(0xff191919),
        onSurface = Color(0xffebebeb), surfaceVariant = Color(0xff242424), onSurfaceVariant = Color(0xffbdbdbd),
        surfaceContainerLowest = Color(0xff111111), surfaceContainerLow = Color(0xff171717),
        surfaceContainer = Color(0xff1d1d1d), surfaceContainerHigh = Color(0xff252525), surfaceContainerHighest = Color(0xff2c2c2c),
        surfaceDim = Color(0xff141414), surfaceBright = Color(0xff343434),
        secondary = Color(0xffc7c7c7), onSecondary = Color(0xff242424),
        secondaryContainer = Color(0xff313131), onSecondaryContainer = Color(0xffefefef),
        outline = Color(0xff898989), outlineVariant = Color(0xff393939),
        primary = if (state.accent) Color(0xffa7c080) else Color(0xffdedede),
        onPrimary = if (state.accent) Color(0xff182218) else Color(0xff202020), primaryContainer = if (state.accent) Color(0xff374630) else Color(0xff303030),
        onPrimaryContainer = if (state.accent) Color(0xffe2eddc) else Color(0xffeeeeee)
    ) else lightColorScheme(
        background = Color.White, onBackground = Color(0xff222222), surface = Color(0xfff9f9f9),
        onSurface = Color(0xff222222), surfaceVariant = Color(0xffeaeaea), onSurfaceVariant = Color(0xff535353),
        surfaceContainer = Color(0xffeeeeee), surfaceContainerHigh = Color(0xffe6e6e6), outline = Color(0xff777777), outlineVariant = Color(0xffd6d6d6),
        primary = if (state.accent) Color(0xff47663c) else Color(0xff454545),
        onPrimary = Color.White, primaryContainer = if (state.accent) Color(0xffdce9c8) else Color(0xffe0e0e0),
        onPrimaryContainer = if (state.accent) Color(0xff263929) else Color(0xff242424)
    )
    val tones = if (dark) Tones(Color(0xffaed690), Color(0xfff3a5a3), true)
        else Tones(Color(0xff326236), Color(0xff982f35), false)
    val defaults = Typography()
    MaterialTheme(colors, typography = defaults.copy(
        titleLarge = defaults.titleLarge.copy(fontFamily = Mono),
        titleMedium = defaults.titleMedium.copy(fontFamily = Mono),
        titleSmall = defaults.titleSmall.copy(fontFamily = Mono),
        labelLarge = defaults.labelLarge.copy(fontFamily = Mono),
        labelMedium = defaults.labelMedium.copy(fontFamily = Mono),
        labelSmall = defaults.labelSmall.copy(fontFamily = Mono),
        bodyLarge = defaults.bodyLarge.copy(fontFamily = Sans),
        bodyMedium = defaults.bodyMedium.copy(fontFamily = Sans),
        bodySmall = defaults.bodySmall.copy(fontFamily = Sans)
    )) {
        CompositionLocalProvider(
            LocalTones provides tones,
            LocalContentColor provides colors.onBackground,
            content = content
        )
    }
}

@Composable
private fun OpenFold(vm: Workspace, state: WorkspaceState, features: List<DisplayFeature>) {
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var wideDiff by rememberSaveable { mutableStateOf(false) }
    var middlePanel by rememberSaveable { mutableStateOf("sessions") }
    val holder = rememberSaveableStateHolder()
    BackHandler(wideDiff) { wideDiff = false }
    val colors = MaterialTheme.colorScheme
    val insets = WindowInsets.safeDrawing
    Box(Modifier.fillMaxSize().background(colors.background)) {
        if (state.animateAscii) AsciiBackground(Modifier.matchParentSize())
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(insets).imePadding()) {
            val density = LocalDensity.current
            val adaptive = currentWindowAdaptiveInfo()
            val fontScale = density.fontScale.coerceIn(1f, 1.65f)
            val leftMinimum = 204.dp * fontScale
            val chatMinimum = 330.dp * fontScale
            val diffMinimum = 220.dp * fontScale
            val fold = features.filterIsInstance<FoldingFeature>().firstOrNull { it.isSeparating || it.occlusionType == FoldingFeature.OcclusionType.FULL }
            val verticalFold = fold?.takeIf { it.orientation == FoldingFeature.Orientation.VERTICAL }
            val foldStart = with(density) { (verticalFold?.bounds?.left ?: 0).toDp() - insets.getLeft(density, androidx.compose.ui.unit.LayoutDirection.Ltr).toDp() }.coerceIn(0.dp, maxWidth)
            val foldWidth = with(density) { (verticalFold?.bounds?.width() ?: 0).toDp() }.coerceAtMost(maxWidth - foldStart)
            val foldEnd = maxWidth - foldStart - foldWidth
            val horizontalFold = fold?.takeIf { it.orientation == FoldingFeature.Orientation.HORIZONTAL }
            val topHeight = with(density) { (horizontalFold?.bounds?.top ?: 0).toDp() - insets.getTop(density).toDp() }.coerceIn(0.dp, maxHeight)
            val bottomStart = with(density) { (horizontalFold?.bounds?.bottom ?: 0).toDp() - insets.getTop(density).toDp() }.coerceIn(0.dp, maxHeight)
            val compactWindow = adaptive.windowSizeClass.minWidthDp < 600
            if (state.profile == null) {
                val area = when {
                    verticalFold != null && foldEnd >= foldStart -> Modifier.offset(x = foldStart + foldWidth).width(foldEnd).fillMaxHeight()
                    verticalFold != null -> Modifier.width(foldStart).fillMaxHeight()
                    horizontalFold != null && maxHeight - bottomStart >= topHeight -> Modifier.offset(y = bottomStart).height(maxHeight - bottomStart).fillMaxWidth()
                    horizontalFold != null -> Modifier.height(topHeight).fillMaxWidth()
                    else -> Modifier.fillMaxSize()
                }
                Box(area) {
                    Onboarding(
                        add = { sheet = if (state.profiles.isEmpty()) "add" else "settings" },
                        settings = { sheet = "settings" }
                    )
                }
            } else {
                val showSessions: @Composable () -> Unit = {
                    SessionPanel(vm, state, settings = { sheet = "settings" }, newSession = { sheet = "new-session" })
                }
                val showChat: @Composable (Boolean) -> Unit = { shortcuts ->
                    holder.SaveableStateProvider(state.sessionKey) {
                        ChatPanel(vm, state, shortcuts,
                            sessions = {
                                if (verticalFold == null && horizontalFold == null && maxWidth >= chatMinimum + diffMinimum && !compactWindow) middlePanel = "sessions"
                                else sheet = "sessions"
                            }, changes = {
                                if (verticalFold == null && horizontalFold == null && maxWidth >= chatMinimum + diffMinimum && !compactWindow) middlePanel = "changes"
                                else sheet = "changes"
                            })
                    }
                }
                val showDiffs: @Composable () -> Unit = {
                    ChangesPanel(vm, state, open = { wideDiff = true })
                }
                if (wideDiff) {
                    val modifier = when {
                        verticalFold != null && foldEnd >= foldStart -> Modifier.offset(x = foldStart + foldWidth).width(foldEnd).fillMaxHeight()
                        verticalFold != null -> Modifier.width(foldStart).fillMaxHeight()
                        horizontalFold != null && maxHeight - bottomStart >= topHeight -> Modifier.offset(y = bottomStart).height(maxHeight - bottomStart).fillMaxWidth()
                        horizontalFold != null -> Modifier.height(topHeight).fillMaxWidth()
                        else -> Modifier.fillMaxSize()
                    }
                    // Keep the chat's saveable scroll state in the holder while reading a diff.
                    Box(modifier) { ExpandedDiff(vm, state) { wideDiff = false } }
                } else if (horizontalFold != null) {
                    val bottom = maxHeight - bottomStart
                    if (bottom >= topHeight) Box(Modifier.offset(y = bottomStart).height(bottom)) { showChat(true) }
                    else Box(Modifier.height(topHeight)) { showChat(true) }
                } else if (verticalFold != null) {
                    Row(Modifier.fillMaxSize()) {
                        when {
                            foldStart >= leftMinimum && foldEnd >= chatMinimum + diffMinimum + 1.dp -> {
                                Box(Modifier.width(foldStart)) { showSessions() }
                                Spacer(Modifier.width(foldWidth))
                                ResizablePanes(Modifier.weight(1f), null, showDiffs) { showChat(false) }
                            }
                            foldStart >= leftMinimum + chatMinimum + 1.dp && foldEnd >= diffMinimum -> {
                                ResizablePanes(Modifier.width(foldStart), showSessions, null) { showChat(false) }
                                Spacer(Modifier.width(foldWidth))
                                Box(Modifier.weight(1f)) { showDiffs() }
                            }
                            foldEnd >= foldStart -> {
                                if (foldStart >= leftMinimum) Box(Modifier.width(foldStart)) { showSessions() }
                                else Spacer(Modifier.width(foldStart))
                                Spacer(Modifier.width(foldWidth))
                                Box(Modifier.weight(1f)) { showChat(true) }
                            }
                            else -> {
                                Box(Modifier.width(foldStart)) { showChat(true) }
                                Spacer(Modifier.width(foldWidth))
                                if (foldEnd >= diffMinimum) Box(Modifier.weight(1f)) { showDiffs() }
                            }
                        }
                    }
                } else if (maxWidth >= leftMinimum + chatMinimum + diffMinimum + 2.dp) {
                    ResizablePanes(Modifier.fillMaxWidth(), showSessions, showDiffs) { showChat(false) }
                } else if (!compactWindow && maxWidth >= chatMinimum + diffMinimum + 1.dp) {
                    ResizablePanes(Modifier.fillMaxWidth(),
                        showSessions.takeIf { middlePanel == "sessions" },
                        showDiffs.takeIf { middlePanel == "changes" }) { showChat(true) }
                } else showChat(true)
            }
        }
    }

    vm.providerConnect?.let { flow ->
        key(flow) {
            ProviderConnectDialog(
                flow,
                close = {
                    vm.closeProviderConnect()
                    if (flow.fromSettings) sheet = "settings"
                },
                saveAttempt = vm::saveProviderAttempt,
                connected = { vm.finishProviderConnect(flow) }
            )
        }
    }

    when (sheet) {
        "settings" -> SettingsSheet(vm, state, close = { sheet = null }, add = { sheet = "add" },
            edit = { sheet = "edit/${it.id}" }, chooseDefault = { sheet = "default-folder" },
            connectProvider = {
                (state.session?.location?.directory ?: state.project?.canonical)?.let { directory ->
                    sheet = null
                    vm.openProviderConnect(directory, fromSettings = true)
                }
            })
        "default-folder" -> state.project?.let { project ->
            SessionFolderDialog(vm, project.canonical, state.defaultDirectory, saving = false,
                chooseDefault = true, close = { sheet = "settings" })
        }
        "new-session" -> state.project?.let { project ->
            SessionFolderDialog(vm, project.canonical, state.defaultDirectory ?: state.session?.location?.directory, state.working, close = { sheet = null })
        }
        "sessions" -> ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            SessionPanel(vm, state, settings = { sheet = "settings" }, newSession = { sheet = "new-session" },
                sessionSelected = { sheet = null },
                modifier = Modifier.fillMaxHeight(0.7f))
        }
        "changes" -> ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            ChangesPanel(vm, state, open = { sheet = null; wideDiff = true }, modifier = Modifier.fillMaxHeight(0.72f))
        }
        "add" -> ProfileDialog(vm, null) { sheet = if (state.profile == null && state.profiles.isNotEmpty()) "settings" else null }
        else -> if (sheet?.startsWith("edit/") == true) {
            state.profiles.firstOrNull { it.id == sheet?.substringAfter('/') }?.let { profile ->
                ProfileDialog(vm, profile) { sheet = "settings" }
            }
        }
    }
}

@Composable
internal fun IconAction(icon: ImageVector, label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick, enabled = enabled) { Icon(icon, stringResource(label)) }
}

@Composable
internal fun Heading(label: String, modifier: Modifier = Modifier, maxLines: Int = 2) {
    Text(label, modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Onboarding(add: () -> Unit, settings: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconAction(Icons.Default.Settings, R.string.settings, onClick = settings)
            }
            Text(stringResource(R.string.onboarding), style = MaterialTheme.typography.bodyLarge)
            SetupHelp()
            GlassButton(add, emphasized = true) { Text(stringResource(R.string.add_server)) }
        }
    }
}

@Composable
private fun SetupHelp() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    GlassButton(onClick = { expanded = !expanded }) {
        Text(stringResource(R.string.help))
        Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null)
    }
    if (expanded) {
        Text(stringResource(R.string.help_start))
        SelectionContainer {
            Text(stringResource(R.string.help_command), fontFamily = Mono)
        }
        Text(stringResource(R.string.help_detail))
    }
}

@Composable
private fun SettingsSheet(
    vm: Workspace, state: WorkspaceState, close: () -> Unit, add: () -> Unit,
    edit: (Profile) -> Unit, chooseDefault: () -> Unit, connectProvider: () -> Unit
) {
    var remove by rememberSaveable { mutableStateOf<String?>(null) }
    var release by rememberSaveable { mutableStateOf<String?>(null) }
    var releaseError by remember { mutableStateOf(false) }
    var health by remember { mutableStateOf<Map<String, ServerHealth>>(emptyMap()) }
    var refresh by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    LaunchedEffect(state.profiles, refresh) {
        while (true) {
            health = vm.serverHealth(state.profiles)
            delay(10_000)
        }
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading(stringResource(R.string.profiles))
            state.profiles.forEach { profile ->
                val info = health[profile.id]
                val reachable = if (profile == state.profile) when (state.connection) {
                    Connection.Online -> true
                    Connection.Connecting -> null
                    Connection.Reconnecting, Connection.Offline -> false
                } else info?.reachable
                val status = stringResource(when (reachable) {
                    true -> R.string.server_reachable
                    false -> R.string.server_unreachable
                    null -> R.string.server_checking
                })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { vm.activate(profile); close() }.padding(vertical = 10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(profile.label, Modifier.weight(1f, fill = false), fontFamily = Mono,
                                color = if (profile == state.profile) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val dot = when (reachable) {
                                true -> LocalTones.current.added
                                false -> LocalTones.current.removed
                                null -> MaterialTheme.colorScheme.outline
                            }
                            Box(Modifier.size(9.dp).background(dot, CircleShape).semantics { contentDescription = status })
                        }
                        if (profile.name.isNotBlank()) Text(profile.address, style = MaterialTheme.typography.bodySmall)
                        info?.let {
                            Text(stringResource(R.string.server_local_storage, Formatter.formatShortFileSize(context, it.cacheBytes)),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconAction(Icons.Default.Edit, R.string.edit) { edit(profile) }
                    IconAction(Icons.Default.Delete, R.string.remove) { remove = profile.id }
                }
                if ((info?.cacheBytes ?: 0L) > 0L) {
                    GlassButton({ releaseError = false; release = profile.id }) { Text(stringResource(R.string.release_cache)) }
                }
            }
            if (releaseError) Text(stringResource(R.string.release_cache_error), color = MaterialTheme.colorScheme.error)
            GlassButton(add) { Text(stringResource(R.string.add_server)) }
            if (state.profile != null) {
                HorizontalDivider()
                GlassButton(connectProvider, enabled = state.project != null && state.connection == Connection.Online) {
                    Text(stringResource(R.string.provider_connect))
                }
                GlassButton(chooseDefault, enabled = state.project != null) {
                    Text(stringResource(R.string.default_folder))
                }
                state.defaultDirectory?.let { directory ->
                    Text(directory, fontFamily = Mono, style = MaterialTheme.typography.bodySmall)
                    GlassButton({ vm.defaultDirectory(null) }) { Text(stringResource(R.string.reset_default_folder)) }
                }
            }
            HorizontalDivider()
            Heading(stringResource(R.string.appearance))
            listOf("system" to R.string.theme_system, "light" to R.string.theme_light, "dark" to R.string.theme_dark).forEach { (key, label) ->
                Row(Modifier.fillMaxWidth().clickable { vm.theme(key) }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(state.theme == key, { vm.theme(key) })
                    Text(stringResource(label))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.accent), Modifier.weight(1f))
                Switch(state.accent, vm::accent)
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(value = state.animateAscii, role = Role.Switch, onValueChange = vm::animateAscii),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.animate_ascii), Modifier.weight(1f))
                Switch(state.animateAscii, onCheckedChange = null)
            }
        }
    }
    state.profiles.firstOrNull { it.id == release }?.let { profile ->
        AlertDialog(
            onDismissRequest = { release = null },
            title = { Text(stringResource(R.string.release_cache)) },
            text = { Text(stringResource(R.string.release_cache_confirm, profile.label)) },
            confirmButton = {
                GlassButton({
                    release = null
                    vm.clearCache(profile) { cleared ->
                        releaseError = !cleared
                        if (cleared) health[profile.id]?.let { health = health + (profile.id to it.copy(cacheBytes = 0)) }
                        refresh++
                    }
                }, emphasized = true) { Text(stringResource(R.string.release_cache)) }
            },
            dismissButton = { GlassButton({ release = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    state.profiles.firstOrNull { it.id == remove }?.let { profile ->
        AlertDialog(onDismissRequest = { remove = null },
            title = { Text(stringResource(R.string.remove_server)) },
            text = { Text(stringResource(R.string.remove_confirm, profile.label)) },
            confirmButton = { GlassButton({ vm.remove(profile); remove = null }) { Text(stringResource(R.string.remove)) } },
            dismissButton = { GlassButton({ remove = null }) { Text(stringResource(R.string.cancel)) } })
    }
}

@Composable
private fun ProfileDialog(vm: Workspace, profile: Profile?, close: () -> Unit) {
    var name by rememberSaveable(profile?.id) { mutableStateOf(profile?.name.orEmpty()) }
    var raw by remember(profile?.id) { mutableStateOf(profile?.address.orEmpty()) }
    // A password must never enter the saved instance-state Bundle.
    var password by remember(profile?.id) { mutableStateOf(profile?.let(vm::password).orEmpty()) }
    var tested by remember { mutableStateOf<ServerInfo?>(null) }
    var failure by remember { mutableStateOf<Failure?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val parsed = remember(raw) { runCatching { address(raw).also { pairingBase(it) } }.getOrNull() }
    val pairing = parsed?.let(::pairingBase)
    val change = { tested = null; failure = null }
    fun connect(save: Boolean, endpoint: okhttp3.HttpUrl? = parsed) {
        endpoint ?: return
        val base = pairingBase(endpoint)
        testing = true
        change()
        scope.launch {
            try {
                if (base != null) {
                    password = OpenCode(base, "").pair(endpoint)
                    raw = base.toString()
                    if (save) vm.test(raw, password)
                }
                if (save) {
                    failure = vm.saveProfile(profile, name, raw, password)
                    if (failure == null) close()
                } else tested = vm.test(raw, password)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { failure = OpenCode.failure(e) }
            finally { testing = false }
        }
    }
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        if (result.originalIntent?.getBooleanExtra("MISSING_CAMERA_PERMISSION", false) == true) {
            failure = Failure.Camera
        } else result.contents?.let { text ->
            val link = scannedPairing(text)
            if (link == null) failure = Failure.Qr
            else {
                password = ""
                raw = link.toString()
                connect(true, link)
            }
        }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(if (profile == null) R.string.add_server else R.string.edit_server)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (profile == null) {
                    val prompt = stringResource(R.string.scan_prompt)
                    GlassButton(emphasized = true, enabled = !testing, onClick = {
                        scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            .setOrientationLocked(false).setBeepEnabled(false).setPrompt(prompt))
                    }) { Text(stringResource(R.string.scan_qr)) }
                    SetupHelp()
                }
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.server_name)) }, singleLine = true)
                OutlinedTextField(raw, { if (it != raw) password = ""; raw = it; change() }, Modifier.fillMaxWidth(), enabled = !testing,
                    label = { Text(stringResource(R.string.server_address)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), singleLine = true, isError = failure == Failure.Address)
                if (parsed != null) Text((pairing ?: parsed).toString(), fontFamily = Mono, style = MaterialTheme.typography.bodySmall)
                if (parsed?.isHttps == false) Text(stringResource(R.string.cleartext), color = MaterialTheme.colorScheme.error)
                if (pairing == null) OutlinedTextField(password, { password = it; change() }, Modifier.fillMaxWidth(), enabled = !testing,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    label = { Text(stringResource(R.string.password)) }, singleLine = true)
                GlassButton(enabled = parsed != null && !testing, onClick = { connect(false) }) {
                    Text(stringResource(if (testing) R.string.connecting else R.string.test))
                }
                tested?.let { Text(stringResource(R.string.connected_version, it.version)) }
                failure?.let { Text(stringResource(it.label), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            GlassButton(emphasized = true, enabled = parsed != null && !testing, onClick = { connect(true) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { GlassButton(close) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun SessionPanel(
    vm: Workspace, state: WorkspaceState, settings: () -> Unit, newSession: () -> Unit,
    modifier: Modifier = Modifier, sessionSelected: () -> Unit = {}
) {
    Column(modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icons.Default.Menu, R.string.navigation, onClick = settings)
            Heading(stringResource(R.string.sessions), Modifier.weight(1f))
            IconAction(Icons.Default.Add, R.string.new_session,
                state.project != null && !state.working && state.connection == Connection.Online, onClick = newSession)
        }
        state.profile?.let { profile ->
            Text(
                profile.label, Modifier.fillMaxWidth().clickable(onClick = settings).padding(horizontal = 10.dp, vertical = 7.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        var query by rememberSaveable(state.profile?.id) { mutableStateOf("") }
        val collapsed = remember(state.profile?.id) { mutableStateMapOf<String, Boolean>() }
        val groups = remember(state.sessions, query) { sessionGroups(state.sessions, query) }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(stringResource(R.string.session_search)) })
        Spacer(Modifier.height(8.dp))
        if (state.loading && state.sessions.isEmpty()) Text(stringResource(R.string.loading))
        else if (state.sessions.isEmpty()) Text(stringResource(if (state.project == null) R.string.no_project else R.string.no_sessions), Modifier.padding(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            groups.forEach { (directory, sessions) ->
                val closed = query.isBlank() && collapsed[directory] == true
                item(key = "folder:$directory") {
                    Row(Modifier.fillMaxWidth().clickable(enabled = query.isBlank()) {
                        collapsed[directory] = !closed
                    }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (closed) Icons.Default.KeyboardArrowRight else Icons.Default.KeyboardArrowDown, null)
                        Text(directory, Modifier.weight(1f), fontFamily = Mono, style = MaterialTheme.typography.labelSmall)
                        Text(" ${sessions.size}", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (!closed) items(sessions, key = Session::id) { session ->
                    val selected = session.id == state.session?.id
                    val colors = MaterialTheme.colorScheme
                    val highlight by animateColorAsState(
                        if (selected) colors.primaryContainer else colors.primaryContainer.copy(alpha = 0f),
                        animationSpec = tween(220), label = "session selection"
                    )
                    Surface(
                        selected = selected,
                        shape = RoundedCornerShape(10.dp),
                        color = highlight,
                        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
                        onClick = { if (!selected) vm.selectSession(session); sessionSelected() }
                    ) {
                        val prefix = (if (session.id in state.activeSessions && state.connection == Connection.Online) "● " else "") +
                            (if (session.parentID != null) "↳ " else "") +
                            (if (session.time?.archived != null) stringResource(R.string.archived_session) + " · " else "")
                        Text(prefix + (session.title ?: stringResource(R.string.untitled)), Modifier.fillMaxWidth().padding(12.dp),
                            fontFamily = Mono, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
internal fun <T> Picker(
    label: String,
    options: List<T>,
    describe: (T) -> String,
    enabled: Boolean = true,
    compact: Boolean = false,
    onClick: (T) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val searchable = options.size > 14
    val close = { expanded = false; query = "" }
    Box {
        GlassButton(
            { expanded = true }, enabled = enabled,
            contentPadding = PaddingValues(horizontal = if (compact) 2.dp else 10.dp, vertical = 6.dp)
        ) {
            val textStyle = if (compact) MaterialTheme.typography.labelMedium.copy(fontFamily = Sans)
                else MaterialTheme.typography.labelLarge
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false), style = textStyle)
            Icon(Icons.Default.KeyboardArrowDown, null, Modifier.size(if (compact) 13.dp else 18.dp))
        }
        if (!searchable) {
            DropdownMenu(expanded, close) {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(describe(option), fontFamily = Mono) }, onClick = { close(); onClick(option) })
                }
            }
        }
    }
    if (expanded && searchable) {
        AlertDialog(onDismissRequest = close, title = { Text(label) }, text = {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.filter_options)) })
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(options.filter { describe(it).contains(query.trim(), ignoreCase = true) }) { option ->
                        DropdownMenuItem(text = { Text(describe(option), fontFamily = Mono) }, onClick = { close(); onClick(option) })
                    }
                }
            }
        }, confirmButton = { GlassButton(close) { Text(stringResource(R.string.cancel)) } })
    }
}
