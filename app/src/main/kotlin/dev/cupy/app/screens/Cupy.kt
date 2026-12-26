package dev.cupy.app.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.cupy.app.history.with
import dev.cupy.app.state.Model
import dev.cupy.app.state.Notice
import dev.cupy.app.state.Page
import dev.cupy.app.state.Tab
import dev.cupy.app.ui.Bar
import dev.cupy.app.ui.BarState
import dev.cupy.app.ui.Button
import dev.cupy.app.ui.CARDS
import dev.cupy.app.ui.EDGE
import dev.cupy.app.ui.EaseOut
import dev.cupy.app.ui.Glyph
import dev.cupy.app.ui.Host
import dev.cupy.app.ui.IconButton
import dev.cupy.app.ui.LocalColors
import dev.cupy.app.ui.LocalHost
import dev.cupy.app.ui.LocalStill
import dev.cupy.app.ui.Look
import dev.cupy.app.ui.Radius
import dev.cupy.app.ui.Size
import dev.cupy.app.ui.Text
import dev.cupy.app.ui.UNDER_BAR
import dev.cupy.app.ui.press
import dev.cupy.app.ui.style

/** The whole app. */
@Composable
fun Cupy(m: Model, host: Host) = Look(host, m.settings) {
    val k = LocalColors.current
    val still = LocalStill.current
    val bar = remember { BarState() }
    val page = if (host.blurs) rememberGraphicsLayer() else null
    val places = rememberSaveableStateHolder()

    LaunchedEffect(m.tab, m.pages.isEmpty()) { bar.small = false }
    host.OnBack(m.clearing || m.pages.isNotEmpty(), m::back)

    Box(Modifier.fillMaxSize().background(k.page)) {
        // While a sheet is up, only the sheet is there for TalkBack.
        val hidden = if (m.clearing) Modifier.clearAndSetSemantics {} else Modifier
        Box(
            // Kept once more for the bar to blur.
            Modifier.fillMaxSize().then(hidden).drawWithContent {
                if (m.pages.isEmpty()) page?.record { this@drawWithContent.drawContent() }
                drawContent()
            },
        ) {
            val slide = if (still) snap<IntOffset>() else tween(240, easing = EaseOut)
            val fade = if (still) snap<Float>() else tween(180, easing = EaseOut)
            AnimatedContent(
                m.pages.size to m.pages.lastOrNull(),
                transitionSpec = {
                    val deeper = if (targetState.first >= initialState.first) 1 else -1
                    (slideInHorizontally(slide) { it / 6 * deeper } + fadeIn(fade)) togetherWith (slideOutHorizontally(slide) { -it / 6 * deeper } + fadeOut(fade))
                },
            ) { (_, shown) ->
                Box(Modifier.fillMaxSize().background(k.page)) {
                    when (shown) {
                        null -> places.SaveableStateProvider(m.tab) { if (m.tab == Tab.Clips) ClipsPage(m, bar) else SettingsPage(m, bar) }
                        Page.Search -> SearchPage(m)
                        Page.Edit -> EditPage(m)
                        Page.Edge -> EdgePage(m)
                        Page.Themes -> ThemesPage(m)
                    }
                }
            }
        }

        if (m.pages.isEmpty()) Bar(m, bar, page, Modifier.align(Alignment.BottomCenter).then(hidden))
        Told(
            m,
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(host.keyboard()).padding(horizontal = 14.dp)
                .padding(bottom = if (m.pages.isEmpty()) UNDER_BAR - 4.dp else 16.dp),
        )
        ClearSheet(m)
    }
}

