package dev.cupy.app.android

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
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

/** The two windows at the edge of the screen: the handle, and the panel it pulls out. */
class EdgeWindows(private val service: AccessibilityService, private val app: () -> String?) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val slide = Slide(::away)
    private val handle = Handle(service)
    private val panel = PanelView()
    private var shown = false

    val open get() = panel.visibility == FrameLayout.VISIBLE

    private val handlePlace = LayoutParams(handle.wide, handle.tall, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT)

    // FLAG_ALT_FOCUSABLE_IM: the keyboard stays where it is, under the panel.
    private val panelPlace = LayoutParams(
        LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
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
        handle.onMoved = { service.cupy.kept.edit().putFloat(PLACE, handlePlace.y / room().toFloat()).apply() }
    }

    private fun room() = (service.resources.displayMetrics.heightPixels - handle.tall).coerceAtLeast(1)

    fun show() {
        if (shown) return
        handlePlace.y = (service.cupy.kept.getFloat(PLACE, 0.35f) * room()).toInt()
        windows.addView(panel, panelPlace)
        windows.addView(handle, handlePlace)
        shown = true
    }

    fun hide() {
        if (!shown) return
        slide.shut()
        away()
        windows.removeViewImmediate(handle)
        windows.removeViewImmediate(panel)
        shown = false
    }

    fun close() {
        hide()
        panel.end()
    }

    fun look(at: Edge) {
        handle.look = at
        handlePlace.gravity = Gravity.TOP or if (at.left) Gravity.LEFT else Gravity.RIGHT
        handlePlace.height = handle.tall
        turned()
    }

    /** The screen or the handle has another height, and the handle stays at the same part of it. */
    fun turned() {
        if (!shown) return
        handlePlace.y = (service.cupy.kept.getFloat(PLACE, 0.35f) * room()).toInt()
        windows.updateViewLayout(handle, handlePlace)
    }

    private fun appear() {
        if (open) return
        service.cupy.model.shown()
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
    private inner class PanelView : FrameLayout(service), LifecycleOwner, SavedStateRegistryOwner {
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
                ComposeView(service).apply {
                    setContent {
                        Panel(service.cupy.model, service.cupy.phone, slide) {
                            slide.open = false
                            service.cupy.model.go(Tab.Settings)
                            service.startActivity(Intent(service, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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
            if (has) service.cupy.clipboard.look(app())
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
