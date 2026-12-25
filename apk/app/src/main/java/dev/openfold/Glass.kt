package dev.openfold

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

@Composable
internal fun Modifier.glass(
    shape: Shape,
    emphasized: Boolean = false,
    enabled: Boolean = true
): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = LocalTones.current.dark
    val base = if (emphasized && enabled) colors.primaryContainer else colors.surface
    val tint = if (dark) base else lerp(base, Color.Black, 0.08f)
    val highlight = lerp(tint, Color.White, if (dark) 0.13f else 0.55f)
    val rim = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (dark) 0.19f else 0.57f),
        1f to colors.outline.copy(alpha = if (dark) 0.19f else 0.15f)
    )
    val body = Brush.verticalGradient(
        0f to highlight.copy(alpha = if (dark) 0.60f else 0.64f),
        1f to tint.copy(alpha = if (dark) 0.42f else 0.47f)
    )
    return clip(shape).background(body).border(1.dp, rim, shape)
}

@Composable
internal fun GlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.glass(shape, emphasized),
        shape = shape,
        color = Color.Transparent,
        contentColor = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        content = content
    )
}

@Composable
internal fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    TextButton(
        onClick = onClick,
        modifier = if (emphasized) modifier.glass(shape, emphasized = true, enabled = enabled) else modifier,
        enabled = enabled,
        shape = shape,
        contentPadding = contentPadding,
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
        ),
        content = content
    )
}
