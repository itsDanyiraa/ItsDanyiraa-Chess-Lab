package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V36Test {
    // Black's knight takes a queen that wandered to h5.
    private val game = "e2e4 g8f6 d1h5 f6h5".split(" ")
    private val lines = listOf(Line("f6h5", 900))
    private val you = Regex("\\b(you|your)\\b", RegexOption.IGNORE_CASE)

    @Test fun missedCaptureIsExplainedInBothModes() {
        for (arena in listOf(true, false)) {
            val r = react(game, lines, 900, "Best", true, arena, Voice())!!
            assertEquals("missed", r.kind)
            assertTrue(r.text, "queen on h5" in r.text)
            assertTrue(r.arrows.any { it.uci == "f6h5" })
            assertEquals(arena, !you.containsMatchIn(r.text))
        }
    }

    @Test fun expectedOrdinaryMoveGetsNoSurprise() =
        assertEquals(null, react("e2e4 e7e5".split(" "), listOf(Line("e7e5", 0)), 0, "Best", false, true, Voice()))

    @Test fun unexpectedCaptureSurprisesHer() =
        assertEquals("surprise", react(game, listOf(Line("e7e5", 880)), 900, "Great", false, true, Voice())?.kind)

    @Test fun badMoveIsNeverPraised() {
        val r = react(game, listOf(Line("e7e5", 900)), 0, "Blunder", false, false, Voice())
        assertEquals("relief", r?.kind)
    }

    @Test fun wordingRotates() {
        val voice = Voice()
        val first = react(game, lines, 900, "Best", true, true, voice)!!.text
        assertNotEquals(first, react(game, lines, 900, "Best", true, true, voice)!!.text)
    }

    @Test fun predictionSoundsUncertain() {
        val text = predict("e2e4 g8f6 d1h5".split(" "), "f6h5", 0)
        assertTrue(text, "may" in text && "my queen" in text)
    }
}
