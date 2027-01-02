package com.itsdanyiraa.chesslab

import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** The old file stays whole until the new one is completely written. */
fun writeSafely(file: java.io.File, text: String) {
    file.parentFile?.mkdirs()
    val temp = java.io.File.createTempFile("write", ".tmp", file.parentFile)
    // Forced to storage before the swap, so a power cut cannot leave an empty file under the real name.
    java.io.FileOutputStream(temp).use { it.write(text.toByteArray()); it.flush(); it.fd.sync() }
    Files.move(temp.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
}

/**
 * Adds what a backup has and this phone does not. Current settings, rating, memory and analysis win,
 * so merging the same backup twice changes nothing.
 */
fun merge(current: Backup, old: Backup): Backup {
    fun lines(b: Backup, name: String) = b.files[name].orEmpty().lines().filter { it.isNotEmpty() }
    val games = (lines(current, "games.txt") + lines(old, "games.txt")).distinct()
        .sortedBy { decode(it)?.time ?: 0L }
    val puzzles = (lines(current, "puzzles.txt") + lines(old, "puzzles.txt"))
        .distinctBy { row -> decodePuzzle(row)?.let { it.moves to it.best } ?: row }
    val files = HashMap(old.files + current.files)
    for ((name, rows) in listOf("games.txt" to games, "puzzles.txt" to puzzles))
        if (rows.isNotEmpty()) files[name] = rows.joinToString("") { "$it\n" }
    val prefs = (old.prefs.keys + current.prefs.keys).associateWith { old.prefs[it].orEmpty() + current.prefs[it].orEmpty() }
        .toMutableMap()
    // Arena matches are records, so older ones are added too. The newest match, and its rating, stay current.
    val mine = bouts(current.prefs["game"]?.get("arena") as? String)
    val theirs = bouts(old.prefs["game"]?.get("arena") as? String)
    if (mine.isNotEmpty() && theirs.isNotEmpty()) {
        val newest = mine.maxOf { it.id }
        val all = (mine + theirs.filter { it.id < newest }).distinctBy { it.id }.sortedBy { it.id }.takeLast(200)
        prefs["game"] = prefs.getValue("game") + ("arena" to all.joinToString(";") { it.encode() })
    }
    return Backup(prefs, files)
}

private val remembered = java.util.concurrent.ConcurrentHashMap<String, Any>()

/** Work already done for a game is reused until its analysis changes. */
@Suppress("UNCHECKED_CAST")
fun <T : Any> once(key: String, work: () -> T): T = (remembered[key] as T?) ?: work().also {
    if (remembered.size > 4000) remembered.clear()
    remembered[key] = it
}
