package dev.cupy.preview

import dev.cupy.app.state.Opacity
import org.json.JSONArray
import java.io.File
import dev.cupy.app.history.Body
import dev.cupy.app.history.Clip
import dev.cupy.app.history.Heard
import dev.cupy.app.history.History
import dev.cupy.app.history.LONGEST
import dev.cupy.app.history.Line
import dev.cupy.app.history.bodyOf
import dev.cupy.app.history.isCopy
import dev.cupy.app.history.lines
import dev.cupy.app.history.with
import dev.cupy.app.state.Appearance
import dev.cupy.app.state.Edge
import dev.cupy.app.state.Extent
import dev.cupy.app.state.Ink
import dev.cupy.app.state.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/** What is kept and what isn't, without a screen. */
class Rules {
    private var clock = 1000L

    private fun history(box: Box = Box(), most: History.Limits = History.Limits()) = History(box, Dispatchers.Unconfined, most) { clock++ }

    private val History.now get() = clips.value.orEmpty()
    private val History.texts get() = now.map { it.text ?: it.image }

    @Test
    fun `the newest is first, and the pinned are above it`() = runBlocking {
        val h = history()
        for (word in listOf("one", "two", "three")) h.addText(word)
        assertEquals(listOf("three", "two", "one"), h.texts)

        h.pin(h.now.last().id, true)
        assertEquals(listOf("one", "three", "two"), h.texts)
    }

    @Test
    fun `copied twice is one clip, moved up, and still pinned and hidden`() = runBlocking {
        val h = history()
        h.addText("one", secret = true, from = "Bank")
        h.addText("two")
        val id = h.now.last().id
        h.addText("one")
        assertEquals(listOf("one", "two"), h.texts)
        assertEquals(id, h.now.first().id)
        assertTrue(h.now.first().secret)
        assertEquals("Bank", h.now.first().from)

        h.pin(id, true)
        h.addText("one")
        assertTrue(h.now.first().pinned)
    }

    @Test
    fun `blank and endless texts are left alone`() = runBlocking {
        val h = history()
        h.addText("  \n ")
        h.addText("a".repeat(LONGEST + 1))
        assertEquals(emptyList<String>(), h.texts)
        h.addText("a".repeat(LONGEST))
        assertEquals(1, h.now.size)
    }

    @Test
    fun `too many, and the oldest that isn't pinned goes`() = runBlocking {
        val box = Box()
        val h = history(box, History.Limits(clips = 3))
        h.addText("one")
        h.pin(h.now.first().id, true)
        for (word in listOf("two", "three", "four")) h.addText(word)
        assertEquals(listOf("one", "four", "three"), h.texts)
        assertEquals(setOf("one", "three", "four"), box.rows.values.map { it.text }.toSet())
    }

    @Test
    fun `too much text or too many bytes, and the oldest goes with its image`() = runBlocking {
        val box = Box()
        val h = history(box, History.Limits(letters = 10, bytes = 100))
        h.addText("aaaaaa")
        h.addText("bbbbbb")
        assertEquals(listOf("bbbbbb"), h.texts)

        box.images += listOf("x.png", "y.png", "z.png")
        h.addImage("x.png", 60)
        h.addImage("y.png", 60)
        assertFalse("x.png" in box.images)

        // One that is too much by itself is still what was just copied.
        h.addImage("z.png", 500)
        assertEquals(listOf("z.png"), h.texts)
        assertEquals(setOf("z.png"), box.images)
    }

    @Test
    fun `deleted, its image waits for the undo`() = runBlocking {
        val box = Box()
        val h = history(box)
        h.open()
        box.images += "x.png"
        h.addImage("x.png", 10)

        val gone = h.delete { true }
        assertEquals(emptyList<String>(), h.texts)
        assertTrue("x.png" in box.images)
        h.restore(gone)
        h.forget()
        assertEquals(gone, h.now)
        assertTrue("x.png" in box.images)

        h.delete { true }
        h.forget()
        assertFalse("x.png" in box.images)
    }

    @Test
    fun `copied again before the undo, it is there once`() = runBlocking {
        val h = history()
        h.addText("one")
        val gone = h.delete { true }
        h.addText("one")
        h.restore(gone)
        assertEquals(listOf("one"), h.texts)
    }

