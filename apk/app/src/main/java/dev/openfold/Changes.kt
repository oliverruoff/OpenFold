package dev.openfold

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal data class DiffLine(val old: Int?, val new: Int?, val text: String, val kind: Char)
private val hunk = Regex("^@@ -(\\d+)(?:,\\d+)? \\+(\\d+)(?:,\\d+)? @@.*")

internal fun diffLines(patch: String): List<DiffLine> {
    var old = 0
    var new = 0
    var inside = false
    return patch.lineSequence().filter(String::isNotEmpty).map { line ->
        val header = hunk.matchEntire(line)
        if (header != null) {
            inside = true
            old = header.groupValues[1].toIntOrNull() ?: 0
            new = header.groupValues[2].toIntOrNull() ?: 0
            DiffLine(null, null, line, '@')
        } else if (line.startsWith("diff --git ") || line.startsWith("Index: ")) {
            inside = false
            DiffLine(null, null, line, '@')
        } else if (!inside) DiffLine(null, null, line, '@')
        else when (line.first()) {
            '+' -> DiffLine(null, new++, line, '+')
            '-' -> DiffLine(old++, null, "−" + line.drop(1), '-')
            ' ' -> DiffLine(old++, new++, line, ' ')
            else -> DiffLine(null, null, line, '@')
        }
    }.toList()
}

@Composable
internal fun ChangesPanel(vm: Workspace, state: WorkspaceState, open: () -> Unit, modifier: Modifier = Modifier) {
    var path by remember(state.sessionKey) { mutableStateOf(vm.file(state.sessionKey)) }
    val active = state.diffs.firstOrNull { it.file == path } ?: state.diffs.firstOrNull()
    Column(modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Heading(stringResource(R.string.changes), Modifier.weight(1f), maxLines = 1)
            if (active != null) {
                IconButton(onClick = open) {
                    Icon(painterResource(R.drawable.ic_expand_diff), stringResource(R.string.open_diff))
                }
            }
        }
        if (active?.fromToolLog == true) {
            Text(stringResource(R.string.recorded_changes), style = MaterialTheme.typography.labelMedium)
        }
        val failure = state.diffError.takeUnless { state.connection != Connection.Online && state.diffs.isNotEmpty() }
        when {
            failure != null -> {
                Text(stringResource(failure.label), color = MaterialTheme.colorScheme.error)
                GlassButton(vm::retry) { Text(stringResource(R.string.retry)) }
            }
            state.loading -> Text(stringResource(R.string.loading))
            active == null -> Text(stringResource(R.string.no_changes), Modifier.padding(top = 8.dp))
            else -> {
                LazyColumn(Modifier.heightIn(max = 152.dp).weight(0.42f, fill = false).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(state.diffs, key = FileDiff::file) { diff ->
                        val selected = active == diff
                        val status = when (diff.status) {
                            "added" -> R.string.added
                            "deleted" -> R.string.deleted
                            else -> R.string.modified
                        }
                        val colors = MaterialTheme.colorScheme
                        Column(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected = selected, onClick = {
                                    path = diff.file
                                    vm.file(state.sessionKey, diff.file)
                                })
                                .padding(vertical = 5.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                diff.file, fontFamily = Mono, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(
                                stringResource(R.string.choice, stringResource(status),
                                    stringResource(R.string.change_counts, diff.additions, diff.deletions)),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                key(active.file) {
                    DiffContent(active, Modifier.weight(1f), open)
                }
            }
        }
    }
}

@Composable
internal fun ExpandedDiff(vm: Workspace, state: WorkspaceState, back: () -> Unit) {
    val selected = state.diffs.firstOrNull { it.file == vm.file(state.sessionKey) } ?: state.diffs.firstOrNull()
    Column(Modifier.fillMaxSize().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icons.AutoMirrored.Filled.ArrowBack, R.string.back, onClick = back)
            Heading(selected?.file ?: stringResource(R.string.changes))
        }
        if (selected == null) Text(stringResource(R.string.no_changes))
        else {
            if (selected.fromToolLog) {
                Text(stringResource(R.string.recorded_changes), style = MaterialTheme.typography.labelMedium)
            }
            DiffContent(selected, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DiffContent(file: FileDiff, modifier: Modifier, open: (() -> Unit)? = null) {
    val lines = remember(file.patch) { diffLines(file.patch) }
    val tones = LocalTones.current
    val colors = MaterialTheme.colorScheme
    val digits = remember(lines) { lines.maxOfOrNull { maxOf(it.old ?: 0, it.new ?: 0) }?.toString()?.length ?: 1 }
    val horizontal = rememberScrollState()
    val action = if (open == null) Modifier else Modifier.clickable(onClickLabel = stringResource(R.string.open_diff), onClick = open)
    Box(modifier.fillMaxWidth().then(action)) {
        Column {
            if (file.patch.isBlank()) Text(stringResource(R.string.no_text_diff), Modifier.padding(12.dp))
            else SelectionContainer {
                LazyColumn(Modifier.fillMaxSize().horizontalScroll(horizontal)) {
                    items(lines) { line ->
                        val tint = when (line.kind) {
                            '+' -> tones.added
                            '-' -> tones.removed
                            '@' -> colors.onSurfaceVariant
                            else -> colors.onSurface
                        }
                        val old = line.old?.toString().orEmpty().padStart(digits)
                        val new = line.new?.toString().orEmpty().padStart(digits)
                        Text(stringResource(R.string.diff_line, old, new, line.text),
                            Modifier.fillMaxWidth().background(if (line.kind in "+-") tint.copy(alpha = .10f) else Color.Transparent).padding(horizontal = 8.dp),
                            softWrap = false, fontFamily = Mono, color = tint, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
