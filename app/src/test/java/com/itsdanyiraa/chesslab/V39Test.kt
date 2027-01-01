package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V39Test {
    @Test fun eloMovesByExpectedScore() {
        assertEquals(520, newRating(500, 500, 1.0, 0))
        assertEquals(480, newRating(500, 500, 0.0, 0))
        assertEquals(510, newRating(500, 500, 1.0, 30))
        assertEquals(300, newRating(300, 300, 0.0, 0))
    }

    @Test fun strengthRisesWithRating() {
        val slacks = listOf(300, 500, 700, 900, 1100, 1319).map { strengthFor(it).slack }
        assertEquals(slacks.sortedDescending(), slacks)
        assertTrue(strengthFor(1800).limited && strengthFor(1800).elo == 1800)
        assertTrue(strengthFor(500).depth >= 6)
    }

    @Test fun aFreeQueenIsTakenAlmostEveryTime() {
        val moves = "e2e4 g8f6 d1h5".split(" ")
        val lines = listOf(Line("f6h5", 900), Line("b8c6", 700), Line("a7a6", 650))
        val random = kotlin.random.Random(3)
        val taken = List(200) { humanPick(moves, lines, 250, random) }.count { it == "f6h5" }
        assertTrue("$taken", taken > 160)
    }

    @Test fun aProtectedPieceShowsItsDefender() {
        val drawn = marks("e2e4 d7d5".split(" "), "b1c3")
        assertTrue(drawn.size <= 4)
        assertTrue(marks("e2e4 d7d5".split(" "), "e4e5").first().kind == Kind.MOVE)
    }
}
