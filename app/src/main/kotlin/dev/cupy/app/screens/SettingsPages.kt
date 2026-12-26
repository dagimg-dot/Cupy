package dev.cupy.app.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as DrawSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.cupy.app.state.Appearance
import dev.cupy.app.state.Edge
import dev.cupy.app.state.Extent
import dev.cupy.app.state.Ink
import dev.cupy.app.state.Model
import dev.cupy.app.state.Opacity
import dev.cupy.app.state.Page
import dev.cupy.app.ui.BarState
import dev.cupy.app.ui.CARDS
import dev.cupy.app.ui.Card
import dev.cupy.app.ui.Colors
import dev.cupy.app.ui.EDGE
import dev.cupy.app.ui.Glyph
import dev.cupy.app.ui.Icon
import dev.cupy.app.ui.LocalColors
import dev.cupy.app.ui.LocalHost
import dev.cupy.app.ui.Segments
import dev.cupy.app.ui.Size
import dev.cupy.app.ui.Switch
import dev.cupy.app.ui.Text
import dev.cupy.app.ui.Theme
import dev.cupy.app.ui.UNDER_BAR
import dev.cupy.app.ui.press

@Composable
private fun Named(name: String, about: String? = null, modifier: Modifier = Modifier, color: Color = LocalColors.current.text, value: @Composable () -> Unit = {}) = Row(
    modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
        Text(name, color = color)
        about?.let { Text(it, size = Size.small, color = LocalColors.current.secondary) }
    }
    value()
}

@Composable
private fun Line() = Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(LocalColors.current.separator))

@Composable
private fun Onward() = Icon(Glyph.Next, LocalColors.current.tertiary, 16.dp)

/** Whether Android allows it. It is changed on Android's own page. */
@Composable
private fun State(on: Boolean) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(if (on) "On" else "Off", size = Size.control, color = if (on) LocalColors.current.secondary else LocalColors.current.danger)
    Onward()
}

@Composable
fun SettingsPage(m: Model, bar: BarState) {
    val s = m.settings
    val host = LocalHost.current
    val name = { id: String -> host.themes.find { it.id == id }?.name.orEmpty() }

    Column(Modifier.fillMaxSize().windowInsetsPadding(host.statusBar())) {
        PageTitle("Settings")
        Column(
            Modifier.weight(1f).nestedScroll(bar).verticalScroll(rememberScrollState()).padding(horizontal = CARDS).windowInsetsPadding(host.navigationBar()).padding(bottom = UNDER_BAR),
            Arrangement.spacedBy(16.dp),
        ) {
            Card {
                Named("Save what I copy", "And show the handle at the edge of the screen", Modifier.toggleable(s.save, role = Role.Switch) { m.set(s.copy(save = it)) }) { Switch(s.save) }
                Line()
                Named("Edge panel", "On the ${if (s.edge.left) "left" else "right"}, ${s.edge.color.label.lowercase()} handle", Modifier.press { m.open(Page.Edge) }) { Onward() }
            }

            Card {
                Named("Accessibility", "Saves what you copy as you copy it", Modifier.press(then = m::allow)) { State(m.allowed) }
                Line()
                Named("Display over other apps", "Keeps the handle while accessibility is off", Modifier.press(then = m::float)) { State(m.floats) }
            }

            Card {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
                    Text("Light or dark")
                    Segments(Appearance.entries, s.appearance, Appearance::label) { m.set(s.copy(appearance = it)) }
                }
                Line()
                Named("Themes", "${name(s.darkTheme)}, ${name(s.lightTheme)}", Modifier.press { m.open(Page.Themes) }) { Onward() }
            }

            val clips = m.clips.orEmpty()
            if (clips.isNotEmpty()) Card {
                val pinned = clips.count { it.pinned }
                val count = if (clips.size == 1) "1 clip" else "${clips.size} clips"
                Named("Clear history", if (pinned > 0) "$count, $pinned pinned" else count, Modifier.press { m.clearing = true }, LocalColors.current.danger)
            }
        }
    }
}

@Composable
fun EdgePage(m: Model) {
    val edge = m.settings.edge
    val host = LocalHost.current
    val theme = if (LocalColors.current.dark) m.settings.darkTheme else m.settings.lightTheme
    val set = { to: Edge -> m.set(m.settings.copy(edge = to)) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(host.statusBar())) {
        PageTop("Edge panel", m::back)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = CARDS).windowInsetsPadding(host.navigationBar()).padding(bottom = 16.dp),
            Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally)) {
                Drawn(edge, open = false)
                Drawn(edge, open = true)
            }

            Card {
                Choice("Side") { Segments(listOf(true, false), edge.left, { if (it) "Left" else "Right" }) { set(edge.copy(left = it)) } }
            }

            Card {
                Choice("Handle size") { Segments(Extent.entries, edge.handle, Extent::label) { set(edge.copy(handle = it)) } }
                Line()
                Choice("Handle color") {
                    Column(Modifier.selectableGroup()) {
                        for (row in Ink.entries.chunked(5)) Row {
                            for (ink in row) Dot(ink, ink == edge.color, Modifier.weight(1f)) { set(edge.copy(color = ink)) }
                        }
                    }
                }
                Line()
                Choice("Handle opacity") { Segments(Opacity.entries, edge.opacity, Opacity::label) { set(edge.copy(opacity = it)) } }
            }

            Card {
                Choice("Panel size") { Segments(Extent.entries, edge.panel, Extent::label) { set(edge.copy(panel = it)) } }
                Line()
                Named("Panel color", "From the theme, ${host.themes.find { it.id == theme }?.name.orEmpty()}", Modifier.press { m.open(Page.Themes) }) { Onward() }
            }
        }
    }
}

