package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V404Test {
    @Test fun practiceMatchesTheWeakness() {
        assertTrue("forks" in practice("missed fork"))
        assertTrue("Rook mate" in practice("mate"))
    }

    @Test fun tinaNeedsThreeMatchesToLearnFromHerself() {
        var h = emptyList<Bout>()
        for (i in 1L..2L) h = recordBout(h, i, 0.0, listOf("tina:loose pieces"), FULL)
        assertNull(ownLesson(h))
        h = recordBout(h, 3, 0.0, listOf("tina:loose pieces"), FULL)
        assertEquals("loose pieces", ownLesson(h))
        assertTrue(tendencies(h).isEmpty())
    }

    @Test fun onlyTinasBadMovesCount() {
        val moves = "e2e4 e7e5 d1h5 b8c6 h5g5".split(" ")
        val labels = listOf("Book", "Book", "Good", "Good", "Blunder")
        assertEquals(listOf("tina:loose pieces"), tinaSlips(moves, labels, true))
        assertTrue(tinaSlips(moves, labels, false).isEmpty())
    }

    @Test fun quietOpeningHasNoOverload() = assertNull(overloaded(listOf("e2e4", "e7e5"), "g1f3"))
}
