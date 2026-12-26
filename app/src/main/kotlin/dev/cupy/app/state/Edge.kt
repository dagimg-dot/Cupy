package dev.cupy.app.state

import org.json.JSONObject

enum class Extent(val label: String) { Small("Small"), Medium("Medium"), Large("Large") }

/** Colors for the handle, as it has to be seen over any app. The panel has the theme's. */
enum class Ink(val label: String, val rgb: Int) {
    Gray("Gray", 0xB4B4B4),
    White("White", 0xFFFFFF),
    Black("Black", 0x1A1A1A),
    Red("Red", 0xE5484D),
    Orange("Orange", 0xF5842B),
    Yellow("Yellow", 0xF2C230),
    Green("Green", 0x3FAF5F),
    Blue("Blue", 0x3B8BEB),
    Purple("Purple", 0x9063D8),
    Pink("Pink", 0xE566A4),
}

/** The handle and the panel, as the person wants them. */
data class Edge(
    val left: Boolean = false,
    val handle: Extent = Extent.Medium,
    val color: Ink = Ink.Gray,
    val panel: Extent = Extent.Medium,
) {
    /** How long and how thick the handle is, in dp. */
    val long get() = when (handle) { Extent.Small -> 64; Extent.Medium -> 100; Extent.Large -> 144 }
    val thick get() = when (handle) { Extent.Small -> 4; Extent.Medium -> 5; Extent.Large -> 8 }

    /** The panel's width in dp, and its height as a part of the screen's. The large one has room for two columns. */
    val wide get() = when (panel) { Extent.Small -> 228; Extent.Medium -> 264; Extent.Large -> 340 }
    val high get() = when (panel) { Extent.Small -> 0.56f; Extent.Medium -> 0.76f; Extent.Large -> 0.88f }

    fun write(): JSONObject = JSONObject().put("left", left).put("handle", handle.name).put("color", color.name).put("panel", panel.name)

    companion object {
        fun read(json: JSONObject?): Edge {
            val plain = Edge()
            if (json == null) return plain

            return Edge(
                left = json.optBoolean("left", plain.left),
                handle = Extent.entries.find { it.name == json.optString("handle") } ?: plain.handle,
                color = Ink.entries.find { it.name == json.optString("color") } ?: plain.color,
                panel = Extent.entries.find { it.name == json.optString("panel") } ?: plain.panel,
            )
        }
    }
}