@Composable
private fun Choice(name: String, choices: @Composable () -> Unit) = Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
    Text(name)
    choices()
}

@Composable
private fun Dot(ink: Ink, on: Boolean, modifier: Modifier, choose: () -> Unit) {
    val k = LocalColors.current
    Box(modifier.height(48.dp).selectable(on, null, null, role = Role.RadioButton, onClick = choose).semantics { contentDescription = ink.label }, Alignment.Center) {
        if (on) Box(Modifier.size(40.dp).border(2.dp, k.text, CircleShape))
        Box(Modifier.size(30.dp).clip(CircleShape).background(ink.shown).border(1.dp, k.border, CircleShape))
    }
}

private val Ink.shown get() = Color(0xFF000000 or rgb.toLong())

/** A small phone with the handle at its edge, or with the panel out. */
@Composable
private fun Drawn(edge: Edge, open: Boolean) {
    val k = LocalColors.current

    Canvas(Modifier.size(92.dp, 196.dp).clip(RoundedCornerShape(14.dp)).background(k.hover).border(1.dp, k.border, RoundedCornerShape(14.dp))) {
        // A phone is about 411 dp wide.
        val unit = size.width / 411f
        fun box(color: Color, x: Float, y: Float, wide: Float, high: Float, round: Float, style: DrawStyle = Fill) =
            drawRoundRect(color, Offset(if (edge.left) x else size.width - x - wide, y), DrawSize(wide, high), CornerRadius(round), style)

        if (!open) {
            // Thicker than it is, or it could hardly be seen.
            val thick = edge.thick * unit * 2
            box(edge.color.shown.copy(alpha = edge.opacity.part), 3.dp.toPx(), size.height * 0.35f, thick, edge.long * unit, thick / 2)
            if (edge.color == Ink.Black || edge.color == Ink.White) box(k.tertiary, 3.dp.toPx(), size.height * 0.35f, thick, edge.long * unit, thick / 2, Stroke(1.dp.toPx() / 2))
            return@Canvas
        }

        drawRect(Color.Black, alpha = 0.4f)
        val near = 8 * unit
        val wide = edge.wide * unit
        val high = size.height * edge.high
        val top = (size.height - high) / 2
        box(k.page, near, top, wide, high, 24 * unit)
        box(k.border, near, top, wide, high, 24 * unit, Stroke(1.dp.toPx()))

        val columns = if (edge.panel == Extent.Large) 2 else 1
        val gap = 12 * unit
        val card = (wide - gap * (columns + 1)) / columns
        val tall = 64 * unit
        for (column in 0 until columns) {
            var y = top + 52 * unit
            while (y + tall < top + high - gap) {
                box(k.border, near + gap + column * (card + gap), y, card, tall, 12 * unit)
                y += tall + gap
            }
        }
    }
}

@Composable
fun ClearSheet(m: Model) = Sheet("Clear history", m.clearing, { m.clearing = false }) {
    val k = LocalColors.current
    Text("Clear history", Modifier.padding(start = EDGE, end = EDGE, top = 4.dp, bottom = 8.dp).semantics { heading() }, Size.large, weight = FontWeight.SemiBold)
    Box(Modifier.padding(horizontal = 4.dp)) { Named("All but the pinned", null, Modifier.press { m.clear(pinnedToo = false) }) }
    Box(Modifier.padding(horizontal = 4.dp)) { Named("Everything", "Also what is on the phone's clipboard now", Modifier.press { m.clear(pinnedToo = true) }, k.danger) }
}

@Composable
fun ThemesPage(m: Model) {
    val s = m.settings
    val host = LocalHost.current

    Column(Modifier.fillMaxSize().windowInsetsPadding(host.statusBar())) {
        PageTop("Themes", m::back)
        LazyColumn(contentPadding = host.navigationBar().asPaddingValues()) {
            for (dark in listOf(true, false)) {
                item(dark) {
                    Text(if (dark) "When dark" else "When light", Modifier.padding(start = EDGE, top = 16.dp, bottom = 4.dp).semantics { heading() }, Size.control, LocalColors.current.secondary, FontWeight.SemiBold)
                }

                items(host.themes.filter { it.colors.dark == dark }, Theme::id) { theme ->
                    val on = theme.id == if (dark) s.darkTheme else s.lightTheme
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(on, role = Role.RadioButton) { m.set(if (dark) s.copy(darkTheme = theme.id) else s.copy(lightTheme = theme.id)) }
                            .padding(horizontal = EDGE, vertical = 8.dp),
                        Arrangement.spacedBy(14.dp),
                        Alignment.CenterVertically,
                    ) {
                        Swatch(theme.colors)
                        Text(theme.name, Modifier.weight(1f), lines = 1)
                        if (on) Icon(Glyph.Check, LocalColors.current.accent, 20.dp)
                    }
                }
            }
        }
    }
}

/** The theme's page, with a word and a button in its colours. */
@Composable
private fun Swatch(c: Colors) = Row(
    Modifier.size(64.dp, 40.dp).clip(RoundedCornerShape(10.dp)).background(c.page).border(1.dp, LocalColors.current.border, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp),
    Arrangement.spacedBy(6.dp),
    Alignment.CenterVertically,
) {
    Box(Modifier.size(14.dp).clip(CircleShape).background(c.accent))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(24.dp, 4.dp).clip(CircleShape).background(c.text))
        Box(Modifier.size(16.dp, 4.dp).clip(CircleShape).background(c.secondary))
    }
}
