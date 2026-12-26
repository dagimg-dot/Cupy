package dev.cupy.app.state

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.cupy.app.history.Clip
import dev.cupy.app.history.History
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Tab { Clips, Settings }

enum class Page { Search, Edge, Themes }

class Notice(val words: String, val undo: List<Clip> = emptyList())

/** What the model needs from the phone. */
interface Outside {
    fun loadSettings(): String?

    fun saveSettings(text: String)

    /** Puts it on the phone's clipboard. False when it can't, as when an image's file is gone. */
    fun copy(clip: Clip): Boolean

    fun clearClipboard()

    /** Android tells the person about a copy by itself. */
    val tellsOfCopies: Boolean

    /** Android's page where Cupy is allowed to see what is copied. */
    fun openAccess()

    fun refuseAccess()

    /** Android's page where Cupy is allowed to show over other apps. */
    fun openFloating()
}

/** What is on show in the app and in the panel, and what a person can do to it. Only for the main thread. */
@Stable
class Model(private val history: History, private val scope: CoroutineScope, private val outside: Outside, private val clock: () -> LocalDate = LocalDate::now) {
    /** Null until they are read. */
    var clips by mutableStateOf<List<Clip>?>(null)
        private set

    var settings by mutableStateOf(Settings.read(outside.loadSettings()))
        private set

    /** Android lets Cupy see what is copied. */
    var allowed by mutableStateOf(true)

    /** Android lets the handle and the panel show over other apps without that. */
    var floats by mutableStateOf(true)

    var today by mutableStateOf(clock())
        private set

    var tab by mutableStateOf(Tab.Clips)
        private set
    val pages = mutableStateListOf<Page>()
    var clearing by mutableStateOf(false)
    var search by mutableStateOf("")

    var notice by mutableStateOf<Notice?>(null)
        private set
    private var telling: Job? = null

    init {
        scope.launch { history.clips.collect { clips = it } }
    }

    /** Looked at again: the day may have changed. */
    fun shown() {
        today = clock()
    }

    fun go(to: Tab) {
        tab = to
        pages.clear()
    }

    fun open(page: Page) {
        if (page == Page.Search) search = ""
        pages += page
    }

    fun back() {
        if (clearing) clearing = false else pages.removeLastOrNull()
    }

    fun set(to: Settings) {
        settings = to
        outside.saveSettings(to.write())
    }

    fun allow() = outside.openAccess()

    fun refuse() = scope.launch {
        // The panel is on its way out, and its window goes with the permission.
        delay(350)
        outside.refuseAccess()
    }

    fun float() = outside.openFloating()

    fun copy(clip: Clip): Boolean {
        if (!outside.copy(clip)) {
            tell(Notice(if (clip.image != null) "This image is no longer there." else "This is too long to copy."))
            return false
        }

        if (!outside.tellsOfCopies) tell(Notice("Copied"))
        scope.launch { history.used(clip.id) }
        return true
    }

    fun pin(clip: Clip) = scope.launch { history.pin(clip.id, !clip.pinned) }

    fun delete(clip: Clip) = scope.launch { tell(Notice("Deleted", history.delete { it.id == clip.id })) }

    fun clear(pinnedToo: Boolean) = scope.launch {
        clearing = false
        val gone = history.delete { pinnedToo || !it.pinned }
        if (pinnedToo) outside.clearClipboard()
        if (gone.isNotEmpty()) tell(Notice(if (gone.size == 1) "1 clip deleted" else "${gone.size} clips deleted", gone))
    }

    fun undo() {
        val back = notice?.undo ?: return
        telling?.cancel()
        notice = null
        scope.launch {
            history.restore(back)
            history.forget()
        }
    }

    private fun tell(new: Notice) {
        telling?.cancel()
        notice = new
        telling = scope.launch {
            delay(if (new.undo.isEmpty()) 3_000 else 6_000)
            notice = null
            history.forget()
        }
    }
}
