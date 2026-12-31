package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V30Test {
    private fun ply(label: String, after: Int) = Ply(label, "", 100, after, emptyList(), "", emptyList())

    @Test fun atMostThreeLessonsAndOnlyForOneColour() {
        val moves = "e2e4 e7e5 d1h5 b8c6 h5g5 a7a6 a2a3 a6a5 a3a4 h7h6".split(" ")
        val plies = moves.indices.map { ply(if (it % 2 == 0) "Blunder" else "Good", -500) }
        val found = lessons(moves, plies, 0)
        assertTrue(found.size in 1..3)
        assertTrue(found.all { it.first % 2 == 0 && "Take away" in it.second })
        assertEquals(emptyList<Pair<Int, String>>(), lessons(moves, plies, 1))
    }

    @Test fun weakerMoveIsExplainedFromTheBoard() {
        val line = "f2f3 e7e5 g2g4".split(" ")
        assertTrue("checkmate" in weaker(line, "d8h4", "a7a6", 9000))
        assertEquals("about as good", weaker(line, "a7a6", "h7h6", 10))
    }
}
