package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V33Test {
    @Test fun eloFollowsExpectedScore() {
        assertEquals(16, eloChange(1800, 1800, 1.0))
        assertEquals(-16, eloChange(1800, 1800, 0.0))
        assertEquals(0, eloChange(1800, 1800, 0.5))
        assertTrue(eloChange(1700, 1900, 0.5) > 0)
        assertTrue(eloChange(1900, 1700, 1.0) < 16)
    }

    @Test fun matchesPersistAndCountOnce() {
        assertEquals(1800, arenaRating(bouts(null)))
        val one = recordBout(emptyList(), 1, 1.0, listOf("fork"))
        assertEquals(one, recordBout(one, 1, 0.0, emptyList()))
        assertEquals(1816, arenaRating(one))
        assertEquals(one, bouts(one.joinToString(";") { it.encode() }))
    }

    @Test fun habitsNeedEvidence() {
        var h = emptyList<Bout>()
        h = recordBout(h, 1, 0.5, listOf("kingside attack"))
        h = recordBout(h, 2, 0.5, listOf("kingside attack"))
        assertTrue(tendencies(h).isEmpty())
        h = recordBout(h, 3, 0.5, listOf("kingside attack"))
        assertEquals("low", tendencies(h)[0].confidence)
        assertEquals("kingside", guardWing(tendencies(h)))
        for (i in 4L..8L) h = recordBout(h, i, 0.5, listOf("kingside attack"))
        assertEquals("high", tendencies(h)[0].confidence)
    }

    @Test fun replayFindsEarlyQueenAndQueensidePlay() {
        assertTrue("early queen" in opponentHabits("e2e4 e7e5 d1h5 b8c6".split(" "), true))
        assertTrue("queenside attack" in opponentHabits("b2b4 h7h6 b4b5 h6h5 b5b6 h5h4 a2a4 g7g6 a4a5 g6g5".split(" "), true))
    }

    @Test fun learningNeverPicksAClearlyWorseMove() {
        val lines = listOf(Line("e2e4", 80), Line("d2d4", 0))
        assertEquals("e2e4", tinaPick(lines, emptyList(), "e2e4", true))
    }

    @Test fun noInventedStrategy() = assertEquals(null, strategy(emptyList(), "g1f3"))
}
