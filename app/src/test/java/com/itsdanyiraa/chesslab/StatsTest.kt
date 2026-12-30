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
}
