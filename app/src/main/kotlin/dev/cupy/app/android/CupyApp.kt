package dev.cupy.app.android

import android.app.AppOpsManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.view.WindowManager.LayoutParams
import androidx.compose.runtime.snapshotFlow
import dev.cupy.app.history.History
import dev.cupy.app.state.Model
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** What lives as long as the process: the window and the service find it here. */
class CupyApp : Application() {
    val scope: CoroutineScope = MainScope()

    val kept by lazy { getSharedPreferences("cupy", Context.MODE_PRIVATE)!! }

    val disk by lazy { Disk(this) }

    val history by lazy { History(disk, Dispatchers.IO) }

    val phone by lazy { Phone(this) }

    val model by lazy { Model(history, scope, phone) }

    val clipboard by lazy { Clipboard(this) }

    override fun onCreate() {
        super.onCreate()
        scope.launch { history.open() }

        model.allowed = phone.isAllowed()
        model.floats = phone.isFloating()
        getSystemService(AppOpsManager::class.java).startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName) { _, _ ->
            scope.launch { model.floats = phone.isFloating() }
        }
        scope.launch { snapshotFlow { !model.allowed && model.floats && model.settings.save }.collectLatest(::float) }
    }

    /** The handle and the panel as an ordinary window over other apps, for as long as there is no accessibility. */
    private suspend fun float(wanted: Boolean) {
        val stay = Intent(this, Stay::class.java)
        if (!wanted) {
            stopService(stay)
            return
        }

        val edge = EdgeWindows(this, LayoutParams.TYPE_APPLICATION_OVERLAY)
        edge.start()
        try {
            // Android starts a service only for an app that is on the screen, which it notices a moment later.
            delay(1000)
            runCatching { startService(stay) }
            awaitCancellation()
        } finally {
            edge.close()
        }
    }
}

val Context.cupy get() = applicationContext as CupyApp
