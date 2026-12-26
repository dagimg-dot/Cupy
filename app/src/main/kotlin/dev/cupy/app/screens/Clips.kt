package dev.cupy.app.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.cupy.app.history.Body
import dev.cupy.app.history.Clip
import dev.cupy.app.history.Line
import dev.cupy.app.history.bodyOf
import dev.cupy.app.history.editable
import dev.cupy.app.history.lines
import dev.cupy.app.state.Model
import dev.cupy.app.ui.EaseOut
import dev.cupy.app.ui.Glyph
import dev.cupy.app.ui.Icon
import dev.cupy.app.ui.IconButton
import dev.cupy.app.ui.LocalColors
import dev.cupy.app.ui.LocalHost
import dev.cupy.app.ui.LocalStill
import dev.cupy.app.ui.Radius
import dev.cupy.app.ui.Size
import dev.cupy.app.ui.Source
import dev.cupy.app.ui.Text
import dev.cupy.app.ui.style
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** A card is at least this wide, and more so when words are large. A phone has room for two, and the panel for one. */
private val WIDTH = 150.dp
private val BETWEEN = 8.dp
private val INSIDE = 12.dp
private val SHAPE = RoundedCornerShape(Radius.card)

/**
 * The clips, in the app and in the panel. What is held or revealed is forgotten with the list.
 *
 * @param swipes whether a card can be swiped. In the panel that closes it instead.
 */
