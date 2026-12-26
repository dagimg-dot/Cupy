package dev.cupy.app.android

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.net.Uri
import android.os.PersistableBundle
import android.os.SystemClock
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import dev.cupy.app.history.Clip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The phone's clipboard. It can be read only while one of Cupy's windows has the focus. */
class Clipboard(private val app: CupyApp) {
    private val manager = app.getSystemService(ClipboardManager::class.java)

    private var newAt = -LATELY

    /** The preview of the last copy may still be on the screen. */
    fun lately() = SystemClock.uptimeMillis() - newAt < LATELY

    /** Keeps what is there, unless it was read before. Says whether it was new. */
    fun look(from: String?): Boolean {
        val about = manager.primaryClipDescription ?: return false
        if (about.timestamp == app.kept.getLong(READ, 0)) return false

        val clip = manager.primaryClip ?: return false
        app.kept.edit().putLong(READ, about.timestamp).apply()
        newAt = SystemClock.uptimeMillis()
        // Counts as read, or it would be kept once saving is on again.
        if (!app.model.settings.save) return true
        if (about.extras?.getBoolean(OURS) == true || clip.itemCount == 0) return true

        val secret = about.extras?.getBoolean(SECRET) == true
        val item = clip.getItemAt(0)
        app.scope.launch {
            try {
                if (item.uri == null || !keepImage(item.uri, about, secret, from)) {
                    val text = withContext(Dispatchers.IO) { item.coerceToText(app) }
                    app.history.addText(text.toString(), secret, from)
                }
            } catch (e: Exception) {
                // The other app took it back, or the storage is full. What was copied isn't said here.
                Log.w("Cupy", "a clip wasn't kept: ${e.javaClass.simpleName}")
            }
        }
        return true
    }

    /** False when it isn't an image. */
    private suspend fun keepImage(uri: Uri, about: ClipDescription, secret: Boolean, from: String?): Boolean = withContext(Dispatchers.IO) {
        val type = app.contentResolver.getType(uri) ?: about.getMimeType(0)
        if (!type.startsWith("image/")) return@withContext false

        // Files nobody names are cleared when the history is read, so that comes first.
        app.history.open()
        val ending = MimeTypeMap.getSingleton().getExtensionFromMimeType(type) ?: "png"
        val file = app.contentResolver.openInputStream(uri)?.use { app.disk.saveImage(it, ending) }
        if (file != null) app.history.addImage(file.name, file.length(), secret, from)
        true
    }

    fun put(clip: Clip): Boolean {
        val data = when {
            clip.image != null -> {
                val file = app.disk.image(clip.image)
                if (!file.exists()) return false
                ClipData.newUri(app.contentResolver, "Cupy", FileProvider.getUriForFile(app, "${app.packageName}.images", file))
            }
            else -> ClipData.newPlainText("Cupy", clip.text)
        }

        data.description.extras = PersistableBundle().apply {
            putBoolean(OURS, true)
            if (clip.secret) putBoolean(SECRET, true)
        }
        // A clip too large to hand over is refused by Android with an exception.
        return runCatching { manager.setPrimaryClip(data) }.isSuccess
    }

    fun clear() = manager.clearPrimaryClip()

    private companion object {
        const val READ = "read"
        const val LATELY = 10_000L
        const val OURS = "dev.cupy.app.OURS"

        /** ClipDescription.EXTRA_IS_SENSITIVE, which has a name only since Android 13. */
        const val SECRET = "android.content.extra.IS_SENSITIVE"
    }
}
