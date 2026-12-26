package dev.cupy.preview

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.cupy.app.history.Clip
import dev.cupy.app.history.Shelf
import dev.cupy.app.state.Outside
import dev.cupy.app.state.Settings
import dev.cupy.app.ui.Host
import dev.cupy.app.ui.Source
import dev.cupy.app.ui.Theme
import dev.cupy.app.ui.readThemes
import java.io.File

/** A made-up phone: bars of the usual height, and a keyboard that is only the room it takes. */
class Computer(private val dark: Boolean, override val blurs: Boolean = true) : Host {
    var still = false
    var keyboard by mutableStateOf(0.dp)
    var back: (() -> Unit)? = null

    override val font: FontFamily = Companion.font
    override val themes: List<Theme> = Companion.themes

    @Composable
    override fun systemIsDark() = dark

    @Composable
    override fun touchedBySpeech() = false

    @Composable
    override fun still() = still

    @Composable
    override fun statusBar() = WindowInsets(top = 28.dp)

    @Composable
    override fun navigationBar() = WindowInsets(bottom = NAVIGATION)

    @Composable
    override fun keyboard() = WindowInsets(bottom = maxOf(keyboard, NAVIGATION))

    @Composable
    override fun OnBack(enabled: Boolean, then: () -> Unit) {
        back = then.takeIf { enabled }
    }

    /** A sunset for every image but one that is broken. */
    override suspend fun picture(name: String, side: Int): ImageBitmap? = if (name == "broken") null else ImageBitmap(side * 16 / 9, side).also { image ->
        val paint = Paint().apply { Brush.verticalGradient(listOf(Color(0xff27406b), Color(0xffe58a5b), Color(0xff2b2430)), 0f, side.toFloat()).applyTo(Size(image.width.toFloat(), side.toFloat()), this, 1f) }
        Canvas(image).apply {
            drawRect(0f, 0f, image.width.toFloat(), side.toFloat(), paint)
            drawCircle(Offset(image.width * 0.6f, side * 0.55f), side * 0.12f, Paint().apply { color = Color(0xffffe2b0) })
        }
    }

    /** A plain square in a colour of its own for every app but one that is gone. */
    override suspend fun source(id: String) = if (id == "gone") null else Source(id, ImageBitmap(36, 36).also {
        Canvas(it).drawRoundRect(0f, 0f, 36f, 36f, 10f, 10f, Paint().apply { color = Color.hsl(Math.floorMod(id.hashCode(), 360).toFloat(), 0.5f, 0.5f) })
    })

    companion object {
        val NAVIGATION: Dp = 16.dp

        private val font = FontFamily(listOf(400, 500, 600, 700).map { Font(File(System.getProperty("cupy.fonts"), "$it.ttf"), FontWeight(it)) })
        private val themes by lazy { readThemes(File(System.getProperty("cupy.themes")).readText()) }
    }
}

/** Remembers what the model asked for. */
class Around(settings: Settings) : Outside {
    var saved: String? = settings.write()
    var copied: Clip? = null
    var cleared = false
    var asked = 0
    var refused = false
    var askedToFloat = false
    var canCopy = true
    override var tellsOfCopies = true

    override fun loadSettings() = saved

    override fun saveSettings(text: String) {
        saved = text
    }

    override fun copy(clip: Clip): Boolean {
        if (canCopy) copied = clip
        return canCopy
    }

    override fun clearClipboard() {
        cleared = true
    }

    override fun openAccess() {
        asked++
    }

    override fun refuseAccess() {
        refused = true
    }

    override fun openFloating() {
        askedToFloat = true
    }
}

/** A shelf that forgets when it is gone, and can be full. */
class Box(start: List<Clip> = emptyList()) : Shelf {
    val rows = start.associateBy(Clip::id).toMutableMap()
    val images = start.mapNotNull(Clip::image).toMutableSet()
    var full = false

    override fun load() = rows.values.toList()

    override fun write(changed: List<Clip>, removed: List<Clip>) {
        if (full) throw java.io.IOException("full")
        removed.forEach { rows -= it.id }
        changed.forEach { rows[it.id] = it }
    }

    override fun dropImages(names: List<String>) {
        images -= names.toSet()
    }

    override fun keepImages(names: Set<String>) {
        images.retainAll(names)
    }
}
