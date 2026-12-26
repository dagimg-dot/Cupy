package dev.cupy.app.state

import org.json.JSONObject

enum class Appearance(val label: String) { System("System"), Light("Light"), Dark("Dark") }

/** What a person can change. */
data class Settings(
    val save: Boolean = true,
    val appearance: Appearance = Appearance.System,
    val darkTheme: String = "graphite-dark",
    val lightTheme: String = "graphite-light",
    val edge: Edge = Edge(),
) {
    fun write(): String = JSONObject()
        .put("save", save)
        .put("appearance", appearance.name)
        .put("darkTheme", darkTheme)
        .put("lightTheme", lightTheme)
        .put("edge", edge.write())
        .toString()

    companion object {
        /** Anything missing or unreadable keeps its default. */
        fun read(text: String?): Settings {
            val json = runCatching { JSONObject(text.orEmpty()) }.getOrElse { return Settings() }
            val plain = Settings()

            return Settings(
                save = json.optBoolean("save", plain.save),
                appearance = Appearance.entries.find { it.name == json.optString("appearance") } ?: plain.appearance,
                darkTheme = json.optString("darkTheme", plain.darkTheme),
                lightTheme = json.optString("lightTheme", plain.lightTheme),
                edge = Edge.read(json.optJSONObject("edge")),
            )
        }
    }
}
