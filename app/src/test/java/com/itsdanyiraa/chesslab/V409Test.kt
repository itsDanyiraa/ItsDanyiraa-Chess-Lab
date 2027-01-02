package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V409Test {
    private val mate = "e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7".split(" ")
    private fun plies(g: Record) = g.moves.indices.map {
        Ply(if (it == g.moves.lastIndex) "Best" else "Good", "", 0, 0, emptyList(), "", emptyList()) }
    private fun game(t: Long) = Record(t, "You", "Chery Tina", "1-0", mate)

    @Test fun successIsRecordedOnceForTheSamePosition() {
        val found = tactics(listOf(game(1), game(2)), ::plies)
        assertEquals(1, found.count { it.theme == "mate" && it.success })
        assertTrue(found.all { it.colour == 0 })
    }

    @Test fun coloursAreSeparate() {
        val games = listOf(game(1))
        assertEquals(0, weaknesses(games, tactics(games, ::plies), setOf(1L), 1).size)
    }

    @Test fun repeatedMistakesNeedSeveralGames() {
        val games = List(4) { game(it + 1L) }
        val events = games.map { Decision(it.time, 0, "fork", false, "k${it.time}") }
        assertEquals("medium", weaknesses(games, events, games.map { it.time }.toSet(), 0).single().confidence)
    }

    @Test fun lineStepsFollowLegalMovesAndStateTheOutcome() {
        val past = mate.take(6)
        val steps = pvSteps("e2e4 e7e5 f1c4 b8c6 d1h5".split(" "), listOf("g8f6", "h5f7"), -10000, listOf(Line("h5f3", 0), Line("a7a6", 0)))
        assertEquals(2, steps.size)
        assertTrue(steps.last().note, "checkmate" in steps.last().note && "Other replies" in steps.last().note)
        assertTrue(pvSteps(past, listOf("a1a8", "h7h6"), 0, emptyList()).isEmpty())
    }
}
