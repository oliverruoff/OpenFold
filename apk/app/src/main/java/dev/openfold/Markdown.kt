package dev.openfold

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.commonmark.node.*
import androidx.compose.material3.Text
import org.commonmark.parser.Parser

private val parser = Parser.builder().build()
private fun Node.children() = generateSequence(firstChild) { it.next }

@Composable
internal fun Markdown(text: String) {
    if (ansi.containsMatchIn(text)) {
        Code(text)
        return
    }
    val document = remember(text) { parser.parse(text) }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        document.children().forEach { Block(it) }
    }
}

@Composable
private fun Block(node: Node) {
    when (node) {
        is FencedCodeBlock -> Code(node.literal.trimEnd('\n'), node.info.substringBefore(' '))
        is IndentedCodeBlock -> Code(node.literal.trimEnd('\n'))
        is ThematicBreak -> HorizontalDivider()
        is Heading -> Text(inline(node), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        is org.commonmark.node.Paragraph -> Text(inline(node), style = MaterialTheme.typography.bodyLarge)
        is BlockQuote -> Column(Modifier.padding(start = 12.dp)) { node.children().forEach { Block(it) } }
        is ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            node.children().forEachIndexed { index, item ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (node is OrderedList) "${(node.markerStartNumber ?: 1) + index}." else "•")
                    Column(Modifier.weight(1f)) { item.children().forEach { Block(it) } }
                }
            }
        }
        is HtmlBlock -> Text(node.literal.orEmpty())
        else -> node.children().forEach { Block(it) }
    }
}

@Composable
private fun inline(node: Node): AnnotatedString {
    val color = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.surfaceVariant
    return remember(node, color, background) {
        buildAnnotatedString {
            fun render(child: Node) {
                when (child) {
                    is org.commonmark.node.Text -> append(child.literal)
                    is org.commonmark.node.Code -> withStyle(SpanStyle(fontFamily = Mono, background = background)) { append(child.literal) }
                    is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { child.children().forEach(::render) }
                    is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { child.children().forEach(::render) }
                    is SoftLineBreak -> append(' ')
                    is HardLineBreak -> append('\n')
                    is HtmlInline -> append(child.literal)
                    is Link -> {
                        val uri = android.net.Uri.parse(child.destination)
                        if (uri.scheme.orEmpty() in setOf("http", "https") && !uri.host.isNullOrBlank()) {
                            withLink(LinkAnnotation.Url(child.destination, TextLinkStyles(style = SpanStyle(color = color, textDecoration = TextDecoration.Underline)))) {
                                child.children().forEach(::render)
                            }
                        } else child.children().forEach(::render)
                    }
                    else -> child.children().forEach(::render)
                }
            }
            node.children().forEach(::render)
        }
    }
}

private val tokens = Regex("""(?m)(//[^\n]*|^\s*#[^\n]*|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|\b(?:fun|val|var|class|object|def|import|from|return|if|else|when|for|while|const|let|async|await|function|true|false|null|None|self|public|private|struct|fn|use|impl|package|interface|enum|type|select|where)\b|\b\d+(?:\.\d+)?\b)""")
private val ansi = Regex("\u001B\\[([0-9;]*)m")
private val controls = Regex("\u001B(?:\\[[0-?]*[ -/]*[@-~]|\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\))")

@Composable
internal fun Code(source: String, language: String = "") {
    val tone = LocalTones.current
    val colors = MaterialTheme.colorScheme
    val styled = remember(source, language, tone, colors) {
        buildAnnotatedString {
            var end = 0
            if (ansi.containsMatchIn(source)) {
                var foreground = Color.Unspecified
                var bold = FontWeight.Normal
                val palette = listOf(colors.onSurface, tone.removed, tone.added,
                    if (tone.dark) Color(0xffedc487) else Color(0xff805414),
                    if (tone.dark) Color(0xffa4c6ee) else Color(0xff27558a),
                    if (tone.dark) Color(0xffdfb6df) else Color(0xff805382),
                    colors.primary, colors.onSurface)
                for (match in ansi.findAll(source)) {
                    withStyle(SpanStyle(color = foreground, fontWeight = bold)) {
                        append(controls.replace(source.substring(end, match.range.first), ""))
                    }
                    for (value in match.groupValues[1].ifBlank { "0" }.split(';').mapNotNull(String::toIntOrNull)) when (value) {
                        0 -> { foreground = Color.Unspecified; bold = FontWeight.Normal }
                        1 -> bold = FontWeight.Bold
                        22 -> bold = FontWeight.Normal
                        39 -> foreground = Color.Unspecified
                        in 30..37 -> foreground = palette[value - 30]
                        in 90..97 -> foreground = palette[value - 90]
                    }
                    end = match.range.last + 1
                }
                withStyle(SpanStyle(color = foreground, fontWeight = bold)) { append(controls.replace(source.substring(end), "")) }
            } else {
                val clean = controls.replace(source, "")
                if (language.isNotBlank()) {
                    for (match in tokens.findAll(clean)) {
                        append(clean.substring(end, match.range.first))
                        val color = when {
                            match.value.startsWith("//") || match.value.trimStart().startsWith('#') -> colors.onSurfaceVariant
                            match.value.startsWith('"') || match.value.startsWith('\'') -> tone.added
                            match.value.first().isDigit() -> if (tone.dark) Color(0xffedc487) else Color(0xff805414)
                            else -> if (tone.dark) Color(0xffa4c6ee) else Color(0xff27558a)
                        }
                        withStyle(SpanStyle(color = color)) { append(match.value) }
                        end = match.range.last + 1
                    }
                }
                append(clean.substring(end))
            }
        }
    }
    Box(Modifier.fillMaxWidth().background(colors.surfaceVariant, RoundedCornerShape(9.dp)).padding(8.dp)) {
        Text(styled, Modifier.horizontalScroll(rememberScrollState()), fontFamily = Mono, style = MaterialTheme.typography.bodySmall)
    }
}
