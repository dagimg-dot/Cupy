package dev.cupy.preview

import dev.cupy.app.ui.Look
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box as Room
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.cupy.app.history.Clip
import dev.cupy.app.history.History
import dev.cupy.app.screens.Cupy
import dev.cupy.app.screens.Panel
import dev.cupy.app.screens.Slide
import dev.cupy.app.state.Model
import dev.cupy.app.state.Settings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.io.File
import java.time.Instant
import java.time.ZoneId
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.coroutines.CoroutineContext

private object Screen : CoroutineDispatcher() {
    override fun dispatch(context: CoroutineContext, block: Runnable) = SwingUtilities.invokeLater(block)
}

/** Saturday 26 December 2026, 10:00 in UTC. */
const val NOW = 1_798_279_200_000

/** The app, or the panel over some other app, on a made-up phone. */
class Phone(val ui: DesktopComposeUiTest, val model: Model, val history: History, val computer: Computer, val around: Around, val slide: Slide, val box: Box) {
    var aways = 0

    fun settle() = repeat(4) {
        SwingUtilities.invokeAndWait {}
        ui.waitForIdle()
    }

    fun shot(name: String) {
        settle()
        val folder = File(System.getProperty("cupy.shots")).apply { mkdirs() }
        ImageIO.write(ui.captureToImage().toAwtImage(), "png", File(folder, "$name.png"))
    }

    fun ui(what: () -> Unit) {
        ui.runOnUiThread(what)
        settle()
    }

    val texts get() = history.clips.value.orEmpty().map { it.text ?: it.image }
}

fun phone(
    clips: List<Clip> = emptyList(),
    settings: Settings = Settings(),
    panel: Boolean = false,
    dark: Boolean = true,
    // Slow without a graphics chip.
    blurs: Boolean = false,
    width: Int = 384,
    height: Int = 800,
    fontScale: Float = 1f,
    keyboard: Dp = 0.dp,
    over: @Composable () -> Unit = {},
    then: Phone.() -> Unit,
) {
    val density = 2f
    val scope = CoroutineScope(SupervisorJob() + Screen)
    var clock = NOW
    val box = Box(clips)
    val history = History(box, Screen) { clock++ }

    try {
        runDesktopComposeUiTest((width * density).toInt(), (height * density).toInt()) {
            val computer = Computer(dark, blurs)
            computer.keyboard = keyboard
            val around = Around(settings)
            lateinit var model: Model
            lateinit var phone: Phone
            val slide = Slide { phone.aways++ }
            runOnUiThread { model = Model(history, scope, around) { Instant.ofEpochMilli(NOW).atZone(ZoneId.systemDefault()).toLocalDate() } }
            phone = Phone(this, model, history, computer, around, slide, box)
            runBlocking { history.open() }

            setContent {
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                    if (panel) Room(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xffdfe7ef), Color(0xffb9c7d6))))) {
                        Panel(model, computer, slide) { slide.open = false }
                    } else Room(Modifier.fillMaxSize()) {
                        Cupy(model, computer)
                        Look(computer, model.settings, over)
                        Room(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(computer.keyboard).background(Color(0xff3a3a3c)))
                    }
                }
            }

            phone.settle()
            phone.then()
        }
    } finally {
        scope.cancel()
    }
}

private const val MINUTE = 60_000L
private const val DAY = 24 * 60 * MINUTE

/** A day like most. */
val usual = listOf(
    Clip(1, "1000 2345 6789", at = NOW - 9 * DAY, pinned = true, from = "cn.tydic.ethiopay"),
    Clip(2, "Bole, behind Edna Mall, third floor. Ring twice.", at = NOW - 3 * DAY, pinned = true, from = "org.telegram.messenger"),
    Clip(3, "https://developer.android.com/develop/ui/views/touch-and-input/copy-paste", at = NOW - 2 * MINUTE, from = "com.android.chrome"),
    Clip(4, image = "sunset.jpg", bytes = 2_000_000, at = NOW - 14 * MINUTE, from = "com.google.android.apps.photos"),
    Clip(5, "correct horse battery staple", at = NOW - 31 * MINUTE, secret = true, from = "com.x8bit.bitwarden"),
    Clip(6, "ሰላም፣ ነገ ጠዋት 3 ሰዓት ላይ እንገናኝ", at = NOW - 55 * MINUTE, from = "org.telegram.messenger"),
    Clip(7, "  fun main() {\n      println(\"hello\")\n  }\n  // and then a good deal more\n  // than three lines", at = NOW - 90 * MINUTE, from = "com.github.android"),
    Clip(8, "482913", at = NOW - DAY, from = "com.google.android.apps.messaging"),
    Clip(9, "Meeting moved to Thursday. Bring the printed contract and the two signed copies, and tell Sara that the room is on the second floor this time.", at = NOW - DAY - 40 * MINUTE, from = "com.google.android.gm"),
    Clip(10, "zig build install -Doptimize=safe --prefix ~/.local", at = NOW - 5 * DAY, from = "com.termux"),
    Clip(11, "dev@example.com", at = NOW - 400 * DAY),
)
