package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Test

class V371Test {
    @Test fun missedWinHasItsOwnBadge() {
        assertEquals("\u00D7", badge("Missed Win").first)
        assertEquals(Mood.FRUSTRATED, tinaFeels(Mood.CALM, "Missed Win", true, 400, 0, false).first)
    }

    @Test fun sameMovesInANewGameAreSaved() {
        val moves = listOf("e2e4", "e7e5")
        assertEquals(false, alreadySaved("", moves, moves))
        assertEquals(true, alreadySaved("e2e4 e7e5", null, moves))
        assertEquals(true, alreadySaved(null, moves, moves))
    }
}
