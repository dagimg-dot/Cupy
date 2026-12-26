package dev.cupy.app.android

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.PowerManager
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.cupy.app.screens.Panel
import dev.cupy.app.screens.Slide
import dev.cupy.app.state.Edge
import dev.cupy.app.state.Tab
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** The two windows at the edge of the screen: the handle, and the panel it pulls out. The `type` is the kind of window Android lets it have. */
class EdgeWindows(private val context: Context, type: Int, private val app: () -> String? = { null }) {
    private val scope = MainScope()
    private val windows = context.getSystemService(WindowManager::class.java)
    private val slide = Slide(::away)
    private val handle = Handle(context)
    private val panel = PanelView()
    private var shown = false

    val open get() = panel.visibility == FrameLayout.VISIBLE

    private val handlePlace = LayoutParams(handle.wide, handle.tall, type, LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)

    // FLAG_ALT_FOCUSABLE_IM: the keyboard stays where it is, under the panel.
    private val panelPlace = LayoutParams(
        LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, type,
        LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS or LayoutParams.FLAG_ALT_FOCUSABLE_IM or LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT,
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitInsetsTypes = 0
        layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }

    init {
        handle.onPull = { by ->
            appear()
            if (!slide.held) slide.grab()
            slide.pull(by)
        }
        handle.onLet = { speed -> slide.let(speed) }
        handle.onTap = {
            appear()
            slide.open = true
        }
        handle.onMove = { by ->
            handlePlace.y = (handlePlace.y + by).coerceIn(0, room())
            windows.updateViewLayout(handle, handlePlace)
        }
        handle.onMoved = { context.cupy.kept.edit().putFloat(PLACE, handlePlace.y / room().toFloat()).apply() }
    }

    private val lock = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = settle()
    }

    private val turning = object : ComponentCallbacks {
        override fun onConfigurationChanged(new: Configuration) = turned()

        override fun onLowMemory() {}
    }

    fun start() {
        context.registerReceiver(lock, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_SCREEN_ON) })
        context.registerComponentCallbacks(turning)
        scope.launch { snapshotFlow { context.cupy.model.settings.save to context.cupy.model.settings.edge }.collect { (_, look) -> look(look); settle() } }
    }

    /** The handle is there only when it is wanted, and never over a locked phone. */
    private fun settle() = if (context.cupy.model.settings.save && !context.locked()) show() else hide()

    private fun room() = (context.resources.displayMetrics.heightPixels - handle.tall).coerceAtLeast(1)

    private fun show() {
        if (shown) return
        handlePlace.y = (context.cupy.kept.getFloat(PLACE, 0.35f) * room()).toInt()
        windows.addView(panel, panelPlace)
        windows.addView(handle, handlePlace)
        shown = true
    }

    private fun hide() {
        if (!shown) return
        slide.shut()
        away()
        windows.removeViewImmediate(handle)
        windows.removeViewImmediate(panel)
        shown = false
    }

    fun close() {
        context.unregisterReceiver(lock)
        context.unregisterComponentCallbacks(turning)
        scope.cancel()
        hide()
        panel.end()
    }

    private fun look(at: Edge) {
        handle.look = at
        handlePlace.gravity = Gravity.TOP or if (at.left) Gravity.LEFT else Gravity.RIGHT
        handlePlace.height = handle.tall
        turned()
    }

    /** The screen or the handle has another height, and the handle stays at the same part of it. */
    private fun turned() {
        if (!shown) return
        handlePlace.y = (context.cupy.kept.getFloat(PLACE, 0.35f) * room()).toInt()
        windows.updateViewLayout(handle, handlePlace)
    }

    private fun appear() {
        if (open) return
        context.cupy.model.shown()
        slide.times++
        panel.visibility = FrameLayout.VISIBLE
        // Still there, or Android would end the finger's pull with it.
        handle.alpha = 0f
    }

    private fun away() {
        panel.visibility = FrameLayout.GONE
        handle.alpha = 1f
    }

    /** Compose outside of an activity needs somebody to be the owner of its life. */
    private inner class PanelView : FrameLayout(context), LifecycleOwner, SavedStateRegistryOwner {
        private val life = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = life
        override val savedStateRegistry get() = saved.savedStateRegistry

        private val back = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) OnBackInvokedCallback { slide.open = false } else null

        init {
            saved.performRestore(null)
            life.currentState = Lifecycle.State.CREATED
            setViewTreeLifecycleOwner(this)
            setViewTreeSavedStateRegistryOwner(this)
            isFocusableInTouchMode = true
            visibility = GONE

            addView(
                ComposeView(context).apply {
                    setContent {
                        Panel(context.cupy.model, context.cupy.phone, slide) {
                            slide.open = false
                            context.cupy.model.go(Tab.Settings)
                            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                },
            )
        }

        fun end() {
            life.currentState = Lifecycle.State.DESTROYED
        }

        override fun onWindowVisibilityChanged(now: Int) {
            super.onWindowVisibilityChanged(now)
            if (life.currentState != Lifecycle.State.DESTROYED) life.currentState = if (now == VISIBLE) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, back!!)
        }

        override fun onWindowFocusChanged(has: Boolean) {
            super.onWindowFocusChanged(has)
            // Catches a copy no sign was seen for.
            if (has) context.cupy.clipboard.look(app())
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
            if (event.action == KeyEvent.ACTION_UP) slide.open = false
            return true
        }
    }

    private companion object {
        const val PLACE = "handle"
    }
}

fun Context.locked() = getSystemService(KeyguardManager::class.java).isKeyguardLocked || !getSystemService(PowerManager::class.java).isInteractive
