package dev.cupy.app.android

import android.app.Service
import android.content.Intent

/** Does nothing itself. If Android ends Cupy while the handle is out without accessibility, this makes it start Cupy again. */
class Stay : Service() {
    override fun onStartCommand(intent: Intent?, flags: Int, id: Int) = START_STICKY

    override fun onBind(intent: Intent?) = null
}
