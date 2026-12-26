package dev.cupy.app.android

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import dev.cupy.app.history.Clip
import dev.cupy.app.history.Shelf
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** The clips in Android's SQLite, and their images in a folder beside it. */
class Disk(context: Context) : SQLiteOpenHelper(context, "clips.db", null, 1), Shelf {
    private val folder = File(context.filesDir, "images")

    override fun onCreate(db: SQLiteDatabase) = db.execSQL(
        "CREATE TABLE clips (id INTEGER PRIMARY KEY, text TEXT, image TEXT, bytes INTEGER NOT NULL, at INTEGER NOT NULL, pinned INTEGER NOT NULL, secret INTEGER NOT NULL, source TEXT)",
    )

    override fun onUpgrade(db: SQLiteDatabase, from: Int, to: Int) {}

    override fun load(): List<Clip> = readableDatabase.rawQuery("SELECT id, text, image, bytes, at, pinned, secret, source FROM clips", null).use { row ->
        buildList {
            while (row.moveToNext()) add(
                Clip(row.getLong(0), row.getString(1), row.getString(2), row.getLong(3), row.getLong(4), row.getInt(5) == 1, row.getInt(6) == 1, row.getString(7)),
            )
        }
    }

    override fun write(changed: List<Clip>, removed: List<Clip>) {
        if (changed.isEmpty() && removed.isEmpty()) return
        val db = writableDatabase

        db.beginTransaction()
        try {
            for (clip in removed) db.delete("clips", "id = ?", arrayOf("${clip.id}"))
            for (clip in changed) db.insertWithOnConflict("clips", null, clip.values(), SQLiteDatabase.CONFLICT_REPLACE).also { if (it == -1L) throw IOException("a clip wasn't saved") }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun Clip.values() = ContentValues().also {
        it.put("id", id)
        it.put("text", text)
        it.put("image", image)
        it.put("bytes", bytes)
        it.put("at", at)
        it.put("pinned", pinned)
        it.put("secret", secret)
        it.put("source", from)
    }

    fun image(name: String) = File(folder, name)

    /** Keeps it under the hash of what is in it, so the same image is one file. Null when it is too large or can't be read. */
    fun saveImage(from: InputStream, ending: String): File? {
        folder.mkdirs()
        val part = File.createTempFile("new", ".part", folder)

        try {
            val hash = MessageDigest.getInstance("SHA-256")
            var size = 0L
            part.outputStream().use { out ->
                val some = ByteArray(64 * 1024)
                while (true) {
                    val count = from.read(some)
                    if (count < 0) break
                    size += count
                    if (size > LARGEST) return null
                    hash.update(some, 0, count)
                    out.write(some, 0, count)
                }
            }
            if (size == 0L) return null

            val file = image(hash.digest().joinToString("") { "%02x".format(it) } + "." + ending)
            return file.takeIf { part.renameTo(it) }
        } finally {
            part.delete()
        }
    }

    override fun dropImages(names: List<String>) = names.forEach { image(it).delete() }

    override fun keepImages(names: Set<String>) {
        folder.listFiles()?.forEach { if (it.name !in names) it.delete() }
    }

    private companion object {
        const val LARGEST = 20_000_000L
    }
}
