package dev.cupy.app.android

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.provider.Settings.Secure
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityEvent
import dev.cupy.app.history.Heard
import dev.cupy.app.history.isCopy

/** Android keeps it running while the person allows it. It notices copies, and has the handle and the panel. */
class Watcher : AccessibilityService() {
    private val glimpse by lazy { Glimpse(this) }
    private val edge by lazy { EdgeWindows(this, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) { app } }
    private val verbs by lazy { setOf(getString(android.R.string.copy), getString(android.R.string.cut)) }

    /** Whether it is an app that a person opens, by its id. */
    private val opened = HashMap<String, Boolean>()

    /** The id of the app in front. */
    private var app: String? = null

    override fun onServiceConnected() {
        cupy.model.allowed = true
        running = this
        edge.start()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val from = event.packageName?.toString() ?: return
        if (from == packageName) {
            // In Cupy itself, and not in the panel: what is copied there is from no other app.
            if (event.className == MainActivity::class.java.name) app = null
            return
        }

        val heard = when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> Heard.Window
            AccessibilityEvent.TYPE_VIEW_CLICKED -> Heard.Tap
            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED -> Heard.Message
            else -> return
        }
        if (heard == Heard.Window && isOpened(from)) app = from
        if (!cupy.model.settings.save || edge.open || locked()) return

        val words = event.text.map { it.toString() } + listOfNotNull(event.contentDescription?.toString())
        if (isCopy(heard, from, event.className?.toString().orEmpty(), words, verbs, cupy.clipboard.lately())) glimpse.take(app)
    }

    /** Not the system's own windows, and not the keyboard. */
    private fun isOpened(id: String) = opened.getOrPut(id) {
        val keyboard = Secure.getString(contentResolver, Secure.DEFAULT_INPUT_METHOD).orEmpty().substringBefore('/')
        id != keyboard && packageManager.getLaunchIntentForPackage(id) != null
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        running = null
        glimpse.end()
        edge.close()
        // Last, as it brings the other handle.
        cupy.model.allowed = false
        return super.onUnbind(intent)
    }

    companion object {
        /** Only the service itself can turn it off. */
        var running: Watcher? = null
            private set
    }
}