@Composable
fun ClipList(m: Model, clips: List<Clip>, edge: Dp, swipes: Boolean, headings: Boolean, bottom: Dp, modifier: Modifier = Modifier, edit: (Clip) -> Unit = m::edit, tap: (Clip) -> Unit) {
    val k = LocalColors.current
    val still = LocalStill.current
    val state = rememberLazyStaggeredGridState()
    var held by remember { mutableStateOf<Long?>(null) }
    var revealed by remember { mutableStateOf(emptySet<Long>()) }
    val list = remember(clips, m.today, headings) { lines(clips, m.today, ZoneId.systemDefault(), headings) }

    // At the top, it stays at the top when something is copied.
    val newest = clips.firstOrNull()?.id
    LaunchedEffect(newest) { if (state.firstVisibleItemIndex <= 2) state.scrollToItem(0) }
    LaunchedEffect(state.isScrollInProgress) { if (state.isScrollInProgress) held = null }

    LazyVerticalStaggeredGrid(
        StaggeredGridCells.Adaptive(WIDTH * LocalDensity.current.fontScale.coerceAtLeast(1f)),
        modifier.fillMaxSize(),
        state,
        PaddingValues(start = edge, end = edge, bottom = bottom),
        verticalItemSpacing = BETWEEN,
        horizontalArrangement = Arrangement.spacedBy(BETWEEN),
    ) {
        items(
            list,
            { if (it is Line.Row) it.clip.id else (it as Line.Heading).words },
            { it is Line.Row },
            { if (it is Line.Row) StaggeredGridItemSpan.SingleLane else StaggeredGridItemSpan.FullLine },
        ) { line ->
            val move = if (still) Modifier else Modifier.animateItem(tween(140), tween(220, easing = EaseOut), tween(140))
            when (line) {
                is Line.Heading -> Text(line.words, move.padding(start = 4.dp, end = 4.dp, top = 12.dp).semantics { heading() }, Size.control, k.secondary, FontWeight.SemiBold)
                is Line.Row -> {
                    val clip = line.clip
                    Swipe(swipes, clip.pinned, { m.pin(clip) }, { m.delete(clip) }, move) {
                        ClipCard(
                            m, line,
                            held = held == clip.id,
                            revealed = clip.id in revealed,
                            hold = { held = if (held == clip.id) null else clip.id },
                            reveal = { revealed = if (clip.id in revealed) revealed - clip.id else revealed + clip.id },
                            edit = { edit(clip) },
                            tap = { if (held != null) held = null else tap(clip) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClipCard(m: Model, row: Line.Row, held: Boolean, revealed: Boolean, hold: () -> Unit, reveal: () -> Unit, edit: () -> Unit, tap: () -> Unit) {
    val k = LocalColors.current
    val touch = LocalHapticFeedback.current
    val clip = row.clip
    val hidden = clip.secret && !revealed
    val pin = if (clip.pinned) "Unpin" else "Pin"

    val actions = listOfNotNull(
        CustomAccessibilityAction(pin) { m.pin(clip); true },
        if (clip.editable) CustomAccessibilityAction("Edit") { edit(); true } else null,
        CustomAccessibilityAction("Delete") { m.delete(clip); true },
    )

    Column(
        Modifier
            .fillMaxWidth()
            .clip(SHAPE)
            .background(if (held) k.hover else k.panel)
            .border(1.dp, if (held) k.border else k.separator, SHAPE)
            .combinedClickable(onClickLabel = "Copy", onLongClickLabel = if (clip.editable) "Pin, edit or delete" else "Pin or delete", onLongClick = { touch.performHapticFeedback(HapticFeedbackType.LongPress); hold() }, onClick = tap)
            .semantics { customActions = actions },
    ) {
        if (clip.image != null && !hidden) Picture(clip.image)

        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(INSIDE), Arrangement.spacedBy(10.dp)) {
                if (hidden) Text("••••••••••", Modifier.semantics { contentDescription = "Hidden" }, lines = 1)
                else if (clip.text != null) Written(clip.text)
                Origin(clip.from, row.time, Modifier.alpha(if (held) 0f else 1f))
            }

            // In the place of the line above: a card that grew would send the ones below it to other columns.
            val here = Modifier.align(Alignment.BottomEnd).offset(y = 3.dp)
            if (clip.secret && !held) IconButton(if (revealed) Glyph.Hide else Glyph.Eye, if (revealed) "Hide" else "Show", here, k.secondary, 20.dp, reveal)
            if (held) Row(here.fillMaxWidth(), Arrangement.SpaceEvenly) {
                IconButton(if (clip.pinned) Glyph.Unpin else Glyph.Pin, pin) { hold(); m.pin(clip) }
                if (clip.editable) IconButton(Glyph.Edit, "Edit") { hold(); edit() }
                IconButton(Glyph.Trash, "Delete", color = k.danger) { hold(); m.delete(clip) }
            }
        }
    }
}

@Composable
private fun Written(text: String) {
    val k = LocalColors.current

    when (val body = remember(text) { bodyOf(text) }) {
        is Body.Words -> Text(body.text, size = Size.control, lines = 6)
        is Body.Number -> Text(body.text, size = Size.large, weight = FontWeight.Medium, lines = 2)
        is Body.Link -> Column {
            // A long one is broken after a dot, not inside a word.
            Text(body.site.replace(".", ".\u200B"), size = Size.control, weight = FontWeight.Medium, lines = 2)
            if (body.rest.isNotEmpty()) Text(body.rest, size = Size.small, color = k.secondary, lines = 2)
        }
        // A line that is too long is cut, as code with its lines broken is hard to know again.
        is Body.Code -> BasicText(body.text, style = style(Size.small, k.text).copy(fontFamily = FontFamily.Monospace), softWrap = false, maxLines = 6)
    }
}

/** The app it came from, and when. */
@Composable
private fun Origin(app: String?, time: String, modifier: Modifier) {
    val host = LocalHost.current
    val source by produceState<Result<Source?>?>(null, app) { value = Result.success(app?.let { host.source(it) }) }
    val known = source?.getOrNull()

    Row(modifier.heightIn(min = 18.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        // Its room is kept while it is read.
        if (known != null) Image(known.icon, known.name, Modifier.size(18.dp)) else if (app != null && source == null) Box(Modifier.size(18.dp))
        Text(time, size = Size.small, color = LocalColors.current.secondary, lines = 1)
    }
}

/** Always as tall as this, so the list doesn't jump when it is read. */
@Composable
private fun Picture(name: String) {
    val host = LocalHost.current
    val side = with(LocalDensity.current) { 180.dp.roundToPx() }
    val picture by produceState<Result<ImageBitmap?>?>(null, name) { value = Result.success(host.picture(name, side)) }

    val drawn = picture?.getOrNull()
    when {
        drawn != null -> Image(drawn, "Image", Modifier.fillMaxWidth().aspectRatio(4 / 3f), Alignment.TopCenter, ContentScale.Crop)
        picture != null -> Text("This image can't be shown", Modifier.padding(start = INSIDE, end = INSIDE, top = INSIDE), Size.control, LocalColors.current.secondary)
        else -> Box(Modifier.fillMaxWidth().aspectRatio(4 / 3f))
    }
}

/** Right pins, left deletes. TalkBack has both as actions of the card. */
@Composable
private fun Swipe(enabled: Boolean, pinned: Boolean, pin: () -> Unit, delete: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    if (!enabled) return Box(modifier) { content() }

    val k = LocalColors.current
    val scope = rememberCoroutineScope()
    val touch = LocalHapticFeedback.current
    val x = remember { Animatable(0f) }
    val enough = with(LocalDensity.current) { 72.dp.toPx() }
    var far by remember { mutableStateOf(false) }

    Box(
        modifier.clip(SHAPE).draggable(
            rememberDraggableState { by ->
                scope.launch {
                    // Past the point where it counts, it follows more slowly.
                    x.snapTo(x.value + if (abs(x.value) > enough) by * 0.4f else by)
                    if (far != abs(x.value) > enough) {
                        far = !far
                        if (far) touch.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
            },
            Orientation.Horizontal,
            onDragStopped = {
                val at = x.value
                val meant = far
                far = false
                if (meant && at > 0) pin()
                if (meant && at < 0) delete()
                scope.launch { x.animateTo(0f, tween(220, easing = EaseOut)) }
            },
        ),
    ) {
        Box(Modifier.matchParentSize().drawBehind { if (x.value != 0f) drawRect(if (x.value > 0) k.accent else k.danger) }.padding(horizontal = 20.dp)) {
            if (x.value > 0) Icon(if (pinned) Glyph.Unpin else Glyph.Pin, k.accentText, 22.dp, Modifier.align(Alignment.CenterStart))
            if (x.value < 0) Icon(Glyph.Trash, k.page, 22.dp, Modifier.align(Alignment.CenterEnd))
        }
        Box(Modifier.offset { IntOffset(x.value.roundToInt(), 0) }) { content() }
    }
}
