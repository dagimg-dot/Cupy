package dev.cupy.app.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import dev.cupy.app.state.Edge
import dev.cupy.app.state.Ink
import kotlin.math.abs

/** The bar at the edge: pulled, tapped, or held and moved. */
@SuppressLint("ViewConstructor")
class Handle(context: Context) : View(context) {
    private val dp = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    // Wider than it looks: the outer 30 dp or so belong to Android's own back gesture.
    val wide = (40 * dp).toInt()
    val tall get() = (look.long * dp).toInt()

    var look = Edge()
        set(new) {
            field = new
            invalidate()
        }

    /** Turns a way along the screen into a way inward. */
    private val inward get() = if (look.left) 1 else -1

    /** How far the finger went inward since the last call. */
    var onPull: (by: Float) -> Unit = {}
    var onLet: (speed: Float) -> Unit = {}
    var onTap: () -> Unit = {}
    var onMove: (by: Int) -> Unit = {}
    var onMoved: () -> Unit = {}

    private enum class Doing { Nothing, Waiting, Pulling, Moving }

    private var doing = Doing.Nothing
        set(new) {
            field = new
            invalidate()
        }
    private var startX = 0f
    private var startY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var speed: VelocityTracker? = null

    private val hold = Runnable {
        doing = Doing.Moving
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    // With a rim, to be seen over any app.
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp
    }

    init {
        contentDescription = "Clips"
        setOnClickListener { onTap() }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) systemGestureExclusionRects = listOf(Rect(0, 0, width, height))
    }

    override fun onDraw(canvas: Canvas) {
        val thick = (if (doing == Doing.Moving) look.thick + 3 else look.thick) * dp
        val left = if (look.left) 3 * dp else width - 3 * dp - thick
        val seen = if (doing == Doing.Nothing) look.opacity.part else 1f
        fill.color = look.color.rgb
        fill.alpha = (seen * 0xFF).toInt()
        rim.color = if (look.color == Ink.Black) Color.WHITE else Color.BLACK
        rim.alpha = (seen * if (look.color == Ink.Black) 0x66 else 0x40).toInt()

        for (paint in listOf(fill, rim)) canvas.drawRoundRect(left, 6 * dp, left + thick, height - 6 * dp, thick / 2, thick / 2, paint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // The window moves with the finger, so only places on the screen can be compared.
        val x = event.rawX
        val y = event.rawY

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = x
                startY = y
                doing = Doing.Waiting
                speed = VelocityTracker.obtain()
                postDelayed(hold, ViewConfiguration.getLongPressTimeout().toLong())
            }

            MotionEvent.ACTION_MOVE -> when (doing) {
                Doing.Waiting -> if ((x - startX) * inward > slop && abs(x - startX) > abs(y - startY)) {
                    removeCallbacks(hold)
                    doing = Doing.Pulling
                } else if (abs(y - startY) > slop) {
                    // Somebody scrolling past the edge.
                    removeCallbacks(hold)
                    doing = Doing.Nothing
                }
                Doing.Pulling -> onPull((x - lastX) * inward)
                Doing.Moving -> onMove((y - lastY).toInt())
                Doing.Nothing -> {}
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(hold)
                val was = doing
                doing = Doing.Nothing
                speed?.computeCurrentVelocity(1000)
                when (was) {
                    Doing.Pulling -> onLet(if (event.actionMasked == MotionEvent.ACTION_UP) (speed?.xVelocity ?: 0f) * inward else 0f)
                    Doing.Moving -> onMoved()
                    Doing.Waiting -> if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
                    Doing.Nothing -> {}
                }
                speed?.recycle()
                speed = null
            }
        }

        speed?.addMovement(event)
        lastX = x
        lastY = y
        return true
    }
}
