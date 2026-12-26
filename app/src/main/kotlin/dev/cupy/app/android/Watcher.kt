package dev.cupy.app.android

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.provider.Settings.Secure
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.snapshotFlow
import dev.cupy.app.history.Heard
import dev.cupy.app.history.isCopy
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Android keeps it running while the person allows it. It notices copies, and has the handle and the panel. */
class Watcher : AccessibilityService() {
    private val scope = MainScope()
    private val glimpse by lazy { Glimpse(this) }
    private val edge by lazy { EdgeWindows(this) { app } }
    private val verbs by lazy { setOf(getString(android.R.string.copy), getString(android.R.string.cut)) }

    /** Whether it is an app that a person opens, by its id. */
    private val opened = HashMap<String, Boolean>()

    /** The id of the app in front. */
    private var app: String? = null

    private val lock = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = settle()
    }

    override fun onServiceConnected() {
        cupy.model.allowed = true
        registerReceiver(lock, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_SCREEN_ON) })
        scope.launch { snapshotFlow { cupy.model.settings.save to cupy.model.settings.edge }.collect { (_, look) -> edge.look(look); settle() } }
    }

    /** The handle is there only when it is wanted, and never over a locked phone. */
    private fun settle() = if (cupy.model.settings.save && !locked()) edge.show() else edge.hide()

    private fun locked() = getSystemService(KeyguardManager::class.java).isKeyguardLocked || !getSystemService(android.os.PowerManager::class.java).isInteractive

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val from = event.packageName?.toString() ?: return
        if (from == packageName) return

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

    override fun onConfigurationChanged(new: Configuration) {
        super.onConfigurationChanged(new)
        edge.turned()
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        cupy.model.allowed = false
        runCatching { unregisterReceiver(lock) }
        scope.cancel()
        glimpse.end()
        edge.close()
        return super.onUnbind(intent)
    }
}
