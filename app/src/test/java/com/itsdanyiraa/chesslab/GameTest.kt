package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class GameTest {
    private fun m(s: String) = s.split(" ")
    private fun legal(s: String) = boardOf(m(s)).legalMoves().map { it.toString() }

    @Test fun checkmate() =
        assertEquals("Checkmate: Black wins", statusOf(boardOf(m("f2f3 e7e5 g2g4 d8h4"))))

    @Test fun castling() = assertTrue("e1g1" in legal("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6"))

    @Test fun enPassant() = assertTrue("e5d6" in legal("e2e4 a7a6 e4e5 d7d5"))

    @Test fun repetition() {
        val cycle = "g1f3 g8f6 f3g1 f6g8"
        assertTrue(isOver(boardOf(m("$cycle $cycle"))))
    }

    @Test fun enPassantIsCapture() {
        val b = boardOf(m("e2e4 a7a6 e4e5 d7d5"))
        assertTrue(isCapture(b, b.legalMoves().first { it.toString() == "e5d6" }))
    }

    @Test fun checkedKingIsReported() =
        assertEquals("E1", checkedKing(boardOf(m("f2f3 e7e5 g2g4 d8h4")))?.name)
}

class EngineTest {
    @Test fun scores() {
        assertEquals(50, parseScore("info depth 5 score cp 50 nodes 1"))
        assertEquals(9998, parseScore("info score mate 2"))
    }

    @Test fun labels() {
        assertEquals("Best", classify(true, 30, 20))
        assertEquals("Blunder", classify(false, 30, -600))
        assertEquals(12, Level.entries.size)
    }

    @Test fun explainsMate() =
        assertEquals("It allows checkmate with Qh4#.", explain("f2f3 e7e5 g2g4".split(" "), "d8h4"))

    @Test fun recordRoundTrip() {
        val game = Record(1L, "You", "Chery Tina", "0-1", "f2f3 e7e5 g2g4 d8h4".split(" "))
        assertEquals(game, decode(game.encode()))
        assertTrue(game.pgn().endsWith("2. g4 Qh4# 0-1\n"))
        assertTrue(accuracy(0, 0) > 99.0 && accuracy(0, -500) < 30.0)
    }

    @Test fun hintKeepsAnswerSecret() =
        assertEquals("Careful! Look very closely at your king's safety.", hint("f2f3 e7e5 g2g4".split(" "), "d8h4"))

    @Test fun ideaNamesTheMate() = assertEquals("It's checkmate!", idea("f2f3 e7e5 g2g4".split(" "), "d8h4"))

    @Test fun finishedPositionScores() {
        assertEquals(-10000, terminalScore(boardOf("f2f3 e7e5 g2g4 d8h4".split(" "))))
        assertTrue(terminalScore(boardOf(emptyList())) == null)
        assertTrue(winChance(0) == 50.0 && winChance(10000) > 99.0 && winChance(-10000) < 1.0)
    }
}
