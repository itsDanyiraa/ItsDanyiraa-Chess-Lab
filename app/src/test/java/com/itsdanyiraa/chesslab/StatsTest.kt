package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsTest {
    @Test fun puzzleSummaryHidesPercentOnSmallSamples() {
        val lines = puzzleSummary(listOf("Easier" to Puzzle(emptyList(), "e2e4", "d2d4", 3, 1)))
        assertTrue("1 of 1 completed." in lines[0])
        assertTrue("2 retries" in lines[0])
    }

    @Test fun nothingToSummarise() = assertEquals(emptyList<String>(), puzzleSummary(emptyList()))

    @Test fun resetMarkersSurviveBackup() {
        val backup = Backup(mapOf("game" to mapOf("statsSince" to 5L, "memorySince" to 7L)), emptyMap())
        assertEquals(backup, decodeBackup(encodeBackup(backup)))
    }

    @Test fun wipeRemovesDataAndBackupsOnly() {
        val dir = java.nio.file.Files.createTempDirectory("lab").toFile()
        listOf("games.txt", "auto/backup.txt", "analysis/1.txt", "before-restore.bak", "keep.me").forEach {
            java.io.File(dir, it).apply { parentFile?.mkdirs() }.writeText("x")
        }
        assertTrue(wipeFiles(dir))
        assertEquals(listOf("keep.me"), dir.list()!!.toList())
        dir.deleteRecursively()
    }

    @Test fun periodsGroupByMonthFromYourSide() {
        val list = periods(listOf(Record(0L, "You", "Chery Tina", "1-0", emptyList()),
            Record(1000L, "Chery Tina", "You", "1-0", emptyList())), emptyMap(), 2, java.time.ZoneOffset.UTC)
        assertEquals(1, list.size)
        assertEquals(1 to 1, list[0].wins to list[0].losses)
    }
}