    @Test
    fun `edited, it has the new words, is at the top, and stays pinned`() = runBlocking {
        val box = Box()
        val h = history(box)
        for (word in listOf("one", "two", "three")) h.addText(word)
        val one = h.now.last()

        assertEquals(one.id, h.edit(one, "ONE")!!.id)
        assertEquals(listOf("ONE", "three", "two"), h.texts)
        assertEquals("ONE", box.rows[one.id]?.text)

        for (text in listOf(" \n", "a".repeat(LONGEST + 1))) assertEquals(null, h.edit(one, text))
        assertEquals(listOf("ONE", "three", "two"), h.texts)

        // Pinned while it was being edited.
        h.pin(one.id, true)
        assertTrue(h.edit(one, "1")!!.pinned)
    }

    @Test
    fun `edited into the words of another, the two are one`() = runBlocking {
        val box = Box()
        val h = history(box)
        h.addText("one", secret = true)
        h.pin(h.now.single().id, true)
        h.addText("two")

        val edited = h.edit(h.now.last(), "one")!!
        assertEquals(listOf(edited), h.now)
        assertEquals(setOf(edited.id), box.rows.keys)
        assertTrue(edited.pinned && edited.secret)
    }

    @Test
    fun `deleted while it is edited, both can be there`() = runBlocking {
        val h = history()
        h.addText("one")
        val gone = h.delete { true }
        h.edit(gone.single(), "two")
        h.restore(gone)
        assertEquals(listOf("two", "one"), h.texts)
        assertEquals(2, h.now.map { it.id }.toSet().size)
    }

    @Test
    fun `an id is never used twice`() = runBlocking {
        val h = history()
        h.addText("one")
        val gone = h.delete { true }
        clock = 0
        h.addText("two")
        h.restore(gone)
        assertEquals(2, h.now.map { it.id }.toSet().size)
    }

    @Test
    fun `what can't be saved isn't shown as saved`() = runBlocking {
        val box = Box()
        val h = history(box)
        h.addText("one")
        box.full = true
        assertTrue(runCatching { h.addText("two") }.isFailure)
        assertEquals(listOf("one"), h.texts)

        box.full = false
        h.addText("three")
        assertEquals(listOf("three", "one"), h.texts)
    }

    @Test
    fun `read again after a restart, without what was left behind`() = runBlocking {
        val box = Box(listOf(Clip(1, "old", at = 5), Clip(2, image = "x.png", bytes = 1, at = 9), Clip(3, "kept", at = 1, pinned = true))).apply { images += "stray.part" }
        val h = history(box)
        h.open()
        assertEquals(listOf("kept", "x.png", "old"), h.texts)
        assertEquals(setOf("x.png"), box.images)
    }

    @Test
    fun `search never finds a secret`() {
        val clips = listOf(Clip(1, "My Password 100%", at = 1), Clip(2, "password", at = 2, secret = true), Clip(3, image = "x.png", at = 3))
        assertEquals(listOf(1L), clips.with("PASS").map { it.id })
        assertEquals(listOf(1L), clips.with("0%").map { it.id })
        assertEquals(emptyList<Long>(), clips.with("_").map { it.id })
    }

    @Test
    fun `days have headings, and rows don't repeat them`() {
        val at = { text: String -> LocalDateTime.parse(text).toInstant(ZoneOffset.UTC).toEpochMilli() }
        val clips = listOf(
            Clip(1, "p", at = at("2026-12-25T09:00"), pinned = true),
            Clip(2, "a", at = at("2026-12-26T08:05")),
            Clip(3, "b", at = at("2026-12-25T23:59")),
            Clip(4, "c", at = at("2026-12-21T10:00")),
            Clip(5, "d", at = at("2025-01-02T10:00")),
        )
        val drawn = lines(clips, LocalDate.parse("2026-12-26"), ZoneOffset.UTC).map { if (it is Line.Row) it.time else (it as Line.Heading).words.uppercase() }
        assertEquals(listOf("PINNED", "Yesterday 09:00", "TODAY", "08:05", "YESTERDAY", "23:59", "EARLIER", "Mon 21 Dec", "2 Jan 2025"), drawn)
        assertTrue(lines(clips, LocalDate.parse("2026-12-26"), ZoneOffset.UTC, headings = false).none { it is Line.Heading })
    }

