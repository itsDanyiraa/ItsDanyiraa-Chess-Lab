package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V410Test {
    private fun game(t: Long) = Record(t, "You", "Chery Tina", "1-0", listOf("e2e4", "e7e5")).encode() + "\n"
    private fun backup(rating: Int, vararg times: Long) = Backup(mapOf("game" to mapOf("rating" to rating)),
        mapOf("games.txt" to times.joinToString("") { game(it) }, "analysis/${times[0]}.txt" to "a${times[0]}"))

    @Test fun mergeKeepsNewerDataAndNeverDuplicates() {
        val merged = merge(backup(600, 2, 3), backup(400, 1, 2))
        assertEquals((1L..3L).joinToString("") { game(it) }, merged.files["games.txt"])
        assertEquals(600, merged.prefs["game"]!!["rating"])
        assertEquals(merged, merge(merged, backup(400, 1, 2)))
        assertTrue("analysis/1.txt" in merged.files && "analysis/2.txt" in merged.files)
    }

    @Test fun analysisSurvivesBackupAndDamageIsRefused() {
        val data = backup(500, 7)
        val text = encodeBackup(data)
        assertEquals(data, decodeBackup(text))
        assertNull(decodeBackup(text.dropLast(5)))
        assertNull(decodeBackup(text.replaceFirst("games.txt", "other.txt")))
    }

    @Test fun largeCollectionsMergeWithoutLoss() {
        val many = backup(500, *LongArray(3000) { it + 1L })
        assertEquals(3000, merge(many, many).files["games.txt"]!!.lines().count { it.isNotEmpty() })
    }

    @Test fun safeWriteReplacesWhole() {
        val dir = java.nio.file.Files.createTempDirectory("w").toFile()
        val file = java.io.File(dir, "games.txt")
        writeSafely(file, "one"); writeSafely(file, "two")
        assertEquals("two", file.readText())
        assertEquals(listOf("games.txt"), dir.list()!!.toList())
        dir.deleteRecursively()
    }

    @Test fun analysingAgainDoesNotInflateTheTracker() {
        val g = Record(1, "You", "Chery Tina", "1-0", "e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7".split(" "))
        fun plies(r: Record) = r.moves.indices.map { Ply(if (it == 6) "Best" else "Good", "", 0, 0, emptyList(), "", emptyList()) }
        assertEquals(tactics(listOf(g), ::plies), tactics(listOf(g, g), ::plies))
    }
}
