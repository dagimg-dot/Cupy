package dev.cupy.app.history

/** One thing that was copied: text, or the name of an image's file. */
data class Clip(
    val id: Long,
    val text: String? = null,
    val image: String? = null,
    /** The size of the image's file. */
    val bytes: Long = 0,
    /** When it was last copied, in milliseconds. */
    val at: Long,
    val pinned: Boolean = false,
    /** The app it came from asked for it not to be shown. */
    val secret: Boolean = false,
    /** That app's id, as in `com.android.chrome`. */
    val from: String? = null,
)

fun Clip.sameAs(other: Clip) = text == other.text && image == other.image

/** The clips with these words in them. A secret one is never found: that would tell what is in it. */
fun List<Clip>.with(words: String) = filter { !it.secret && it.text?.contains(words, ignoreCase = true) == true }
