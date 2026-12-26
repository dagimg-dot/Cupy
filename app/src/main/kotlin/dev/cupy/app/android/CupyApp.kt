package dev.cupy.app.android

import android.app.Application
import android.content.Context
import dev.cupy.app.history.History
import dev.cupy.app.state.Model
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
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
    }
}

val Context.cupy get() = applicationContext as CupyApp
