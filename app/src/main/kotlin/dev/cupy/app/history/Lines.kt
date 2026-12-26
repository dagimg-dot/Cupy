package dev.cupy.app.history

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A list as it is drawn: headings, and clips that don't repeat what their heading says. */
sealed interface Line {
    data class Heading(val words: String) : Line

    data class Row(val clip: Clip, val time: String) : Line
}

private val hour = DateTimeFormatter.ofPattern("HH:mm")
private val day = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val year = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

fun lines(clips: List<Clip>, today: LocalDate, zone: ZoneId, headings: Boolean = true): List<Line> = buildList {
    var above: String? = null

    for (clip in clips) {
        val at = Instant.ofEpochMilli(clip.at).atZone(zone)
        val date = at.toLocalDate()
        val heading = when {
            clip.pinned -> "Pinned"
            date >= today -> "Today"
            date == today.minusDays(1) -> "Yesterday"
            else -> "Earlier"
        }
        if (headings && heading != above) add(Line.Heading(heading))
        above = heading

        val time = when {
            date >= today || headings && heading == "Yesterday" -> at.format(hour)
            date == today.minusDays(1) -> "Yesterday ${at.format(hour)}"
            date.year == today.year -> at.format(day)
            else -> at.format(year)
        }
        add(Line.Row(clip, time))
    }
}
