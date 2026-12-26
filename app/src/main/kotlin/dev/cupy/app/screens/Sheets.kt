package dev.cupy.app.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.cupy.app.ui.EaseOut
import dev.cupy.app.ui.LocalColors
import dev.cupy.app.ui.LocalHost
import dev.cupy.app.ui.LocalStill
import dev.cupy.app.ui.Radius
import kotlinx.coroutines.launch

/** A sheet at the bottom of the screen. */
@Composable
fun Sheet(name: String, shown: Boolean, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {

    val still = LocalStill.current
    val slide = if (still) snap<Float>() else tween(260, easing = EaseOut)
    AnimatedVisibility(shown, enter = fadeIn(slide), exit = fadeOut(tween(160))) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                .clickable(null, indication = null, onClick = close)
                .semantics {
                    contentDescription = "Close"
                    onClick { close(); true }
                },
        )
    }

    AnimatedVisibility(
        shown,
        enter = if (still) fadeIn(snap()) else slideInVertically(tween(260, easing = EaseOut)) { it },
        exit = if (still) fadeOut(snap()) else slideOutVertically(tween(180, easing = EaseOut)) { it },
    ) {
        Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
            Page(name, close, content)
        }
    }
}

@Composable
private fun Page(name: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val k = LocalColors.current
    val scope = rememberCoroutineScope()
    val down = remember { Animatable(0f) }

    val density = LocalDensity.current
    val drag = Modifier.draggable(
        rememberDraggableState { by -> scope.launch { down.snapTo((down.value + by).coerceAtLeast(0f)) } },
        Orientation.Vertical,
        onDragStopped = { speed -> if (down.value > with(density) { 80.dp.toPx() } || speed > 1200f) close() else down.animateTo(0f, tween(200, easing = EaseOut)) },
    )

    Column(
        Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .graphicsLayer { translationY = down.value }
            .clip(RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet))
            .background(k.page)
            .clickable(null, indication = null) {}
            .then(drag)
            .semantics { paneTitle = name }
            .windowInsetsPadding(LocalHost.current.keyboard()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(20.dp), Alignment.Center) { Box(Modifier.size(36.dp, 4.dp).clip(CircleShape).background(k.border)) }
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 16.dp), content = content)
    }
}
