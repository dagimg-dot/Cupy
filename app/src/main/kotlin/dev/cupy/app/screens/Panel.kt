package dev.cupy.app.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.cupy.app.history.Clip
import dev.cupy.app.state.Model
import dev.cupy.app.state.Tab
import dev.cupy.app.ui.Button
import dev.cupy.app.ui.Card
import dev.cupy.app.ui.Glyph
import dev.cupy.app.ui.Host
import dev.cupy.app.ui.IconButton
import dev.cupy.app.ui.LocalColors
import dev.cupy.app.ui.LocalStill
import dev.cupy.app.ui.Look
import dev.cupy.app.ui.Radius
import dev.cupy.app.ui.Size
import dev.cupy.app.ui.Text

private val GAP = 8.dp

/** Always left free beside it, for a tap that closes it. */
private val FREE = 56.dp

/** How far the panel is out: 0 is away, 1 is open. A finger holds it, or it goes where it was let go to. */
@Stable
class Slide(private val away: () -> Unit) {
    val at = Animatable(0f)
    var open by mutableStateOf(false)
    var held by mutableStateOf(false)
        private set

    /** Counts the times it came out, so each starts at the top of the list with nothing revealed. */
    var times by mutableIntStateOf(0)
    var wide = 1f
    private var pulled by mutableFloatStateOf(0f)
    private var speed = 0f

    fun grab() {
        pulled = at.value
        held = true
    }

    fun pull(by: Float) {
        pulled = (pulled + by / wide).coerceIn(0f, 1f)
    }

    /** Inward is a positive speed. A flick decides, or else where it is. */
    fun let(speed: Float) {
        this.speed = speed / wide
        open = if (speed > FLICK) true else if (speed < -FLICK) false else pulled > if (open) 0.67f else 0.33f
        held = false
    }

    fun shut() {
        open = false
        held = false
    }

    suspend fun follow(still: Boolean) {
        if (held) return snapshotFlow { pulled }.collect { at.snapTo(it) }

        val to = if (open) 1f else 0f
        if (still) at.snapTo(to) else at.animateTo(to, spring(stiffness = 420f, visibilityThreshold = 0.002f), speed)
        speed = 0f
        if (!open) away()
    }

    private companion object {
        const val FLICK = 900f
    }
}

/**
 * The clips at the edge of the screen, over whatever app is there.
 *
 * @param app puts the panel away and shows Cupy itself.
 */
@Composable
fun Panel(m: Model, host: Host, slide: Slide, app: () -> Unit) = Look(host, m.settings) {
    val k = LocalColors.current
    val still = LocalStill.current
    val shape = RoundedCornerShape(Radius.sheet)
    val edge = m.settings.edge
    // Which way is out of the screen.
    val out = if (edge.left) -1 else 1
    LaunchedEffect(slide.held, slide.open, still) { slide.follow(still) }
    var asking by remember(slide.times) { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = 0.4f * slide.at.value.coerceIn(0f, 1f)) }
            .clickable(null, indication = null) { slide.open = false }
            .semantics {
                contentDescription = "Close"
                onClick { slide.open = false; true }
            },
        if (edge.left) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight,
    ) {
        Column(
            Modifier
                .absolutePadding(left = if (edge.left) GAP else FREE, right = if (edge.left) FREE else GAP)
                .widthIn(max = edge.wide.dp)
                .fillMaxWidth()
                .fillMaxHeight(edge.high)
                .onSizeChanged { slide.wide = it.width.toFloat() }
                .graphicsLayer { translationX = out * (1f - slide.at.value) * (size.width + GAP.toPx()) }
                .clip(shape)
                .background(k.page)
                .border(1.dp, k.border, shape)
                .clickable(null, indication = null) {}
                .draggable(
                    rememberDraggableState { slide.pull(-it * out) },
                    Orientation.Horizontal,
                    onDragStarted = { slide.grab() },
                    onDragStopped = { slide.let(-it * out) },
                )
                .semantics { paneTitle = "Clips" },
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Clips", Modifier.weight(1f).semantics { heading() }, Size.large, weight = FontWeight.Bold, lines = 1)
                IconButton(if (m.allowed) Glyph.Access else Glyph.NoAccess, if (m.allowed) "Accessibility is on" else "Accessibility is off", color = if (m.allowed) k.accent else k.secondary, size = 20.dp) {
                    if (m.allowed) asking = !asking else {
                        slide.open = false
                        m.allow()
                    }
                }
                IconButton(Glyph.Settings, "Settings", color = k.secondary, size = 20.dp) {
                    m.go(Tab.Settings)
                    app()
                }
            }

            if (asking && m.allowed) Card(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                Column(Modifier.padding(14.dp), Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (m.floats) "Turn accessibility off? The handle stays, but only the last thing you copied is saved, when you open this panel." else "To stay here without accessibility, Cupy has to be allowed over other apps. Choose Cupy in the list that opens.",
                        size = Size.control,
                    )
                    Button(if (m.floats) "Turn off" else "Allow", Modifier.fillMaxWidth()) {
                        slide.open = false
                        if (m.floats) m.refuse() else m.float()
                    }
                }
            }

            Box(Modifier.fillMaxSize()) {
                val clips = m.clips
                if (clips?.isEmpty() == true) Text("Nothing copied yet.", Modifier.align(Alignment.Center).padding(18.dp), Size.control, k.secondary)
                if (clips != null) key(slide.times) {
                    val edit = { clip: Clip ->
                        m.go(Tab.Clips)
                        m.edit(clip)
                        app()
                    }
                    ClipList(m, clips, 12.dp, swipes = false, headings = true, bottom = 12.dp, edit = edit) { if (m.copy(it)) slide.open = false }
                }
                Told(m, Modifier.align(Alignment.BottomCenter).padding(10.dp))
            }
        }
    }
}
