package com.itsdanyiraa.chesslab

import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** The old file stays whole until the new one is completely written. */
fun writeSafely(file: java.io.File, text: String) {
    file.parentFile?.mkdirs()
    val temp = java.io.File.createTempFile("write", ".tmp", file.parentFile)
    temp.writeText(text)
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
    return Backup(prefs, files)
}

private val remembered = java.util.concurrent.ConcurrentHashMap<String, Any>()

/** Work already done for a game is reused until its analysis changes. */
@Suppress("UNCHECKED_CAST")
fun <T : Any> once(key: String, work: () -> T): T = (remembered[key] as T?) ?: work().also {
    if (remembered.size > 4000) remembered.clear()
    remembered[key] = it
}
