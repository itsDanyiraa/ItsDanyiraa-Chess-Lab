package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V29Test {
    private val moves = "e2e4 d7d5 e4d5".split(" ")

    @Test fun materialAndCapturesAfterATrade() {
        assertEquals(1, balance(moves).second)
        assertEquals(listOf(2 to "BLACK_PAWN"), captures(moves))
        assertEquals(0, balance(moves + "d8d5").second)
    }

    @Test fun lookingBackLeavesTheGameAlone() {
        val before = moves.toList()
        assertEquals(0, balance(moves.take(2)).second)
        assertEquals(before, moves)
    }

    @Test fun bestMoveReasonsComeFromTheBoard() {
        assertTrue(why("f2f3 e7e5 g2g4".split(" "), "d8h4").contains("gives checkmate"))
        assertTrue(why(listOf("e2e4", "e7e5"), "g1f3").any { "new piece" in it })
    }

    @Test fun habitOnlyMentionedWhenItHappens() {
        val castled = "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 e1g1".split(" ")
        assertEquals("castles short", remark(setOf("castles short"), castled, 0)?.first)
        assertEquals(null, remark(setOf("castles short"), castled.dropLast(1), 0))
        assertEquals(null, remark(emptySet(), castled, 0))
    }
}