    @Test
    fun `knows a copy when it hears one`() {
        fun tap(words: String) = isCopy(Heard.Tap, "app", "Button", listOf(words), setOf("ቅዳ", "ቁረጥ"))
        for (words in listOf("Copy", "COPY", "Cut", "Copy link", " copy text ", "ቅዳ")) assertTrue(words, tap(words))
        for (words in listOf("Copyright 2026", "Paste", "Cute cats", "Send a copy", "Copy this whole sentence because it is not a button at all")) assertFalse(words, tap(words))

        fun said(words: String) = isCopy(Heard.Message, "app", "Toast", listOf(words), emptySet())
        assertTrue(said("Copied to clipboard"))
        assertTrue(said("Link copied"))
        assertFalse(said("Cupy pasted from your clipboard"))
        assertFalse(said("Chrome pasted text you copied"))

        assertTrue(isCopy(Heard.Window, "com.android.systemui", "com.android.systemui.clipboardoverlay.ClipboardOverlayWindow", emptyList(), emptySet()))

        // What a Nothing phone with Android 17 says for the preview, the shade and the volume.
        assertTrue(isCopy(Heard.Window, "com.android.systemui", "android.widget.FrameLayout", emptyList(), emptySet()))
        assertFalse(isCopy(Heard.Window, "com.android.systemui", "android.widget.FrameLayout", listOf("12:55", "12:55", "Hotspot", "4G+"), emptySet()))
        assertFalse(isCopy(Heard.Window, "com.android.systemui", "com.android.systemui.volume.dialog.VolumeDialog", listOf("Sound settings"), emptySet()))

        assertTrue(isCopy(Heard.Window, "com.android.systemui", "android.widget.FrameLayout", listOf("what was copied"), emptySet()))
        assertFalse(isCopy(Heard.Window, "com.some.app", "android.widget.FrameLayout", emptyList(), emptySet()))
        assertFalse(isCopy(Heard.Window, "com.some.clipboard", "ClipboardActivity", emptyList(), emptySet()))

        fun bare(kind: String, lately: Boolean) = isCopy(Heard.Tap, "app", kind, emptyList(), emptySet(), lately)
        assertTrue(bare("android.widget.Button", lately = true))
        assertFalse(bare("android.widget.Button", lately = false))
        assertFalse(bare("android.widget.EditText", lately = true))
    }

    @Test
    fun `a text is drawn as what it is`() {
        for (text in listOf("482913", " 1000 2345 6789 ", "+251 911 234 567", "G-482913")) assertEquals(Body.Number(text.trim()), bodyOf(text))
        for (text in listOf("7", "3 eggs", "call 911", "https://", "see https://example.com", "ሰላም")) assertEquals(Body.Words(text), bodyOf(text))

        assertEquals(Body.Link("example.com", ""), bodyOf("https://www.example.com/"))
        assertEquals(Body.Link("example.com:8080", "/a?b=c#d"), bodyOf("http://example.com:8080/a?b=c#d"))
        // The site is what comes after the @, whatever is made to look like one before it.
        assertEquals(Body.Link("evil.com", "/x"), bodyOf("https://bank.com@evil.com/x"))

        assertEquals(Body.Code("fun main() {\n    go()\n}"), bodyOf("\n  fun main() {\n      go()\n  }\n"))
        assertEquals(Body.Words("Milk,\nbread,\neggs"), bodyOf("Milk,\nbread,\neggs"))
        assertTrue((bodyOf("a".repeat(LONGEST)) as Body.Words).text.length < 1000)
    }

    @Test
    fun `settings come back as they were, and nonsense is ignored`() {
        val chosen = Settings(save = false, appearance = Appearance.Dark, darkTheme = "nord", edge = Edge(left = true, Extent.Large, Ink.Blue, Extent.Small, Opacity.Low))
        assertEquals(chosen, Settings.read(chosen.write()))
        assertEquals(Settings(), Settings.read("{oops"))
        assertEquals(Settings(), Settings.read("""{"edge":{"handle":"Huge","color":7}}"""))
        assertEquals(Settings(), Settings.read("""{"save":true}"""))
        assertEquals(Settings(), Settings.read(null))
    }

    @Test
    fun `Android's splash has the page of every theme`() {
        val styles = File("../app/src/main/res/values-v31/theme.xml").readText()
        val said = Regex("""Splash_(\w+)".*?#(\w{6})<""").findAll(styles).associate { it.groupValues[1] to it.groupValues[2].lowercase() }
        val themes = JSONArray(File("../app/src/main/assets/themes.json").readText())

        assertEquals(List(themes.length()) { themes.getJSONObject(it) }.associate { it.getString("id").replace('-', '_') to it.getString("page").drop(2) }, said)
    }
}
