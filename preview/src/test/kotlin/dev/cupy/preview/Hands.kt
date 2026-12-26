package dev.cupy.preview

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performTextClearance
import dev.cupy.app.history.editable
import dev.cupy.app.screens.Splash
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import dev.cupy.app.state.Ink
import dev.cupy.app.state.Extent
import dev.cupy.app.state.Edge
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import dev.cupy.app.history.Clip
import dev.cupy.app.state.Opacity
import dev.cupy.app.state.Page
import dev.cupy.app.state.Settings
import dev.cupy.app.state.Tab
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.swing.SwingUtilities

/** What a person does with their hands, through to what is kept after it. */
class Hands {
    private fun Phone.tap(words: String) {
        ui.onNodeWithText(words).performClick()
        settle()
    }

    private fun Phone.press(label: String) {
        ui.onNodeWithContentDescription(label).performClick()
        settle()
    }

    private fun Phone.hold(words: String) {
        ui.onNodeWithText(words).performTouchInput { longClick() }
        settle()
    }

    private fun clips(vararg words: String) = words.mapIndexed { i, it -> Clip(i + 1L, it, at = NOW - 1000 * (i + 1)) }

    private val many = List(40) { Clip(it + 1L, "clip $it", at = NOW - 1000 * (it + 1)) }

    @Test
    fun `a tap copies and brings it to the top`() = phone(clips("one", "two")) {
        tap("two")
        assertEquals("two", around.copied?.text)
        assertEquals(listOf("two", "one"), texts)
        assertNull(model.notice)

        around.tellsOfCopies = false
        tap("one")
        ui.onNodeWithText("Copied").assertIsDisplayed()
    }

    @Test
    fun `what can't be copied says why`() = phone(clips("one") + Clip(2, image = "x.png", at = NOW - 9000)) {
        around.canCopy = false
        press("Image")
        ui.onNodeWithText("This image is no longer there.").assertIsDisplayed()
        tap("one")
        ui.onNodeWithText("This is too long to copy.").assertIsDisplayed()
    }

    @Test
    fun `swiped right it is pinned, and again it isn't`() = phone(clips("one", "two")) {
        ui.onNodeWithText("two").performTouchInput { swipeRight() }
        settle()
        assertEquals(listOf("two", "one"), texts)
        ui.onNodeWithText("Pinned").assertIsDisplayed()

        ui.onNodeWithText("two").performTouchInput { swipeRight() }
        settle()
        assertEquals(listOf("one", "two"), texts)
    }

    @Test
    fun `swiped left it is deleted, and undone`() = phone(clips("one", "two")) {
        ui.onNodeWithText("one").performTouchInput { swipeLeft() }
        settle()
        assertEquals(listOf("two"), texts)

        tap("Undo")
        assertEquals(listOf("one", "two"), texts)
    }

    @Test
    fun `a small slip does nothing`() = phone(clips("one")) {
        ui.onNodeWithText("one").performTouchInput { swipeRight(startX = centerX, endX = centerX + 60, durationMillis = 600) }
        settle()
        assertFalse(history.clips.value!!.single().pinned)
        assertNull(around.copied)
    }

    @Test
    fun `held, it offers to pin and delete, and a tap elsewhere only puts that away`() = phone(clips("one", "two")) {
        hold("one")
        tap("two")
        assertNull(around.copied)
        assertEquals(0, ui.onAllNodesWithContentDescription("Delete").fetchSemanticsNodes().size)

        // Its card stays as tall as it was, or others would change places.
        val height = ui.onNodeWithText("one").fetchSemanticsNode().size.height
        hold("one")
        assertEquals(height, ui.onNodeWithText("one").fetchSemanticsNode().size.height)
        press("Delete")
        assertEquals(listOf("two"), texts)
    }

    @Test
    fun `a text is edited, kept and copied`() = phone(clips("one", "two")) {
        hold("two")
        press("Edit")
        ui.onNodeWithText("Save and copy").assertIsNotEnabled()

        ui.onNodeWithContentDescription("Text of the clip").performTextInput(" more")
        tap("Save and copy")
        assertEquals(listOf("two more", "one"), texts)
        assertEquals("two more", around.copied?.text)
        assertTrue(model.pages.isEmpty())
    }

    @Test
    fun `when the phone is full, the edited words stay on the page`() = phone(clips("one")) {
        hold("one")
        press("Edit")
        ui.onNodeWithContentDescription("Text of the clip").performTextInput(" more")
        box.full = true
        tap("Save and copy")
        ui.onNodeWithText("This couldn't be saved.").assertIsDisplayed()
        ui.onNodeWithText("one more").assertIsDisplayed()
        assertNull(around.copied)

        box.full = false
        tap("Save and copy")
        assertEquals(listOf("one more"), texts)
        assertTrue(model.pages.isEmpty())
    }

    @Test
    fun `back from editing changes nothing, and no words can't be saved`() = phone(clips("one")) {
        hold("one")
        press("Edit")
        ui.onNodeWithContentDescription("Text of the clip").performTextClearance()
        ui.onNodeWithText("Save and copy").assertIsNotEnabled()
        press("Back")
        assertEquals(listOf("one"), texts)
        assertNull(around.copied)
    }

