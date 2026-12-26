package dev.cupy.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Pressed, it gives a little; that answers sooner than what it does. */
fun Modifier.press(label: String? = null, role: Role = Role.Button, enabled: Boolean = true, then: () -> Unit): Modifier = composed {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val still = LocalStill.current
    val scale by animateFloatAsState(if (down && !still) 0.96f else 1f, tween(120))

    graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (down) 0.7f else 1f
    }.clickable(touch, indication = null, enabled = enabled, onClickLabel = label, role = role, onClick = then)
}

/** An icon to tap, 48dp wide however small it is drawn. */
@Composable
fun IconButton(glyph: Glyph, label: String, modifier: Modifier = Modifier, color: Color = LocalColors.current.text, size: Dp = 22.dp, then: () -> Unit) {
    Box(modifier.size(48.dp).press(then = then).semantics { contentDescription = label }, Alignment.Center) { Icon(glyph, color, size) }
}

/** One of a few, side by side. */
@Composable
fun <T> Segments(choices: List<T>, chosen: T, label: (T) -> String, modifier: Modifier = Modifier, choose: (T) -> Unit) {
    val k = LocalColors.current

    Row(modifier.clip(CircleShape).background(k.hover).padding(3.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
        for (choice in choices) {
            val on = choice == chosen
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(CircleShape)
                    .background(if (on) k.page else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { choose(choice) }
                    .padding(horizontal = 2.dp, vertical = 6.dp),
                Alignment.Center,
            ) {
                Text(label(choice), size = Size.control, color = if (on) k.text else k.secondary, weight = FontWeight.Medium, align = TextAlign.Center, lines = 2)
            }
        }
    }
}

/** The main thing to do on a page. */
@Composable
fun Button(words: String, modifier: Modifier = Modifier, enabled: Boolean = true, quiet: Boolean = false, then: () -> Unit) {
    val k = LocalColors.current
    val fill = if (quiet) k.panel else k.accent
    val ink = if (quiet) k.text else k.accentText

    Box(
        modifier
            .press(enabled = enabled, then = then)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(CircleShape)
            .background(fill)
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        Alignment.Center,
    ) { Text(words, color = ink, weight = FontWeight.SemiBold, align = TextAlign.Center) }
}

/** A switch. The row it is in is what is tapped, and says its name and state. */
@Composable
fun Switch(on: Boolean) {
    val k = LocalColors.current
    val still = LocalStill.current
    val at by animateFloatAsState(if (on) 1f else 0f, if (still) snap() else spring(dampingRatio = 0.8f, stiffness = 600f))

    Box(
        Modifier.size(48.dp, 28.dp).drawBehind {
            drawRoundRect(mix(k.border, k.accent, at), cornerRadius = CornerRadius(size.height / 2))
            val r = size.height / 2 - 3.dp.toPx()
            val from = size.height / 2
            drawCircle(mix(k.page, k.accentText, at), r, Offset(from + (size.width - size.height) * at, from))
        },
    )
}

/** A card of rows with a line between them, for settings. */
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val k = LocalColors.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card)).background(k.panel).border(1.dp, k.separator, RoundedCornerShape(Radius.card)),
        content = content,
    )
}
