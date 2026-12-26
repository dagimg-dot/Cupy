package dev.cupy.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.cupy.app.state.Appearance
import dev.cupy.app.state.Settings
import org.json.JSONArray
import org.json.JSONObject

/** A theme's colours. `themes.json` is made by doto, which works them out from each theme's palette. */
data class Colors(
    val dark: Boolean,
    val page: Color,
    val panel: Color,
    val text: Color,
    val secondary: Color,
    val tertiary: Color,
    val separator: Color,
    val border: Color,
    val hover: Color,
    val stripe: Color,
    val accent: Color,
    val accentText: Color,
    val danger: Color,
)

/** Compose's own `lerp` goes through another colour space. */
fun mix(a: Color, b: Color, t: Float) = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t,
)

class Theme(val id: String, val name: String, val colors: Colors)

/** Every theme, Graphite first and then by name, as doto shows them. */
fun readThemes(json: String): List<Theme> = JSONArray(json)
    .let { all -> List(all.length()) { all.getJSONObject(it).theme() } }
    .sortedWith(compareBy({ !it.id.startsWith("graphite-") }, { it.name.lowercase() }))

private fun JSONObject.theme(): Theme {
    val color = { role: String -> Color(getString(role).toLong(16)) }

    return Theme(
        id = getString("id"),
        name = getString("name"),
        colors = Colors(
            dark = getBoolean("dark"),
            page = color("page"),
            panel = color("panel"),
            text = color("text"),
            secondary = color("secondary"),
            tertiary = color("tertiary"),
            separator = color("separator"),
            border = color("border"),
            hover = color("hover"),
            stripe = color("stripe"),
            accent = color("accent"),
            accentText = color("accentText"),
            danger = color("danger"),
        ),
    )
}

/** What the screens need from what they run on: a phone, or a computer that draws them for a look. */
interface Host {
    val font: FontFamily
    val themes: List<Theme>

    /** Whether it can blur what is behind the bar without slowing down. */
    val blurs: Boolean

    @Composable
    fun systemIsDark(): Boolean

    /** TalkBack is on: nothing may slip away while the page is read. */
    @Composable
    fun touchedBySpeech(): Boolean

    @Composable
    fun statusBar(): WindowInsets

    @Composable
    fun navigationBar(): WindowInsets

    /** The keyboard, or the navigation bar while it is away. */
    @Composable
    fun keyboard(): WindowInsets

    @Composable
    fun OnBack(enabled: Boolean, then: () -> Unit)

    /** The animations are turned off in the phone's settings. */
    @Composable
    fun still(): Boolean

    /** An image by its name, its shorter side about this many pixels. Null when it can't be shown. */
    suspend fun picture(name: String, side: Int): ImageBitmap?

    /** An app by its id. Null when it is no longer on the phone. */
    suspend fun source(id: String): Source?
}

class Source(val name: String, val icon: ImageBitmap)

val LocalHost = staticCompositionLocalOf<Host> { error("no host") }
val LocalColors = staticCompositionLocalOf<Colors> { error("no theme") }
val LocalStill = staticCompositionLocalOf { false }

/** Sizes of words. */
object Size {
    val small = 13.sp
    val control = 14.sp
    val list = 16.sp
    val large = 18.sp
    val page = 28.sp
}

object Radius {
    val small = 6.dp
    val control = 12.dp
    val card = 16.dp
    val sheet = 24.dp
}

val EDGE = 20.dp

/** Cards stand a little further out, so that the words in them are near the edge of the title. */
val CARDS = 16.dp

val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

fun Host.colors(settings: Settings, dark: Boolean): Colors {
    val id = if (dark) settings.darkTheme else settings.lightTheme
    return (themes.find { it.id == id } ?: themes.first { it.colors.dark == dark }).colors
}

@Composable
fun Host.isDark(settings: Settings) = when (settings.appearance) {
    Appearance.System -> systemIsDark()
    Appearance.Light -> false
    Appearance.Dark -> true
}

@Composable
fun Look(host: Host, settings: Settings, content: @Composable () -> Unit) {
    val dark = host.isDark(settings)
    val colors = remember(settings, dark) { host.colors(settings, dark) }

    CompositionLocalProvider(
        LocalHost provides host,
        LocalColors provides colors,
        LocalStill provides host.still(),
        content = content,
    )
}

@Composable
fun style(size: TextUnit, color: Color, weight: FontWeight = FontWeight.Normal) =
    TextStyle(color = color, fontSize = size, lineHeight = size * 1.35f, fontWeight = weight, fontFamily = LocalHost.current.font)

@Composable
fun Text(
    words: String,
    modifier: Modifier = Modifier,
    size: TextUnit = Size.list,
    color: Color = LocalColors.current.text,
    weight: FontWeight = FontWeight.Normal,
    lines: Int = Int.MAX_VALUE,
    align: TextAlign = TextAlign.Start,
) {
    BasicText(
        text = words,
        modifier = modifier,
        style = style(size, color, weight).copy(textAlign = align),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}