    @Test
    fun `from the panel, a text is edited in the app`() = phone(clips("one"), panel = true) {
        ui { model.open(Page.Themes); slide.open = true }
        hold("one")
        press("Edit")
        assertFalse(slide.open)
        assertEquals(listOf(Page.Edit), model.pages.toList())
        assertEquals("one", model.editing?.text)
    }

    @Test
    fun `an image, a secret and a very long text have no edit`() =
        phone(listOf(Clip(1, "hunter2", at = NOW, secret = true), Clip(2, image = "x.png", at = NOW - 1), Clip(3, "a ".repeat(10_001), at = NOW - 2))) {
            assertTrue(history.clips.value!!.none { it.editable })
            press("Show")
            hold("hunter2")
            ui.onNodeWithContentDescription("Delete").assertIsDisplayed()
            assertEquals(0, ui.onAllNodesWithContentDescription("Edit").fetchSemanticsNodes().size)
        }

    @Test
    fun `all of it can be done by voice`() = phone(clips("one", "two")) {
        val row = ui.onNode(hasText("two") and hasClickAction()).fetchSemanticsNode()
        ui { row.config[SemanticsActions.CustomActions].first { it.label == "Pin" }.action() }
        assertEquals(listOf("two", "one"), texts)
    }

    @Test
    fun `a secret is hidden until it is asked for`() = phone(listOf(Clip(1, "hunter2", at = NOW, secret = true))) {
        assertEquals(0, ui.onAllNodesWithText("hunter2").fetchSemanticsNodes().size)
        press("Show")
        ui.onNodeWithText("hunter2").assertIsDisplayed()
        press("Hide")
        assertEquals(0, ui.onAllNodesWithText("hunter2").fetchSemanticsNodes().size)
    }

    @Test
    fun `finds, and says when there is nothing`() = phone(usual) {
        press("Search")
        ui.onNodeWithContentDescription("Search clips").performTextInput("ሰላም")
        settle()
        tap("ሰላም፣ ነገ ጠዋት 3 ሰዓት ላይ እንገናኝ")
        assertEquals(6L, around.copied?.id)

        ui.onNodeWithContentDescription("Search clips").performTextInput("xyz")
        settle()
        ui.onNodeWithText("No clip has that.").assertIsDisplayed()
        press("Back")
        assertTrue(model.pages.isEmpty())
    }

    @Test
    fun `clears all but the pinned, then everything, and undoes it`() = phone(usual) {
        ui { model.go(Tab.Settings) }
        tap("Clear history")
        tap("All but the pinned")
        assertEquals(2, texts.size)
        assertFalse(around.cleared)
        assertFalse(model.clearing)
        tap("Undo")
        assertEquals(usual.size, texts.size)

        tap("Clear history")
        tap("Everything")
        assertEquals(0, texts.size)
        assertTrue(around.cleared)
        ui.onNodeWithText("11 clips deleted").assertIsDisplayed()
    }

    @Test
    fun `the first thing said is how to begin`() = phone {
        ui { model.allowed = false }
        tap("Open accessibility settings")
        assertEquals(1, around.asked)
        ui { model.allowed = true }
        ui.onNodeWithText("Nothing copied yet.").assertIsDisplayed()
    }

    @Test
    fun `both permissions are in the settings, allowed or not`() = phone {
        ui { model.go(Tab.Settings) }
        assertEquals(2, ui.onAllNodesWithText("On").fetchSemanticsNodes().size)
        tap("Display over other apps")
        assertTrue(around.askedToFloat)

        ui { model.allowed = false }
        ui.onNodeWithText("Off").assertIsDisplayed()
        tap("Accessibility")
        assertEquals(1, around.asked)
    }

    @Test
    fun `switched off, it says so`() = phone(clips("one")) {
        ui { model.go(Tab.Settings) }
        tap("Save what I copy")
        assertFalse(Settings.read(around.saved).save)
        ui { model.go(Tab.Clips) }
        tap("New copies aren't being saved.")
        assertEquals(Tab.Settings, model.tab)
    }

    @Test
    fun `at the top, a new copy is seen at once`() = phone(many) {
        runBlocking { history.addText("brand new") }
        settle()
        ui.onNodeWithText("brand new").assertIsDisplayed()
    }

