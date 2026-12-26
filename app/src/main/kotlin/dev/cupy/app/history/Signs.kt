package dev.cupy.app.history

/** What the accessibility service can hear. See spec/capture.md. */
enum class Heard { Window, Tap, Message }

private val copied = Regex("copied|copiad|kopiert|copié|copiato|skopiowan|скопирован|ተቀድቷል|ተገልብጧል", RegexOption.IGNORE_CASE)
private val pasted = Regex("pasted|pegado|colado|eingefügt|collé|incollato|wklejon", RegexOption.IGNORE_CASE)

/**
 * Whether something was probably copied. A wrong yes costs one look at the clipboard.
 *
 * @param verbs what this phone calls copying and cutting, beside the English words
 * @param lately whether something was copied a moment ago
 */
fun isCopy(heard: Heard, app: String, kind: String, words: List<String>, verbs: Set<String>, lately: Boolean = false): Boolean = when (heard) {
    // The small preview Android shows after a copy. Not every phone names it, but it says at most what was copied, and the shade says much more.
    Heard.Window -> app == "com.android.systemui" && (kind.contains("Clipboard", ignoreCase = true) || kind == "android.widget.FrameLayout" && words.size <= 2)
    // While the preview is up another copy opens no window, so any tap may be one. A tap on a field is there to type.
    Heard.Tap -> lately && kind != "android.widget.EditText" || words.any { said -> (verbs + ENGLISH).any { begins(said.trim(), it) } }
    Heard.Message -> words.any { copied.containsMatchIn(it) } && words.none { pasted.containsMatchIn(it) }
}

private val ENGLISH = setOf("copy", "cut")

/** "Copy link" does, "Copyright" doesn't. A long text that starts so is something to read, not a button. */
private fun begins(said: String, verb: String) =
    said.length <= 40 && said.startsWith(verb, ignoreCase = true) && said.getOrNull(verb.length)?.isLetter() != true
