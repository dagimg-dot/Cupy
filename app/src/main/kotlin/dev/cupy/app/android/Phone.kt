package dev.cupy.app.android

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
import android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION
import android.provider.Settings.Global
import android.provider.Settings.canDrawOverlays
import android.util.LruCache
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.graphics.drawable.toBitmap
import dev.cupy.app.history.Clip
import dev.cupy.app.state.Outside
import dev.cupy.app.ui.Host
import dev.cupy.app.ui.Source
import dev.cupy.app.ui.Theme
import dev.cupy.app.ui.readThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The real phone, behind what the screens and the model ask for. */
class Phone(private val app: CupyApp) : Host, Outside {
    override val font = FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
            Font("Lexend-latin.ttf", app.assets, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
        },
    )

    override val themes: List<Theme> by lazy { readThemes(app.assets.open("themes.json").bufferedReader().use { it.readText() }) }

    override val blurs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !app.getSystemService(ActivityManager::class.java).isLowRamDevice

    private val talking = app.getSystemService(AccessibilityManager::class.java)

    @Composable
    override fun systemIsDark() = isSystemInDarkTheme()

    @Composable
    override fun touchedBySpeech(): Boolean {
        var on by remember { mutableStateOf(talking.isTouchExplorationEnabled) }

        DisposableEffect(Unit) {
            val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
            talking.addTouchExplorationStateChangeListener(listener)
            onDispose { talking.removeTouchExplorationStateChangeListener(listener) }
        }

        return on
    }

    @Composable
    override fun still() = remember { Global.getFloat(app.contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }

    @Composable
    override fun statusBar() = WindowInsets.statusBars.union(WindowInsets.displayCutout)

    @Composable
    override fun navigationBar() = WindowInsets.navigationBars

    @Composable
    override fun keyboard() = WindowInsets.ime.union(WindowInsets.navigationBars)

    @Composable
    override fun OnBack(enabled: Boolean, then: () -> Unit) = BackHandler(enabled, then)

    private val pictures = LruCache<String, ImageBitmap>(24)

    override suspend fun picture(name: String, side: Int): ImageBitmap? = pictures[name] ?: withContext(Dispatchers.IO) {
        runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.disk.image(name))) { decoder, info, _ ->
                val scale = (side.toFloat() / minOf(info.size.width, info.size.height)).coerceAtMost(1f)
                decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
            }.asImageBitmap()
        }.getOrNull()
    }?.also { pictures.put(name, it) }

    private val sources = HashMap<String, Source?>()

    override suspend fun source(id: String): Source? = if (id in sources) sources[id] else withContext(Dispatchers.IO) {
        runCatching {
            val info = app.packageManager.getApplicationInfo(id, 0)
            val side = (ICON * app.resources.displayMetrics.density).toInt()
            Source(app.packageManager.getApplicationLabel(info).toString(), app.packageManager.getApplicationIcon(info).toBitmap(side, side).asImageBitmap())
        }.getOrNull()
    }.also { sources[id] = it }

    override fun loadSettings() = app.kept.getString("settings", null)

    override fun saveSettings(text: String) = app.kept.edit().putString("settings", text).apply()

    override fun copy(clip: Clip) = app.clipboard.put(clip)

    override fun clearClipboard() = app.clipboard.clear()

    override val tellsOfCopies = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun isAllowed() = talking.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any { it.resolveInfo.serviceInfo.packageName == app.packageName }

    override fun openAccess() {
        // Where the settings app knows these, it scrolls to Cupy and lights it up.
        val row = ComponentName(app, Watcher::class.java).flattenToString()
        app.startActivity(
            Intent(ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(":settings:fragment_args_key", row)
                .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", row) }),
        )
    }

    override fun refuseAccess() {
        Watcher.running?.disableSelf()
    }

    fun isFloating() = canDrawOverlays(app)

    override fun openFloating() = app.startActivity(Intent(ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", app.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    private companion object {
        /** In dp, twice as large as it is drawn. */
        const val ICON = 36
    }
}
