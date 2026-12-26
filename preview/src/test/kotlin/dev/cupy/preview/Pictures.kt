package dev.cupy.preview

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.cupy.app.screens.SplashAt
import dev.cupy.app.state.Ink
import dev.cupy.app.state.Extent
import dev.cupy.app.state.Edge
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import dev.cupy.app.history.Clip
import dev.cupy.app.state.Opacity
import dev.cupy.app.state.Page
import dev.cupy.app.state.Settings
import dev.cupy.app.state.Tab
import org.junit.Test

/** Pictures of every screen, in build/shots, for somebody to look at. */
class Pictures {
    @Test
    fun app() {
        for (dark in listOf(true, false)) phone(usual, dark = dark, blurs = true) {
            val look = if (dark) "dark" else "light"
            shot("clips-$look")
            ui { model.go(Tab.Settings) }
            shot("settings-$look")
        }
    }

    @Test
    fun panel() {
        for (dark in listOf(true, false)) phone(usual, dark = dark, panel = true) {
            val look = if (dark) "dark" else "light"
            ui { slide.open = true }
            shot("panel-$look")
            ui.onNodeWithText("Bole, behind Edna Mall, third floor. Ring twice.").performTouchInput { longClick() }
            shot("panel-held-$look")
            ui { slide.grab(); slide.pull(-slide.wide * 0.5f) }
            shot("panel-pulled-$look")
        }
    }

    @Test
    fun access() {
        for (floats in listOf(true, false)) phone(usual, panel = true) {
            ui { model.floats = floats; slide.open = true }
            ui.onNodeWithContentDescription("Accessibility is on").performClick()
            shot(if (floats) "access-on" else "access-float")
        }
        for (dark in listOf(true, false)) phone(usual, dark = dark, panel = true) {
            ui { model.allowed = false; slide.open = true }
            shot("access-off-${if (dark) "dark" else "light"}")
        }
    }

    @Test
    fun edges() {
        for (dark in listOf(true, false)) phone(usual, dark = dark) {
            ui { model.open(Page.Edge) }
            shot("edge-${if (dark) "dark" else "light"}")
        }

        phone(usual, Settings(edge = Edge(color = Ink.Black))) {
            ui { model.open(Page.Edge) }
            shot("edge-black")
        }

        phone(usual, Settings(edge = Edge(color = Ink.Orange, opacity = Opacity.Low))) {
            ui { model.open(Page.Edge) }
            ui.onNodeWithText("Handle opacity").performScrollTo()
            shot("edge-low")
        }

        val left = Settings(edge = Edge(left = true, Extent.Large, Ink.Orange, Extent.Large))
        phone(usual, left) {
            ui { model.open(Page.Edge) }
            shot("edge-left")
        }
        phone(usual, left, panel = true, width = 411, height = 911) {
            ui { slide.open = true }
            shot("panel-left-large")
        }
        phone(usual, Settings(edge = Edge(panel = Extent.Small)), panel = true) {
            ui { slide.open = true }
            shot("panel-small-size")
        }
    }

    @Test
    fun splash() {
        for (t in listOf(150, 420, 800, 1300, 1700, 1880, 2030)) phone(usual, over = { SplashAt({ t.toFloat() }) }) { shot("splash-$t") }
        for (theme in listOf("graphite-light", "gruvbox-light")) phone(usual, Settings(lightTheme = theme), dark = false, over = { SplashAt({ 1700f }) }) { shot("splash-$theme") }
        for (theme in listOf("dracula", "solarized-dark")) phone(usual, Settings(darkTheme = theme), over = { SplashAt({ 1700f }) }) { shot("splash-$theme") }
    }

    @Test
    fun others() = phone(usual) {
        ui { model.clearing = true }
        shot("clear")
        ui { model.clearing = false; model.delete(usual[2]) }
        shot("deleted")
        ui { model.open(Page.Themes) }
        shot("themes")
    }

    @Test
    fun trouble() = phone(listOf(Clip(1, image = "broken", at = NOW), Clip(2, "A clip", at = NOW - 1, from = "gone"))) {
        ui { model.allowed = false; model.floats = false }
        shot("not-allowed")
        ui { model.go(Tab.Settings) }
        shot("not-allowed-settings")
    }

    @Test
    fun beginning() = phone {
        shot("empty")
        ui { model.allowed = false }
        shot("start")
    }

    @Test
    fun emptyPanel() = phone(panel = true) {
        ui { slide.open = true }
        shot("panel-empty")
    }

    @Test
    fun searching() = phone(usual, keyboard = 290.dp) {
        ui { model.open(Page.Search); model.search = "on" }
        shot("search")
    }

    @Test
    fun editing() {
        for (dark in listOf(true, false)) phone(usual, dark = dark, keyboard = 290.dp) {
            ui { model.edit(usual[8]) }
            shot("edit-${if (dark) "dark" else "light"}")
        }
        phone(usual, width = 360, height = 640, fontScale = 1.6f, keyboard = 290.dp) {
            ui { model.edit(usual[8]) }
            shot("edit-small")
        }
        phone(usual) {
            ui.onNodeWithText("Bole, behind Edna Mall, third floor. Ring twice.").performTouchInput { longClick() }
            shot("clips-held")
        }
    }

    @Test
    fun small() {
        phone(usual, Settings(lightTheme = "gruvbox-light"), dark = false, width = 360, height = 640, fontScale = 1.6f) {
            shot("small-clips")
            ui { model.go(Tab.Settings) }
            shot("small-settings")
        }
        phone(usual, panel = true, width = 360, height = 640, fontScale = 1.6f) {
            ui { slide.open = true }
            shot("small-panel")
        }
    }
}