    @Test
    fun `the bar gets out of the way`() = phone(many) {
        ui.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.3f) }
        settle()
        press("Pages")
        tap("Settings")
        assertEquals(Tab.Settings, model.tab)
    }

    // The panel.

    private fun Phone.pull(vararg by: Float) = ui {
        slide.grab()
        for (step in by) slide.pull(step)
    }

    @Test
    fun `the panel follows the finger, and opens past a third`() = phone(usual, panel = true) {
        pull(slide.wide * 0.25f)
        assertEquals(0.25f, slide.at.value, 0.01f)
        ui { slide.let(0f) }
        assertEquals(0f, slide.at.value)
        assertTrue(aways > 0)

        pull(slide.wide * 0.4f)
        ui { slide.let(0f) }
        assertEquals(1f, slide.at.value)
    }

    @Test
    fun `a flick opens it from anywhere, and back`() = phone(usual, panel = true) {
        pull(10f)
        ui { slide.let(2000f) }
        assertEquals(1f, slide.at.value)
        pull(-10f)
        ui { slide.let(-2000f) }
        assertEquals(0f, slide.at.value)
    }

    @Test
    fun `in the panel a tap copies and closes`() = phone(usual, panel = true) {
        ui { slide.open = true }
        tap("1000 2345 6789")
        assertEquals(1L, around.copied?.id)
        assertEquals(0f, slide.at.value)
    }

    @Test
    fun `the panel is swiped away over a clip, and closes beside it`() = phone(usual, panel = true) {
        ui { slide.open = true }
        ui.onNodeWithText("1000 2345 6789").performTouchInput { swipeRight() }
        settle()
        assertFalse(slide.open)
        assertEquals(usual.size, texts.size)
        assertFalse(history.clips.value!!.none { it.pinned })

        ui { slide.open = true }
        ui.onRoot().performTouchInput { click(Offset(40f, 800f)) }
        settle()
        assertFalse(slide.open)
        assertNull(around.copied)
    }

    @Test
    fun `accessibility is turned off in the panel, and on again in Android's settings`() = phone(usual, panel = true) {
        ui { slide.open = true }
        press("Accessibility is on")
        tap("Turn off")
        ui.mainClock.advanceTimeBy(500)
        ui.waitUntil { around.refused }
        assertFalse(slide.open)

        ui { model.allowed = false; slide.times++; slide.open = true }
        press("Accessibility is off")
        assertEquals(1, around.asked)
        assertFalse(slide.open)
    }

    @Test
    fun `it isn't turned off before the handle can stay without it`() = phone(usual, panel = true) {
        ui { model.floats = false; slide.open = true }
        press("Accessibility is on")
        tap("Allow")
        assertTrue(around.askedToFloat)
        assertFalse(around.refused)
    }

    @Test
    fun `on the left, it is swiped away to the left`() = phone(usual, Settings(edge = Edge(left = true)), panel = true) {
        ui { slide.open = true }
        val card = ui.onNodeWithText("1000 2345 6789")
        assertTrue(card.fetchSemanticsNode().boundsInRoot.left < 60f)

        card.performTouchInput { swipeRight() }
        settle()
        assertTrue(slide.open)
        card.performTouchInput { swipeLeft() }
        settle()
        assertFalse(slide.open)
    }

    @Test
    fun `the edge panel is as it was chosen`() = phone {
        ui { model.go(Tab.Settings) }
        tap("Edge panel")
        tap("Left")
        press("Blue")
        ui.onNodeWithText("Low").performScrollTo().performClick()
        ui.onAllNodesWithText("Large")[0].performScrollTo().performClick()
        ui.onAllNodesWithText("Small")[1].performScrollTo().performClick()
        settle()
        assertEquals(Edge(left = true, Extent.Large, Ink.Blue, Extent.Small, Opacity.Low), Settings.read(around.saved).edge)
    }

    @Test
    fun `deleted in the panel, it can be undone there`() = phone(clips("one", "two"), panel = true) {
        ui { slide.open = true }
        hold("one")
        press("Delete")
        assertEquals(listOf("two"), texts)
        tap("Undo")
        assertEquals(listOf("one", "two"), texts)
        assertTrue(slide.open)
    }

    @Test
    fun `back closes what is on top`() = phone(usual) {
        ui { model.open(Page.Themes) }
        ui { model.clearing = true }
        ui { computer.back!!() }
        assertFalse(model.clearing)
        assertEquals(listOf(Page.Themes), model.pages.toList())
        ui { computer.back!!() }
        assertNull(computer.back)
        assertEquals(0, ui.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().size)
    }

    /** Whether the splash is still there after each of these milliseconds. */
    private fun splash(vararg waits: Int, still: Boolean = false, tapped: Boolean = false): List<Boolean> {
        var shown by mutableStateOf(false)
        val seen = mutableListOf<Boolean>()

        phone(usual, over = { if (shown) Splash { shown = false } }) {
            computer.still = still
            ui.mainClock.autoAdvance = false
            ui.runOnUiThread { shown = true }

            for (wait in waits) {
                repeat(wait / 16) {
                    ui.mainClock.advanceTimeByFrame()
                    SwingUtilities.invokeAndWait {}
                }
                seen += shown
                if (tapped) ui.onRoot().performTouchInput { click() }
            }

            assertNull(around.copied)
        }
        return seen
    }

    @Test
    fun `the splash ends by itself, sooner with a tap, and isn't there without animations`() {
        assertEquals(listOf(true, true, false), splash(1000, 1000, 300))
        assertEquals(listOf(true, false), splash(1000, 400, tapped = true))
        assertEquals(listOf(false), splash(100, still = true))
    }
}
