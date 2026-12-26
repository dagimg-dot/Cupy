package dev.cupy.app.history

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Where clips are when the app isn't running. */
interface Shelf {
    fun load(): List<Clip>

    /** All of it or none of it. */
    fun write(changed: List<Clip>, removed: List<Clip>)

    fun dropImages(names: List<String>)

    /** Deletes every image but these: what a stopped app left behind. */
    fun keepImages(names: Set<String>)
}

/** Longer than this, Android's SQLite can't hand a row back. */
const val LONGEST = 500_000

/** What is kept, and which clip goes when it is too much. See spec/app.md. */
class History(
    private val shelf: Shelf,
    private val io: CoroutineDispatcher,
    private val most: Limits = Limits(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    data class Limits(val clips: Int = 500, val letters: Long = 8_000_000, val bytes: Long = 200_000_000)

    private val turn = Mutex()
    private val kept = MutableStateFlow<List<Clip>?>(null)
    private var lastId = 0L

    /** Deleted, but it can still be undone, so their images are still there. */
    private var gone = emptyList<Clip>()

    /** Pinned first, then the newest. Null until they are read. */
    val clips: StateFlow<List<Clip>?> = kept

    suspend fun open() = locked { read() }

    suspend fun addText(text: String, secret: Boolean = false, from: String? = null) {
        if (text.isBlank() || text.length > LONGEST) return
        add(Clip(0, text = text, at = now(), secret = secret, from = from))
    }

    suspend fun addImage(name: String, bytes: Long, secret: Boolean = false, from: String? = null) =
        add(Clip(0, image = name, bytes = bytes, at = now(), secret = secret, from = from))

    private suspend fun add(new: Clip) = locked {
        val removed = change { list ->
            val old = list.find(new::sameAs)
            val clip = if (old == null) new.copy(id = newId()) else old.copy(at = new.at, secret = old.secret || new.secret, from = new.from ?: old.from)
            list.filter { it !== old } + clip
        }
        drop(removed)
    }

    /** Copied again from here, so it goes to the top. */
    suspend fun used(id: Long) = locked { change { list -> list.map { if (it.id == id) it.copy(at = now()) else it } } }

    suspend fun pin(id: Long, on: Boolean) = locked { change { list -> list.map { if (it.id == id) it.copy(pinned = on) else it } } }

    /** Other words for a clip, as if they were just copied. Null when there are none to keep. */
    suspend fun edit(clip: Clip, text: String): Clip? = locked {
        if (text.isBlank() || text.length > LONGEST) return@locked null

        lateinit var edited: Clip
        val removed = change { list ->
            // Deleted in the meantime, it gets another id, as the old one can still come back.
            val old = list.find { it.id == clip.id } ?: clip.copy(id = newId())
            val same = list.find { it.id != old.id && it.text == text }
            edited = old.copy(text = text, at = now(), pinned = old.pinned || same?.pinned == true, secret = old.secret || same?.secret == true)
            list.filter { it.id != old.id && it !== same } + edited
        }
        drop(removed)
        edited
    }

    /** Gives back what was deleted, for `restore`. */
    suspend fun delete(which: (Clip) -> Boolean): List<Clip> = locked {
        val removed = change { list -> list.filterNot(which) }
        gone += removed
        removed
    }

    suspend fun restore(clips: List<Clip>) = locked {
        // Copied again in the meantime, it is there already.
        change { list -> list + clips.filter { back -> list.none(back::sameAs) } }
        gone = gone - clips.toSet()
    }

    /** What was deleted can't be undone any more. */
    suspend fun forget() = locked {
        drop(gone)
        gone = emptyList()
    }

    private suspend fun <T> locked(what: () -> T): T = withContext(io) { turn.withLock { what() } }

    private fun read(): List<Clip> = kept.value ?: shelf.load().sortedWith(ORDER).also { list ->
        lastId = list.maxOfOrNull(Clip::id) ?: 0
        shelf.keepImages(list.mapNotNull(Clip::image).toSet())
        kept.value = list
    }

    /** Gives back what is no longer there. Nothing changes if it can't be saved. */
    private fun change(what: (List<Clip>) -> List<Clip>): List<Clip> {
        val before = read()
        val after = fit(what(before).sortedWith(ORDER))

        val old = before.associateBy(Clip::id)
        val ids = after.mapTo(HashSet(), Clip::id)
        val removed = before.filter { it.id !in ids }
        shelf.write(after.filter { it != old[it.id] }, removed)
        kept.value = after

        return removed
    }

    /** The oldest go first, a pinned one never, and neither does the one just copied. */
    private fun fit(sorted: List<Clip>): List<Clip> {
        var count = 0
        var letters = 0L
        var bytes = 0L
        var full = false
        val newest = sorted.find { !it.pinned }

        return sorted.filter { clip ->
            count++
            letters += clip.text?.length ?: 0
            bytes += clip.bytes
            full = full || count > most.clips || letters > most.letters || bytes > most.bytes
            clip.pinned || clip === newest || !full
        }
    }

    private fun drop(clips: List<Clip>) {
        val used = kept.value.orEmpty().mapNotNullTo(HashSet(), Clip::image)
        shelf.dropImages(clips.mapNotNull(Clip::image).filter { it !in used })
    }

    /** Never one that was used before, as a deleted clip can come back. */
    private fun newId(): Long = maxOf(now(), lastId + 1).also { lastId = it }

    private companion object {
        val ORDER = compareByDescending(Clip::pinned).thenByDescending(Clip::at).thenByDescending(Clip::id)
    }
}
