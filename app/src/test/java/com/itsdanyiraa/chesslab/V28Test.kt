package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Test

class V28Test {
    @Test fun throwingAwayAWinIsAMissedWin() {
        assertEquals("Missed Win", classify(false, 500, 120))
        assertEquals("Blunder", classify(false, 500, -400))
        assertEquals("Best", classify(true, 500, 120))
    }

    @Test fun oldCachedLabelIsRenamed() =
        assertEquals("Missed Win", decodeAnalysis(listOf("e2e4"), "e2e4\nMiss|d2d4|400|0|d2d4||")!![0].label)

    @Test fun checkmatePuzzlesComeFirstWhenMissedMost() {
        val mate = Puzzle("f2f3 e7e5 g2g4".split(" "), "d8h4", "a7a6")
        val quiet = Puzzle(emptyList(), "a2a3", "h2h4")
        assertEquals("checkmate", theme(mate))
        assertEquals(1, recommend(listOf(quiet, mate, mate))[0])
    }

    @Test fun noArrowWithoutADiscoveredAttack() = assertEquals(null, discoveredArrow(listOf("e2e4")))
}
