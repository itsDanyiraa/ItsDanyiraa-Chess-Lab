package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V402Test {
    private val match = Suspended(7, false, 2, true, 1, 20, "e2e4 e7e5 g1f3".split(" "), listOf("Book", "Book", "Best"))

    @Test fun matchComesBackExactly() = assertEquals(match, resume(match.encode()))

    @Test fun damagedOrFinishedMatchesAreRefused() {
        assertNull(resume(null))
        assertNull(resume("nonsense"))
        assertNull(resume(match.copy(moves = listOf("e2e4", "e2e4")).encode()))
        assertNull(resume(match.copy(moves = "f2f3 e7e5 g2g4 d8h4".split(" ")).encode()))
    }

    @Test fun savedMatchSurvivesBackup() {
        val backup = Backup(mapOf("game" to mapOf("arenaSaved" to match.encode())), emptyMap())
        assertEquals(backup, decodeBackup(encodeBackup(backup)))
    }

    @Test fun oneResultPerMatch() {
        val once = recordBout(emptyList(), 7, 1.0, emptyList())
        assertEquals(once, recordBout(once, 7, 1.0, emptyList()))
    }

    @Test fun changeLogIsNewestFirstAndNeverBlank() {
        val numbers = releases.map { r -> r.version.split(".").fold(0) { a, b -> a * 100 + b.toInt() } }
        assertEquals(numbers.sortedDescending(), numbers)
        assertTrue(releases.all { it.sections().isNotEmpty() })
    }
}
