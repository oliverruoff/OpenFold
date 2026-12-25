package dev.openfold

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.edit

// Fractions of the space left after reserving the minimum width of each visible pane.
internal data class PaneShares(val left: Float, val right: Float) {
    fun move(start: Boolean, delta: Float) = if (start) {
        copy(left = (left + delta).coerceIn(0f, 1f - right))
    } else {
        copy(right = (right - delta).coerceIn(0f, 1f - left))
    }
}

@Composable
internal fun ResizablePanes(
    modifier: Modifier,
    sessions: (@Composable () -> Unit)?,
    changes: (@Composable () -> Unit)?,
    chat: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("pane-widths", Context.MODE_PRIVATE) }
    val mode = when {
        sessions == null -> "changes"
        changes == null -> "sessions"
        else -> "all"
    }
    var custom by remember(mode) {
        mutableStateOf(if (prefs.contains("$mode.left"))
            PaneShares(prefs.getFloat("$mode.left", 0f), prefs.getFloat("$mode.right", 0f)) else null)
    }
    fun save() {
        val value = custom
        prefs.edit {
            if (value == null) remove("$mode.left").remove("$mode.right")
            else putFloat("$mode.left", value.left).putFloat("$mode.right", value.right)
        }
    }
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.65f)
        val leftMin = if (sessions != null) 164.dp * scale else 0.dp
        val rightMin = if (changes != null) 160.dp * scale else 0.dp
        val dividers = if (sessions != null && changes != null) 2.dp else 1.dp
        val free = maxWidth - leftMin - rightMin - 300.dp * scale - dividers
        val defaults = PaneShares(
            if (sessions != null) 40.dp * scale / free else 0f,
            if (changes != null) 60.dp * scale / free else 0f
        )
        val shares = custom ?: defaults
        val left = leftMin + free * shares.left
        val right = rightMin + free * shares.right
        val freePx = with(LocalDensity.current) { free.toPx() }
        Row(Modifier.fillMaxSize()) {
            if (sessions != null) {
                Box(Modifier.width(left)) { sessions() }
                VerticalDivider()
            }
            Box(Modifier.weight(1f)) { chat() }
            if (changes != null) {
                VerticalDivider()
                Box(Modifier.width(right)) { changes() }
            }
        }
        // Overlay the touch targets so that the divider only occupies one dp in the row.
        for (start in listOf(true, false)) {
            if ((start && sessions == null) || (!start && changes == null)) continue
            key(start) {
                val x = if (start) left + 0.5.dp else maxWidth - right - 0.5.dp
                val label = stringResource(if (start) R.string.resize_sessions else R.string.resize_changes)
                val share = if (start) shares.left else shares.right
                val limit = 1f - if (start) shares.right else shares.left
                val drag = rememberDraggableState { pixels ->
                    custom = (custom ?: defaults).move(start, pixels / freePx)
                }
                Box(
                    Modifier.align(Alignment.CenterStart).offset(x = x - 12.dp)
                        .width(24.dp).fillMaxHeight()
                        .draggable(drag, Orientation.Horizontal,
                            reverseDirection = LocalLayoutDirection.current == LayoutDirection.Rtl,
                            onDragStopped = { save() })
                        .semantics {
                            contentDescription = label
                            progressBarRangeInfo = ProgressBarRangeInfo(share, 0f..limit)
                            setProgress { value ->
                                custom = shares.move(start, if (start) value - share else share - value)
                                save()
                                true
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(5.dp, 44.dp).background(MaterialTheme.colorScheme.outline, CircleShape))
                }
                if (custom != null && (start || sessions == null)) {
                    IconButton(
                        onClick = { custom = null; save() },
                        modifier = Modifier.align(Alignment.CenterStart).offset(x = x - 24.dp, y = 52.dp).size(48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, stringResource(R.string.reset_panes),
                            Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                                .padding(6.dp).size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
