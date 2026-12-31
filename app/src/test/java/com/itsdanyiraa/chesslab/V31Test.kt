package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V31Test {
    @Test fun everyExercisePositionIsPlayable() = exercises.forEach {
        val board = boardOf(listOf("fen:${it.fen}"))
        assertTrue(it.category, !isOver(board) && board.legalMoves().isNotEmpty() && board.sideToMove.name == "WHITE")
    }

    @Test fun customPositionReachesTheEngine() {
        assertEquals("position startpos moves e2e4", position(listOf("e2e4")))
        assertEquals("position fen ${exercises[0].fen} moves e6d6", position(listOf("fen:${exercises[0].fen}", "e6d6")))
    }

    @Test fun successAndFailure() {
        assertEquals(true, judge("mate", true, false, 10000, false, 3))
        assertEquals(false, judge("mate", false, true, 0, false, 3))
        assertEquals(true, judge("win", false, false, 900, true, 4))
        assertEquals(false, judge("win", false, false, 0, false, 2))
        assertEquals(null, judge("draw", false, false, 0, false, 2))
        assertEquals(true, judge("draw", false, false, 0, false, 8))
    }

    @Test fun progressSurvivesSavingAndGuidesTheNextExercise() {
        val d = Drill().started().started().won()
        assertEquals(d, drill(d.encode()))
        assertEquals(2, d.first)
        assertEquals(1, nextExercise(listOf(d, Drill(3, 0, 0), Drill())))
    }

    @Test fun tinaNeverPicksAClearlyWorseMove() {
        val lines = listOf(Line("e2e4", 40), Line("g1f3", 30), Line("a2a3", -60))
        assertEquals("g1f3", tinaPick(lines, emptyList(), "e2e4"))
        assertEquals("a2a3", tinaPick(lines, emptyList(), "a2a3"))
    }

    @Test fun commentOnlyWhenSomethingHappens() {
        assertEquals(null, arenaComment(listOf("e2e4"), true, 0, 10))
        assertTrue(arenaComment("f2f3 e7e5 g2g4 d8h4".split(" "), true, 0, 10000) != null)
    }
}
