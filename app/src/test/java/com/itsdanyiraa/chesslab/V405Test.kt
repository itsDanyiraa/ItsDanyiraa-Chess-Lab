package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V405Test {
    @Test fun onlyRepeatedWeaknessesGetTheLongNote() {
        val known = listOf(Weakness("fork", 4, 6, "medium", "ongoing"), Weakness("pin", 1, 6, "low", "ongoing"))
        // Says it is familiar without quoting the internal game count.
        assertTrue("before" in deeper("fork", known, 0)!! && "4" !in deeper("fork", known, 0)!!)
        assertNull(deeper("pin", known, 0))
        assertNull(deeper("mate", known, 0))
    }

    @Test fun backRankOnlyWhenItIsNewlyTrue() {
        assertNull(backRank(emptyList(), "e2e4"))
        val past = listOf("fen:6k1/5p1p/8/6p1/8/8/5PPP/3R2K1 b - - 0 1")
        assertNull(backRank(past, "g8f8"))
        val open = listOf("fen:6k1/5pp1/7p/8/8/8/5PPP/3R2K1 b - - 0 1")
        assertNull(backRank(open, "g8h7"))
    }

    @Test fun removingTheGuardRaisesTheWarning() {
        val past = listOf("fen:4r1k1/5ppp/8/1B6/8/8/8/3R2K1 w - - 0 1")
        assertTrue(backRank(past, "b5e8").orEmpty().startsWith("Black's king"))
    }
}
