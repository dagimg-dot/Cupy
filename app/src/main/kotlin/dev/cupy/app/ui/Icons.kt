package dev.cupy.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** doto's line icons on its 24 by 24 grid, and those it has no use for, drawn to match. */
enum class Glyph(private val lines: String) {
    Search(circle(10.5f, 10.5f, 6.5f) + "M15.5,15.5L20,20"),
    Close("M6,6L18,18M18,6L6,18"),
    Back("M19,12H5M11,6L5,12L11,18"),
    Check("M5,12.5L10,17.5L19,7"),
    Edit("M4,20L5,15.5L15.8,4.7A1.7,1.7,0,0,1,18.2,4.7L19.3,5.8A1.7,1.7,0,0,1,19.3,8.2L8.5,19ZM13.5,7L17,10.5"),
    Trash("M4,7H20M9,7V4H15V7M6,7L7,20H17L18,7"),
    Settings("M10.5,5.16L10.81,2.57L13.19,2.57L13.5,5.16L15.77,6.1L17.82,4.49L19.51,6.18L17.9,8.23L18.84,10.5L21.43,10.81L21.43,13.19L18.84,13.5L17.9,15.77L19.51,17.82L17.82,19.51L15.77,17.9L13.5,18.84L13.19,21.43L10.81,21.43L10.5,18.84L8.23,17.9L6.18,19.51L4.49,17.82L6.1,15.77L5.16,13.5L2.57,13.19L2.57,10.81L5.16,10.5L6.1,8.23L4.49,6.18L6.18,4.49L8.23,6.1Z" + circle(12f, 12f, 3f)),
    Access(ACCESS),
    NoAccess(ACCESS + "M4.5,4.5L19.5,19.5"),
    Next("M9,6L15,12L9,18"),
    Clips("M10,8.5H18A2,2,0,0,1,20,10.5V18.5A2,2,0,0,1,18,20.5H10A2,2,0,0,1,8,18.5V10.5A2,2,0,0,1,10,8.5ZM4.9,15.2A2,2,0,0,1,4,13.5V5.5A2,2,0,0,1,6,3.5H14A2,2,0,0,1,15.7,4.4"),
    Pin(PIN),
    Unpin(PIN + "M4,4L20,20"),
    Eye(EYE),
    Hide(EYE + "M4.5,4.5L19.5,19.5"),
    ;

    val stroke: Path by lazy { PathParser().parsePathString(lines).toPath() }
}

private const val PIN = "M8.5,3.5H15.5M10,3.5V9.5L6.5,14H17.5L14,9.5V3.5M12,14V20.5"
private val ACCESS = circle(12f, 4.7f, 1.9f) + "M4.5,8.7L12,10L19.5,8.7M12,10V14.5L8.5,20.5M12,14.5L15.5,20.5"
private val EYE = "M2.5,12C5,7.8,8.3,5.8,12,5.8S19,7.8,21.5,12C19,16.2,15.7,18.2,12,18.2S5,16.2,2.5,12Z" + circle(12f, 12f, 2.8f)

private fun circle(x: Float, y: Float, r: Float) = "M${x - r},${y}a$r,$r,0,1,0,${2 * r},0a$r,$r,0,1,0,${-2 * r},0Z"

private val line = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** Drawn only: what it stands for is said by the control it is in. */
@Composable
fun Icon(glyph: Glyph, color: Color, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(glyph.stroke, color, style = line)
        }
    }
}
