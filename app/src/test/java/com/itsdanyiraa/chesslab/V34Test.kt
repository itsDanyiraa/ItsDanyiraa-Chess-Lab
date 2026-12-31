package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V34Test {
    @Test fun firstMarkIsAlwaysTheChosenMove() =
        assertEquals(Mark("g1f3", Kind.MOVE), marks(emptyList(), "g1f3")[0])

    @Test fun quietMoveShowsNoThreat() = assertEquals(1, marks(emptyList(), "g1f3").size)

    @Test fun checkIsDrawnAndSpoken() {
        val past = "e2e4 f7f6".split(" ")
        val drawn = marks(past, "d1h5")
        assertTrue(drawn.any { it.uci == "h5e8" && it.kind == Kind.THREAT })
        assertTrue("king on e8" in preview(past, "d1h5", drawn))
    }

    @Test fun routineMovesStayQuiet() =
        assertTrue(!worthShowing(emptyList(), "a2a3", marks(emptyList(), "a2a3"), 20))
}
