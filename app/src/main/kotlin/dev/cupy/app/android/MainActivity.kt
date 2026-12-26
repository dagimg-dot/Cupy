package dev.cupy.app.android

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.cupy.app.screens.Cupy
import dev.cupy.app.screens.Splash
import dev.cupy.app.state.Appearance
import dev.cupy.app.ui.Look
import dev.cupy.app.ui.isDark

class MainActivity : ComponentActivity() {
    private var splash by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = cupy
        // Android would fade its color out over the start of ours.
        if (Build.VERSION.SDK_INT >= 31) splashScreen.setOnExitAnimationListener { it.remove() }

        // For somebody who opens Cupy, not for who comes for the settings or comes back.
        splash = savedInstanceState == null && intent.hasCategory(Intent.CATEGORY_LAUNCHER)

        setContent {
            // The clock and the battery are drawn on the theme's page, whatever the phone's own is.
            val dark = app.phone.isDark(app.model.settings)
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }

            // Android shows its own splash before the app runs, so it is told now what color the next one has.
            val theme = if (dark) app.model.settings.darkTheme else app.model.settings.lightTheme
            if (Build.VERSION.SDK_INT >= 31) LaunchedEffect(theme, app.model.settings.appearance) { splashScreen.setSplashScreenTheme(splashOf(theme)) }

            Cupy(app.model, app.phone)
            if (splash) Look(app.phone, app.model.settings) { Splash { splash = false } }
        }
    }

    /** Graphite's is the app's own style, which goes with the phone's light or dark by itself. */
    private fun splashOf(theme: String) =
        if (theme.startsWith("graphite-") && cupy.model.settings.appearance == Appearance.System) 0
        else resources.getIdentifier("Splash_" + theme.replace('-', '_'), "style", packageName)

    override fun onResume() {
        super.onResume()
        cupy.model.shown()
        cupy.model.allowed = cupy.phone.isAllowed()
        cupy.model.floats = cupy.phone.isFloating()
    }

    override fun onWindowFocusChanged(has: Boolean) {
        super.onWindowFocusChanged(has)
        // Catches a copy no sign was seen for.
        if (has && cupy.model.allowed) cupy.clipboard.look(null)
    }
}
