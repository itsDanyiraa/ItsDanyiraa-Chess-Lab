package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V35Test {
    private val you = Regex("\\b(you|your|yours|you're|you've)\\b", RegexOption.IGNORE_CASE)
    private val games = listOf(
        "e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7",
        "f2f3 e7e5 g2g4 d8h4",
        "d2d4 d7d5 c2c4 d5c4 e2e3 b7b5 a2a4 c7c6 a4b5 c6b5 d1f3",
        "e2e4 d7d5 e4d5 d8d5 b1c3 d5a5 d2d4 c7c6 g1f3 c8g4 c1f4 e7e6 h2h3 g4f3 d1f3 f8b4 f1e2 b8d7 e1g1")

    @Test fun tinaNeverAddressesStockfishAsYou() {
        games.forEach { game ->
            val moves = game.split(" ")
            moves.indices.forEach { i ->
                val past = moves.take(i)
                val said = mutableListOf(preview(past, moves[i], marks(past, moves[i])))
                for (label in listOf("Best", "Brilliant", "Blunder", "Inaccuracy")) {
                    said.add(tinaExplains(past, moves[i], listOf(Line(moves[i], 0)), label).orEmpty())
                    said.add(tinaSpots(past, moves[i], label, Voice()).orEmpty())
                }
                for (tina in listOf(true, false)) said.add(arenaComment(moves.take(i + 1), tina, 0, 0).orEmpty())
                said.forEach { assertFalse(it, you.containsMatchIn(it)) }
            }
        }
    }

    @Test fun seatChoiceIsHonouredAndRandomGivesBoth() {
        assertTrue(tinaGetsWhite(0))
        assertFalse(tinaGetsWhite(1))
        val random = kotlin.random.Random(1)
        assertEquals(setOf(true, false), List(50) { tinaGetsWhite(2, random) }.toSet())
    }

    @Test fun boardTurnsSoTinaIsAtTheBottom() {
        assertFalse(arenaTurned(true))
        assertTrue(arenaTurned(false))
    }

    @Test fun pinIsDrawnThroughToTheKing() {
        val drawn = marks("e2e4 d7d6 d2d4 b8c6".split(" "), "f1b5")
        assertTrue(drawn.any { it.uci == "b5e8" && "pinned" in it.note })
    }

    @Test fun blackGetsTheSamePin() {
        val drawn = marks("d2d4 e7e5 b1c3".split(" "), "f8b4")
        assertTrue(drawn.any { it.uci == "b4e1" })
    }

    @Test fun markCountStaysSmall() = games.forEach { game ->
        val moves = game.split(" ")
        moves.indices.forEach { assertTrue(marks(moves.take(it), moves[it]).size <= 4) }
    }
}
