package dev.cupy.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as Extent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import dev.cupy.app.state.Model
import dev.cupy.app.state.Page
import dev.cupy.app.state.Tab
import kotlin.math.roundToInt

val BAR = 64.dp
private val INSET = 12.dp
private val PAD = 4.dp

/** What a list needs below it to be read above the bar. */
val UNDER_BAR = BAR + INSET + 16.dp

/** Whether the bar is out of the way. It is while a list is read downwards. */
@Stable
class BarState : NestedScrollConnection {
    var small by mutableStateOf(false)
    var stays = false
    private var down = 0f

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        // At an end of the list nothing more moves, and a small slip of the thumb isn't meant.
        down = if (consumed.y == 0f) down else if ((consumed.y < 0) == (down > 0)) down - consumed.y else -consumed.y
        if (down > 48 && !stays) small = true
        if (down < -12 || available.y > 0) small = false

        return Offset.Zero
    }
}

/** A piece of the bar. Behind it is the page itself, blurred, or nearly the plain colour where that would be slow. */
@Composable
private fun Glass(behind: GraphicsLayer?, modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    val k = LocalColors.current
    var at by remember { mutableStateOf(Offset.Zero) }
    val dim = Color.Black.copy(alpha = 0.5f)

    Box(
        modifier
            .shadow(10.dp, CircleShape, ambientColor = dim, spotColor = dim)
            .clip(CircleShape)
            .background(k.page)
            .border(1.dp, k.border.copy(alpha = 0.7f), CircleShape)
            .onGloballyPositioned { at = it.positionInRoot() },
    ) {
        if (behind != null) Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    renderEffect = BlurEffect(22.dp.toPx(), 22.dp.toPx(), TileMode.Clamp)
                    clip = true
                }
                .drawBehind { translate(-at.x, -at.y) { drawLayer(behind) } },
        )
        Box(Modifier.matchParentSize().background(k.panel.copy(alpha = if (behind != null) 0.62f else 0.97f)))
        content()
    }
}

@Composable
fun Bar(m: Model, state: BarState, behind: GraphicsLayer?, modifier: Modifier = Modifier) {
    val still = LocalStill.current
    val speaks = LocalHost.current.touchedBySpeech()
    SideEffect { state.stays = speaks }
    val small by animateFloatAsState(if (state.small) 1f else 0f, if (still) snap() else spring(0.85f, 420f))

    Row(
        modifier.windowInsetsPadding(LocalHost.current.navigationBar()).padding(horizontal = INSET).padding(bottom = INSET).widthIn(max = 460.dp).fillMaxWidth(),
        Arrangement.spacedBy(8.dp),
    ) {
        BoxWithConstraints(Modifier.weight(1f)) { Capsule(m, state, constraints.maxWidth, { small }, behind) }
        Glass(behind, Modifier.press { m.open(Page.Search) }.size(BAR).semantics { contentDescription = "Search" }) {
            Icon(Glyph.Search, LocalColors.current.text, 22.dp, Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun Capsule(m: Model, state: BarState, open: Int, small: () -> Float, behind: GraphicsLayer?) {
    val k = LocalColors.current
    val still = LocalStill.current
    val chosen = m.tab.ordinal

    // The edge that leads is quicker than the one that follows, so the lozenge stretches on its way.
    var from by remember { mutableStateOf(chosen) }
    var right by remember { mutableStateOf(true) }
    if (from != chosen) {
        right = chosen > from
        from = chosen
    }
    val quick = spring<Float>(0.72f, 520f)
    val slow = spring<Float>(0.82f, 240f)
    val start by animateFloatAsState(chosen.toFloat(), if (still) snap() else if (right) slow else quick)
    val end by animateFloatAsState(chosen + 1f, if (still) snap() else if (right) quick else slow)

    Glass(
        behind,
        Modifier.layout { inside, _ ->
            val width = lerp(open.toFloat(), BAR.toPx(), small()).roundToInt()
            val placed = inside.measure(Constraints.fixed(width, BAR.roundToPx()))
            layout(open, placed.height) { placed.place(0, 0) }
        },
    ) {
        Row(
            Modifier
                .fillMaxSize()
                // The tabs keep their width as the capsule closes around the chosen one.
                .layout { inside, room ->
                    val placed = inside.measure(Constraints.fixed(open, room.maxHeight))
                    val tab = (open - 2 * PAD.toPx()) / Tab.entries.size
                    val centred = room.maxWidth / 2f - (PAD.toPx() + (chosen + 0.5f) * tab)
                    layout(room.maxWidth, room.maxHeight) { placed.place(lerp(0f, centred, small()).roundToInt(), 0) }
                }
                .drawBehind {
                    val pad = PAD.toPx()
                    val tab = (size.width - 2 * pad) / Tab.entries.size
                    val tall = size.height - 2 * pad
                    drawRoundRect(
                        k.accent.copy(alpha = 0.16f),
                        Offset(pad + start * tab, pad),
                        Extent((end - start) * tab, tall),
                        CornerRadius(tall / 2),
                    )
                }
                .padding(PAD),
        ) {
            for (tab in Tab.entries) {
                val on = tab == m.tab
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (on) 1f else (1f - small() * 2).coerceAtLeast(0f) }
                        .selectable(on, null, null, enabled = !state.small, role = Role.Tab) {
                            state.small = false
                            m.go(tab)
                        },
                    Arrangement.Center,
                    Alignment.CenterHorizontally,
                ) {
                    val ink = if (on) k.accent else k.secondary
                    Icon(tab.glyph, ink, 22.dp)
                    // The labels stay one size to fit the bar, and TalkBack reads them.
                    val size = with(LocalDensity.current) { 11.dp.toSp() }
                    Text(tab.name, size = size, color = ink, weight = FontWeight.Medium, lines = 1)
                }
            }
        }

        if (state.small) Box(
            Modifier.fillMaxSize().clickable(null, null, onClickLabel = "Show the bar", role = Role.Button) { state.small = false }
                .semantics { contentDescription = "Pages" },
        )
    }
}

val Tab.glyph get() = when (this) {
    Tab.Clips -> Glyph.Clips
    Tab.Settings -> Glyph.Settings
}
