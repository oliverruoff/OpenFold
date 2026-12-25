package dev.openfold

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import okio.Path.Companion.toPath

@Composable
internal fun SessionFolderDialog(
    vm: Workspace,
    projectDirectory: String,
    initialDirectory: String?,
    saving: Boolean,
    chooseDefault: Boolean = false,
    close: () -> Unit
) {
    val root = remember(projectDirectory) { projectDirectory.toPath(normalize = true) }
    var selectedPath by rememberSaveable(projectDirectory, initialDirectory) { mutableStateOf(initialDirectory ?: root.toString()) }
    val directory = remember(selectedPath) { selectedPath.toPath(normalize = true) }
    var reload by remember { mutableIntStateOf(0) }
    var folders by remember(directory, reload) { mutableStateOf<List<ServerFolder>?>(null) }
    var loadFailure by remember(directory, reload) { mutableStateOf<Failure?>(null) }
    var createFailure by remember(directory) { mutableStateOf<Failure?>(null) }
    LaunchedEffect(directory, reload) {
        try {
            folders = vm.folders(root, directory)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadFailure = OpenCode.failure(e)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        title = { Text(stringResource(if (chooseDefault) R.string.default_folder else R.string.session_folder)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    directory.parent?.let { parent ->
                        IconAction(Icons.AutoMirrored.Filled.ArrowBack, R.string.parent_folder, !saving) {
                            selectedPath = parent.toString()
                        }
                    }
                    Text(
                        selectedPath, Modifier.weight(1f), fontFamily = Mono,
                        style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis
                    )
                }
                val listed = folders
                val failure = loadFailure
                when {
                    failure != null -> {
                        val message = when (failure) {
                            Failure.Auth, Failure.Tls -> failure.label
                            else -> if (chooseDefault) R.string.default_folder_list_failed else R.string.folder_list_failed
                        }
                        Text(stringResource(message), color = MaterialTheme.colorScheme.error)
                        GlassButton({ reload++ }, enabled = !saving) { Text(stringResource(R.string.retry)) }
                    }
                    listed == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    listed.isEmpty() -> Text(stringResource(R.string.no_subfolders))
                    else -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                        items(listed, key = ServerFolder::path) { folder ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .clickable(enabled = !saving) { selectedPath = folder.path }
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(folder.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(Icons.Default.KeyboardArrowRight, contentDescription = null)
                            }
                        }
                    }
                }
                createFailure?.let {
                    Text(stringResource(it.label), color = MaterialTheme.colorScheme.error)
                }
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            GlassButton(
                onClick = {
                    createFailure = null
                    if (chooseDefault) {
                        vm.defaultDirectory(selectedPath)
                        close()
                    } else vm.createSession(selectedPath, onCreated = close, onFailure = { createFailure = it })
                },
                enabled = (directory == root || folders != null) && !saving,
                emphasized = true
            ) { Text(stringResource(if (chooseDefault) R.string.save else R.string.new_session)) }
        },
        dismissButton = { GlassButton(close, enabled = !saving) { Text(stringResource(R.string.cancel)) } }
    )
}
