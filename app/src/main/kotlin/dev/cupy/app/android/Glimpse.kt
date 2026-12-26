package dev.cupy.app.android

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams

/** A window of one pixel that has the focus just long enough to read the clipboard. See spec/capture.md. */
class Glimpse(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private var view: View? = null

    fun take(from: String?) {
        if (view != null) return

        val eye = object : View(service) {
            override fun onWindowFocusChanged(has: Boolean) {
                // Some apps copy a moment after they are tapped, so there is a second look.
                if (has) post { if (service.cupy.clipboard.look(from)) end() else postDelayed({ service.cupy.clipboard.look(from); end() }, 150) }
            }
        }
        eye.isFocusableInTouchMode = true

        // FLAG_ALT_FOCUSABLE_IM: the keyboard stays up for the app below.
        val place = LayoutParams(1, 1, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, LayoutParams.FLAG_NOT_TOUCH_MODAL or LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_ALT_FOCUSABLE_IM, PixelFormat.TRANSLUCENT)
        if (runCatching { windows.addView(eye, place) }.isFailure) return
        view = eye
        eye.postDelayed(::end, 400)
    }

    fun end() {
        view?.let { windows.removeViewImmediate(it) }
        view = null
    }
}
