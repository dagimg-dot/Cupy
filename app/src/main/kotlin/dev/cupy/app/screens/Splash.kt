package dev.cupy.app.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.cupy.app.ui.LocalColors
import dev.cupy.app.ui.LocalHost
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** When the logo starts to fade, when it is gone and the app comes, and when the app is all there is, in milliseconds. */
private const val LEAVES = 1800f
private const val LEFT = 1950f
private const val GONE = 2100f

private val RED = Color(0xffff2e1f)
private val ROSE = Color(0xffff6aa9)
private val BOTH = Color(0xff990b0c)

/** On the theme's page a pill copies itself, the two lean into a heart, and the name comes. Then it fades into the app. A tap goes to the fading. */
@Composable
fun Splash(done: () -> Unit) {
    val host = LocalHost.current
    var t by remember { mutableFloatStateOf(0f) }
    val skip = host.still() || host.touchedBySpeech()

    LaunchedEffect(skip) {
        var last = withFrameMillis { it }

        while (!skip && t < GONE) withFrameMillis {
            // The first frames can be slow, and nothing of it should be missed for that.
            t += (it - last).coerceAtMost(50)
            last = it
        }

        done()
    }

    SplashAt({ t }, Modifier.pointerInput(Unit) { detectTapGestures { t = t.coerceAtLeast(LEAVES) } })
}

/** All of it at one moment, so it can be looked at standing still. */
@Composable
fun SplashAt(at: () -> Float, modifier: Modifier = Modifier) {
    val k = LocalColors.current

    Box(modifier.fillMaxSize().graphicsLayer { alpha = 1 - part(at(), LEFT, GONE) }.background(k.page)) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1 - part(at(), LEAVES, LEFT) }) {
            // Drawn in the 108 units of an icon, as large as Android's own splash has it.
            val unit = 288.dp.toPx() / 108
            translate(center.x - 54 * unit, center.y - 54 * unit) {
                scale(unit, Offset.Zero) {
                    mark(at())
                    name(part(at(), 1000f, 1600f), k.text)
                }
            }
        }
    }
}

private fun DrawScope.mark(t: Float) {
    val lean = spring(t - 300, 520f, 0.42f)
    val size = between(0.55f, 1f, spring(t, 380f, 0.35f)) * (1 + 0.09f * sin(PI.toFloat() * part(t, 760f, 960f)))
    val seen = part(t, 0f, 70f)
    val foot = between(65f, 62f, lean)
    val left = pill(foot, -45 * lean)
    val right = pill(foot, 45 * lean)

    scale(size, Offset(54f, 54f)) {
        drawPath(right, ROSE, seen)
        drawPath(left, RED, seen)
        drawPath(Path.combine(PathOperation.Intersect, left, right), BOTH, (lean * 1.4f).coerceIn(0f, 1f))
    }
}

/** Stands on its foot, and turns around it. */
private fun pill(foot: Float, turned: Float) = Path().apply {
    addRoundRect(RoundRect(Rect(-12f, -35f, 12f, 12f), CornerRadius(12f)))
    transform(Matrix().apply {
        translate(54f, foot)
        rotateZ(turned)
    })
}

private val letters = listOf(
    "M32,0H16A16,16,0,0,0,16,32H32",
    "M49,0V16A16,16,0,0,0,81,16V0",
    "M100,0V48M100,16A16,16,0,1,1,132,16A16,16,0,1,1,100,16",
    "M150,0V16A16,16,0,0,0,182,16M182,0V32A16,16,0,0,1,166,48H159",
).map { PathParser().parsePathString(it).toPath() }

private val thick = Stroke(12f, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.name(shown: Float, color: Color) = letters.forEachIndexed { i, letter ->
    val there = 1 - (1 - (shown * 1.6f - i * 0.15f).coerceIn(0f, 1f)).pow(4)

    translate(54 - 182 * 0.36f / 2, 100 + 9 * (1 - there)) {
        scale(0.36f, Offset.Zero) { drawPath(letter, color, there, thick) }
    }
}

private fun between(a: Float, b: Float, t: Float) = a + (b - a) * t

private fun part(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

/** Where a spring let go at 0 is on its way to 1. It swings once in `period`, and the more it bounces, the longer. */
private fun spring(t: Float, period: Float, bounce: Float): Float {
    if (t <= 0) return 0f

    val speed = 2 * PI.toFloat() / period
    val drag = 1 - bounce
    val swing = speed * sqrt(1 - drag * drag)
    return 1 - exp(-drag * speed * t) * (cos(swing * t) + drag * speed / swing * sin(swing * t))
}
