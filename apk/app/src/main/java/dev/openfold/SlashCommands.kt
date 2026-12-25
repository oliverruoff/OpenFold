package dev.openfold

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal data class SlashInput(val name: String, val arguments: String, val hasSeparator: Boolean)

internal fun slashInput(text: String): SlashInput? {
    if (!text.startsWith('/')) return null
    val space = text.indexOfFirst(Char::isWhitespace)
    val name = if (space < 0) text.drop(1) else text.substring(1, space)
    if (!name.matches(Regex("[A-Za-z0-9_:-]*"))) return null
    return SlashInput(name, if (space < 0) "" else text.substring(space + 1).trimStart(), space >= 0)
}

@Composable
internal fun SlashSuggestions(options: List<SlashCommand>, selected: Int, onChoose: (SlashCommand) -> Unit) {
    if (options.isEmpty()) return
    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        val scroll = rememberLazyListState()
        LaunchedEffect(selected, options) { scroll.scrollToItem(selected) }
        LazyColumn(Modifier.heightIn(max = 160.dp), state = scroll) {
            items(options, key = SlashCommand::name) { command ->
                DropdownMenuItem(
                    modifier = if (command == options[selected]) Modifier.background(MaterialTheme.colorScheme.primaryContainer) else Modifier,
                    text = {
                        Column {
                            Text("/${command.name}", fontFamily = Mono)
                            command.description?.takeIf(String::isNotBlank)?.let {
                                Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    },
                    onClick = { onChoose(command) }
                )
            }
        }
    }
}

@Composable
internal fun ModelCommandDialog(models: List<Model>, close: () -> Unit, select: (Model) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.model)) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.filter_options)) })
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(models.filter { "${it.name} ${it.providerID}".contains(query.trim(), ignoreCase = true) }) { model ->
                        DropdownMenuItem(text = { Text("${model.name} · ${model.providerID}") },
                            onClick = { select(model); close() })
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } }
    )
}
