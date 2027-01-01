package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V38Test {
    // White hangs a queen in the first game, Black in the second.
    private val games = listOf("e2e4 e7e5 d1h5 b8c6 h5g5" to 0, "e2e4 d7d5 g1f3 d8d6 a2a3 d6g3" to 1)
    private val selfWords = Regex("\\b(I|I'm|my|me|mine|you|your|Chery)\\b", RegexOption.IGNORE_CASE)

    @Test fun everyOwnerOwnsTheirMistakeInBothColours() = games.forEach { (game, colour) ->
        val moves = game.split(" ")
        val plies = moves.indices.map { Ply(if (it == moves.lastIndex) "Blunder" else "Good", "", 0, -300, emptyList(), "", emptyList()) }
        fun lesson(name: String) = lessons(moves, plies, colour, name).single().second
        assertTrue(lesson("You").startsWith("You played"))
        assertFalse(lesson("You"), Regex("\\bI\\b").containsMatchIn(lesson("You")))
        for (name in listOf("Chery Tina", "Stockfish")) {
            val text = lesson(name)
            assertTrue(text, text.startsWith(if (name == "Stockfish") "Stockfish played" else "Tina played"))
            assertFalse(text, selfWords.containsMatchIn(text))
        }
        assertTrue(lessons(moves, plies, 1 - colour, "You").isEmpty())
    }

    @Test fun labels() {
        assertEquals("Your Mistake", mistakeLabel("You"))
        assertEquals("Tina's Mistake", mistakeLabel("Chery Tina"))
        assertEquals("Stockfish's Mistake", mistakeLabel("Stockfish"))
    }
}
