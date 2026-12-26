package dev.cupy.app.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import dev.cupy.app.screens.Cupy
import dev.cupy.app.ui.isDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = cupy

        setContent {
            // The clock and the battery are drawn on the theme's page, whatever the phone's own is.
            val dark = app.phone.isDark(app.model.settings)
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }

            Cupy(app.model, app.phone)
        }
    }

    override fun onResume() {
        super.onResume()
        cupy.model.shown()
        cupy.model.allowed = cupy.phone.isAllowed()
    }

    override fun onWindowFocusChanged(has: Boolean) {
        super.onWindowFocusChanged(has)
        // Catches a copy no sign was seen for.
        if (has && cupy.model.allowed) cupy.clipboard.look(null)
    }
}