/** What was just done, and Undo. */
@Composable
fun Told(m: Model, modifier: Modifier) {
    val k = LocalColors.current
    val still = LocalStill.current
    var last by remember { mutableStateOf<Notice?>(null) }
    LaunchedEffect(m.notice) { m.notice?.let { last = it } }

    AnimatedVisibility(
        m.notice != null,
        modifier,
        enter = fadeIn(tween(160)) + if (still) fadeIn() else slideInVertically(tween(220, easing = EaseOut)) { it / 2 },
        exit = fadeOut(tween(140)) + if (still) fadeOut() else slideOutVertically(tween(140)) { it / 2 },
    ) {
        val notice = m.notice ?: last ?: return@AnimatedVisibility
        Row(
            Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(Radius.control))
                .clip(RoundedCornerShape(Radius.control))
                // The other way round than the page, so it is seen over any list.
                .background(k.text)
                .defaultMinSize(minHeight = 52.dp)
                .padding(start = 16.dp, end = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(notice.words, Modifier.weight(1f).padding(vertical = 8.dp), Size.control, k.page, lines = 3)
            if (notice.undo.isNotEmpty()) Box(Modifier.press(then = m::undo).defaultMinSize(64.dp, 48.dp).padding(horizontal = 12.dp), Alignment.Center) {
                Text("Undo", size = Size.control, color = k.page, weight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PageTitle(name: String) =
    Text(name, Modifier.fillMaxWidth().padding(start = EDGE, end = EDGE, top = 14.dp, bottom = 10.dp).semantics { heading() }, Size.page, weight = FontWeight.Bold, lines = 1)

@Composable
fun PageTop(name: String, back: () -> Unit, end: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(Glyph.Back, "Back", then = back)
        Text(name, Modifier.weight(1f).padding(start = 4.dp).semantics { heading() }, 20.sp, weight = FontWeight.SemiBold, lines = 1)
        end()
    }
}

@Composable
private fun ClipsPage(m: Model, bar: BarState) {
    val k = LocalColors.current
    val host = LocalHost.current

    Column(Modifier.fillMaxSize().windowInsetsPadding(host.statusBar())) {
        PageTitle("Clips")
        val clips = m.clips ?: return@Column

        if (clips.isNotEmpty()) {
            val trouble = when {
                !m.settings.save -> "New copies aren't being saved."
                !m.allowed -> "Cupy can't see what you copy. Turn it on in Settings."
                else -> null
            }
            if (trouble != null) Text(trouble, Modifier.press { m.go(Tab.Settings) }.padding(horizontal = EDGE, vertical = 6.dp), Size.control, k.danger)

            val bottom = UNDER_BAR + host.navigationBar().asPaddingValues().calculateBottomPadding()
            return@Column ClipList(m, clips, CARDS, swipes = true, headings = true, bottom, Modifier.nestedScroll(bar)) { m.copy(it) }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp).padding(bottom = UNDER_BAR + 40.dp).widthIn(max = 460.dp),
            Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            when {
                !m.allowed -> {
                    Text("Let Cupy see what you copy", Modifier.semantics { heading() }, 22.sp, weight = FontWeight.SemiBold)
                    Text("Android calls this accessibility. It lets Cupy notice a copy and draw the handle at the edge of the screen.", color = k.secondary)
                    Text("Everything stays on this phone. Cupy can't use the internet.", color = k.secondary)
                    Button("Open accessibility settings", Modifier.fillMaxWidth().padding(top = 12.dp), then = m::allow)
                }
                !m.settings.save -> Text("New copies aren't being saved. Turn it on in Settings.", color = k.secondary)
                else -> {
                    Text("Nothing copied yet.", Modifier.semantics { heading() }, 22.sp, weight = FontWeight.SemiBold)
                    Text("What you copy in any app shows here, and in the panel you pull from the handle at the ${if (m.settings.edge.left) "left" else "right"} edge of the screen.", color = k.secondary)
                }
            }
        }
    }
}

@Composable
private fun SearchPage(m: Model) {
    val k = LocalColors.current
    val focus = remember { FocusRequester() }
    val keys = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(Modifier.fillMaxSize().windowInsetsPadding(LocalHost.current.statusBar())) {
        BasicTextField(
            m.search,
            { m.search = it },
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp).focusRequester(focus).semantics { contentDescription = "Search clips" },
            textStyle = style(Size.large, k.text),
            singleLine = true,
            cursorBrush = SolidColor(k.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions { keys.clearFocus() },
        ) { field ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(Glyph.Back, "Back", then = m::back)
                Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    if (m.search.isEmpty()) Text("Search clips", size = Size.large, color = k.secondary, lines = 1)
                    field()
                }
                if (m.search.isNotEmpty()) IconButton(Glyph.Close, "Clear") {
                    m.search = ""
                    focus.requestFocus()
                }
            }
        }

        val words = m.search.trim()
        if (words.isEmpty()) return@Column
        val found = remember(m.clips, words) { m.clips.orEmpty().with(words) }
        if (found.isEmpty()) Text("No clip has that.", Modifier.padding(horizontal = EDGE, vertical = 12.dp), color = k.secondary)
        ClipList(m, found, CARDS, swipes = true, headings = false, LocalHost.current.keyboard().asPaddingValues().calculateBottomPadding() + 8.dp) { m.copy(it) }
    }
}

/** The button is at the top, where the keyboard never covers it. */
@Composable
private fun EditPage(m: Model) {
    val k = LocalColors.current
    val clip = m.editing ?: return
    val focus = remember { FocusRequester() }
    val old = clip.text.orEmpty()
    var new by remember(clip.id) { mutableStateOf(TextFieldValue(old, TextRange(old.length))) }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(Modifier.fillMaxSize().windowInsetsPadding(LocalHost.current.statusBar()).windowInsetsPadding(LocalHost.current.keyboard())) {
        PageTop("Edit", m::back) {
            Button("Save and copy", Modifier.padding(end = 8.dp).widthIn(max = 180.dp), enabled = new.text != old && new.text.isNotBlank()) { m.save(new.text) }
        }
        BasicTextField(
            new,
            { new = it },
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = EDGE, vertical = 8.dp).focusRequester(focus).semantics { contentDescription = "Text of the clip" },
            textStyle = style(Size.list, k.text),
            cursorBrush = SolidColor(k.accent),
        )
    }
}
